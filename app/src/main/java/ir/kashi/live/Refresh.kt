package ir.kashi.live

import android.content.Context
import android.util.JsonReader
import android.util.JsonToken
import org.json.JSONArray
import org.json.JSONObject
import java.io.Closeable
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.io.InterruptedIOException
import java.net.URI
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

/** One instance per worker. A reader keeps its last snapshot until replaced by the owner. */
internal class Refresh(context: Context) : Closeable {
    private val app = context.applicationContext
    private var reviewed = ReviewedLinks(app)
    private val file = File(app.noBackupFilesDir, "live-sources-v1.json")
    private var overlay = runCatching {
        require(file.length() in 1..MAX_BYTES)
        JSONObject(file.readText())
    }.getOrElse { JSONObject() }

    fun updatedAt(): Long = overlay.optLong("time", 0)

    private val checks = app.getSharedPreferences("stream-check",0)

    fun automatic(cancelled: () -> Boolean): Boolean {
        val now = System.currentTimeMillis()
        if (now - updatedAt() in 0L until 24*HOUR_MS ||
            checks.getLong("next",0)-now in 1L..24*HOUR_MS) return false
        checkActive(cancelled)
        checks.edit().putLong("next",now+HOUR_MS).apply()
        update(cancelled)
        return true
    }

    fun reset() {
        checks.edit().putLong("next",System.currentTimeMillis()+24*HOUR_MS).apply()
        Files.deleteIfExists(file.toPath())
        reviewed.reset()
        reviewed = ReviewedLinks(app)
        overlay = JSONObject()
    }

    override fun close() = Unit

    fun update(cancelled: () -> Boolean): Int {
        checkActive(cancelled)
        val connection = URL("https://iptv-org.github.io/api/streams.json").openConnection() as HttpsURLConnection
        return try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 8_000
            connection.readTimeout = 10_000
            connection.useCaches = false
            connection.setRequestProperty("Accept", "application/json")
            check(connection.responseCode == 200 && connection.contentLengthLong <= MAX_BYTES)
            connection.inputStream.use { input ->
                Catalog(app).use { catalog ->
                    // Reviewed fallback hosts do not authorize new paths from the remote directory.
                    applySnapshot(input, catalog.count(), catalog::primarySources, cancelled)
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    fun changedIds() = reviewed.keys() + overlay.optJSONObject("changes")?.keys()?.asSequence().orEmpty()

    fun sources(id: String, original: List<Source>): List<Source> {
        val rows = overlay.optJSONObject("changes")?.optJSONArray(id) ?: return reviewed.append(id,original)
        val matches = ArrayList<Source>()
        for (i in 0 until rows.length()) {
            val item = rows.optJSONArray(i) ?: continue
            // Re-check the bundled origin and edition after app upgrades.
            val source = match(original, item.optString(0), item.optString(1)) ?: continue
            matches.add(source)
        }
        return reviewed.append(id,ordered(original, matches))
    }

    private fun ordered(original: List<Source>, matches: List<Source>): List<Source> {
        if (matches.isEmpty()) return original
        // Keep the preferred edition. A stale URL goes behind alternatives for its own feed.
        return original.groupBy { it.feed }.flatMap { (feed, group) ->
            val found = matches.filter { it.feed == feed }
            val kept = group.filter { it in found }
            kept + found.filterNot { it in group }.take(2) + group.filterNot { it in kept }
        }.distinctBy { it.url }
    }

    private fun match(original: List<Source>, feed: String, url: String): Source? {
        if (feed.isEmpty() || url.length !in 10..1024) return null
        original.firstOrNull { it.url == url }?.let { return it.takeIf { it.feed == feed } }
        if (!url.startsWith("https://")) return null
        val uri = runCatching { URI(url) }.getOrNull() ?: return null
        val host = uri.host ?: return null
        if (uri.port !in setOf(-1,443) || uri.rawUserInfo != null ||
            uri.rawQuery != null || uri.rawFragment != null) return null
        val path = uri.rawPath.lowercase(Locale.ROOT)
        if (!PATH.matches(path) || PRIVATE.containsMatchIn(path) ||
            path.split('/').any { it == "." || it == ".." }) return null
        val template = original.firstOrNull { old ->
            old.feed == feed && runCatching { URI(old.url).host.equals(host, true) }.getOrDefault(false)
        } ?: return null
        return template.copy(url = url, quality = "")
    }

    private fun checkActive(cancelled: () -> Boolean) {
        if (cancelled() || Thread.currentThread().isInterrupted) throw InterruptedIOException()
    }

    /** Keep only compatible URLs, never the complete JSON export or a copy of its unrelated fields. */
    internal fun applySnapshot(input: InputStream, total: Int, lookup: (String) -> List<Source>,
                               cancelled: () -> Boolean = { false }): Int {
        val bounded = object : FilterInputStream(input) {
            var bytes = 0L
            override fun read(b: ByteArray, off: Int, len: Int): Int {
                checkActive(cancelled)
                val n = super.read(b, off, len)
                if (n > 0) bytes += n
                require(bytes <= MAX_BYTES)
                return n
            }
        }
        val seen = HashMap<String, MutableList<Source>>()
        var lastId = ""
        var original = emptyList<Source>()
        JsonReader(bounded.reader(Charsets.UTF_8)).use { reader ->
            reader.beginArray()
            var count = 0
            while (reader.hasNext()) {
                checkActive(cancelled)
                require(++count <= 75_000)
                var id = ""
                var feed = ""
                var url = ""
                var special = false
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "channel" -> id = reader.stringOrEmpty()
                        "feed" -> feed = reader.stringOrEmpty()
                        "url" -> url = reader.stringOrEmpty()
                        "user_agent", "referrer" -> if (reader.stringOrEmpty().isNotEmpty()) special = true
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
                if (special || id.length !in 1..160 || feed.length !in 1..160 || url.length !in 10..1024) continue
                if (id != lastId) {
                    original = lookup(id)
                    lastId = id
                }
                if (original.isEmpty()) continue
                val candidate = match(original, feed, url) ?: continue
                val list = seen.getOrPut(id) { ArrayList() }
                if (list.size < original.size + 4 && candidate !in list) list.add(candidate)
            }
            reader.endArray()
            require(reader.peek() == JsonToken.END_DOCUMENT)
        }
        // An empty response or a small, syntactically valid prefix must never replace the last good file.
        require(total > 0 && seen.size * 4 >= total * 3)
        val changes = JSONObject()
        for ((id, found) in seen) {
            checkActive(cancelled)
            val previous = lookup(id)
            if (found.size == previous.size && found.all { it in previous }) continue
            if (ordered(previous, found) == previous) continue
            changes.put(id, JSONArray().apply {
                for (s in found) put(JSONArray().put(s.feed).put(s.url))
            })
        }
        val snapshot = JSONObject().put("time", System.currentTimeMillis()).put("changes", changes)
        val tmp = File.createTempFile("live-", ".tmp", app.noBackupFilesDir)
        try {
            tmp.outputStream().use {
                val bytes = snapshot.toString().toByteArray()
                require(bytes.size <= MAX_BYTES)
                it.write(bytes)
                it.fd.sync()
            }
            checkActive(cancelled)
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING)
            overlay = snapshot
        } finally {
            tmp.delete()
        }
        return changes.length()
    }

    private fun JsonReader.stringOrEmpty(): String {
        if (peek() == JsonToken.NULL) {
            nextNull()
            return ""
        }
        require(peek() == JsonToken.STRING)
        return nextString()
    }

    private companion object {
        const val MAX_BYTES = 12L * 1024 * 1024
        val PATH = Regex("/[a-z0-9_./:~-]+[.](m3u8|mpd)")
        val PRIVATE = Regex("token|secret|password|signature|auth|hdnts|hdnea|[a-z0-9]{64,}")
    }
}
