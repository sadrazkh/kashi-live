package ir.kashi.live

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

/** Only the HTTPS origin selected by the build is trusted to publish channel snapshots.
 * Digests protect against torn releases. The publisher still controls the manifest. */
internal class StaticData(
    private val app: Context,
    private val root: String,
    private val fetch: ((String) -> InputStream)? = null
) {
    data class Result(val artwork: Boolean = false, val catalog: Boolean = false, val failed: Boolean = false)

    private val state = app.getSharedPreferences(PREFS,0)
    private fun download(path: String, max: Int, stop: () -> Boolean, out: OutputStream) {
        check(!stop())
        val begin = android.os.SystemClock.elapsedRealtime()
        val cancelled = { stop() || android.os.SystemClock.elapsedRealtime() - begin > 30_000L }
        if (fetch != null) {
            fetch.invoke(path).use { it.copyBounded(out,max,cancelled) }
            return
        }
        val conn = URL("$root/$path").openConnection() as HttpsURLConnection
        try {
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 5000
            conn.readTimeout = 8000
            conn.useCaches = false
            conn.setRequestProperty("Accept-Encoding","identity")
            require(conn.responseCode == 200 && conn.contentLengthLong <= max)
            conn.inputStream.use { it.copyBounded(out,max,cancelled) }
        } finally { conn.disconnect() }
    }

    private fun InputStream.copyBounded(out: OutputStream,max: Int,stop: () -> Boolean) {
        val chunk = ByteArray(16384)
        var size = 0
        while (true) {
            check(!stop())
            val n = read(chunk)
            if (n < 0) break
            size += n
            require(n > 0 && size <= max)
            out.write(chunk,0,n)
        }
    }

    fun refresh(logos: Boolean,stop: () -> Boolean): Result {
        val now = System.currentTimeMillis()
        if (stop() || state.getLong("next",0)-now in 1L..6*HOUR_MS) return Result()
        val epoch = synchronized(lock) { generation }
        var art = false
        var catalog = false
        var failed = false
        try {
            require(root.startsWith("https://"))
            val bytes = ByteArrayOutputStream()
            download("manifest.json",16384,stop,bytes)
            val manifest = JSONObject(bytes.toString("UTF-8"))
            require(manifest.getInt("schema")==1)
            val stamp = manifest.getLong("generated_at")
            require(stamp in (now-168*HOUR_MS)/1000..(now+HOUR_MS)/1000)
            require(stamp >= state.getLong("last",0))
            for (path in listOf("channels.db.gz","logos.tsv.gz")) {
                val isArt = path == "logos.tsv.gz"
                if (stop() || isArt && !logos) break
                val destination = if (isArt) File(app.noBackupFilesDir,"logos.tsv") else snapshot(app)
                try {
                    val expected = manifest.getString(path)
                    require(expected.matches(Regex("[0-9a-f]{64}")))
                    if (state.getString(path,null)==expected && destination.isFile) continue
                    val tmp = File.createTempFile("release-", ".gz", app.cacheDir)
                    try {
                        val digest = MessageDigest.getInstance("SHA-256")
                        DigestOutputStream(tmp.outputStream(),digest).use {
                            download(path,if(isArt) 400000 else 2000000,stop,it)
                        }
                        require(digest.digest().hex() == expected)
                        synchronized(lock) {
                            check(epoch == generation && !stop() && stamp >= state.getLong("last",0))
                            tmp.inputStream().use { compressed ->
                                if (isArt) {
                                    LogoCache.install(app,compressed)
                                    art = true
                                } else {
                                    install(compressed,stop)
                                    catalog = true
                                }
                            }
                            state.edit().putString(path,expected).putLong("last",stamp).apply()
                        }
                    } finally { tmp.delete() }
                } catch (_: Exception) { failed = true }
            }
            synchronized(lock) {
                if (epoch == generation && !failed && !stop()) state.edit().putLong("last",stamp).apply()
            }
        } catch (_: Exception) { failed = true }
        synchronized(lock) {
            if (epoch == generation && !stop()) {
                state.edit().putLong("next",now + if (failed) HOUR_MS else 6*HOUR_MS).apply()
            }
        }
        return Result(art,catalog,failed && !stop())
    }

    internal fun install(input: InputStream,stop: () -> Boolean) {
        val tmp = File.createTempFile("candidate",".db",app.noBackupFilesDir)
        try {
            GZIPInputStream(input).use { stream ->
                tmp.outputStream().use { stream.copyBounded(it,6000000,stop); it.fd.sync() }
            }
            val flags = SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            SQLiteDatabase.openDatabase(tmp.path,null,flags).use { db ->
                val whitespace = Regex("\\s+")
                val schema = db.rawQuery("SELECT sql FROM sqlite_master",null).use { rows ->
                    buildSet {
                        while (rows.moveToNext()) {
                            require(size < expectedSchema.size)
                            add(rows.getString(0).replace(whitespace,""))
                        }
                    }
                }
                require(schema == expectedSchema)
                fun value(sql: String) = db.rawQuery(sql,null).use { check(it.moveToFirst()); it.getString(0) }
                require(value("PRAGMA quick_check")=="ok")
                require(value("SELECT count(*) FROM channel").toInt() in 4800..25000)
                require(value("SELECT count(*) FROM channel WHERE length(id) NOT BETWEEN 1 AND 160 OR id LIKE 'm3u:%' OR length(name) NOT BETWEEN 1 AND 256 OR length(fa)>256 OR length(country)>3 OR length(langs)>512 OR length(cats)>512 OR id NOT IN (SELECT id FROM stream) OR id NOT IN (SELECT id FROM term)") == "0")
                val direct = Regex("""https://[a-zA-Z0-9.-]+(?::443)?/[^\s#?\\]+\.(?:m3u8|mpd)""")
                db.rawQuery("SELECT url FROM stream",null).use { rows ->
                    while (rows.moveToNext()) {
                        if (rows.position % 256 == 0) check(!stop())
                        val url = rows.getString(0)
                        require(url.length <= 1024 && direct.matches(url))
                    }
                }
            }
            check(!stop())
            Files.move(tmp.toPath(),snapshot(app).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING)
        } finally { tmp.delete() }
    }

    companion object {
        private const val PREFS = "static-v1"
        private val lock = Any()
        private var generation = 0L
        private val expectedSchema = setOf(
            "CREATE TABLE channel(id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, fa TEXT NOT NULL, country TEXT NOT NULL, langs TEXT NOT NULL, cats TEXT NOT NULL, priority INTEGER NOT NULL) WITHOUT ROWID",
            "CREATE TABLE term(k TEXT NOT NULL, id TEXT NOT NULL, kind INTEGER NOT NULL, PRIMARY KEY(k,id)) WITHOUT ROWID",
            "CREATE TABLE stream(id TEXT NOT NULL, url TEXT NOT NULL, feed TEXT NOT NULL, lang TEXT NOT NULL, quality TEXT NOT NULL, rank INTEGER NOT NULL)",
            "CREATE TABLE provenance(source TEXT PRIMARY KEY, sha256 TEXT NOT NULL) WITHOUT ROWID",
            "CREATE INDEX priority_index ON channel(priority DESC,id)",
            "CREATE INDEX stream_index ON stream(id,rank)"
        ).mapTo(hashSetOf()) { it.replace(" ","") }

        private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }
        fun snapshot(app: Context) = File(app.noBackupFilesDir,"channels-v1.db")
        fun reset(app: Context) = synchronized(lock) {
            generation++
            Files.deleteIfExists(snapshot(app).toPath())
            LogoCache.reset(app)
            app.getSharedPreferences(PREFS,0).edit().clear().apply()
        }
    }
}
