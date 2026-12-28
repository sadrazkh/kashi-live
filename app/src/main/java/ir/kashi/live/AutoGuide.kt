package ir.kashi.live

import android.content.Context
import java.io.File
import java.io.InputStream
import java.net.URL
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

internal const val HOUR_MS = 3_600_000L

internal fun guideInterval(total:Int,endingSoon:Int):Long = when {
    total <= 0 || endingSoon*4 >= total -> HOUR_MS
    endingSoon > 0 -> 2*HOUR_MS
    else -> 4*HOUR_MS
}

internal fun autoFiles(context: Context): List<File> =
    context.noBackupFilesDir.listFiles()?.filter {
        it.name.startsWith("auto-guide-") && it.extension == "db" && it.isFile
    }?.sortedByDescending { it.lastModified() }.orEmpty()

internal class AutoGuide(
    context: Context,
    private val mirror: String? = null,
    private val fetch: ((String) -> InputStream)? = null
) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("guide-check", Context.MODE_PRIVATE)

    fun refresh(region: String = "fa", force: Boolean = false, cancelled: () -> Boolean = { false }): Int {
        val code = when (region.trim().lowercase(Locale.ROOT)) {
            "ir" -> "fa"
            "uk" -> "gb"
            else -> region.trim().lowercase(Locale.ROOT)
        }
        if (!Regex("[a-z]{2}").matches(code)) return 0
        val now = System.currentTimeMillis()
        Guide.prune(app,now)
        val started = android.os.SystemClock.elapsedRealtime()
        fun expired() = android.os.SystemClock.elapsedRealtime() - started > 45_000
        fun stopped() = cancelled() || expired()
        val country = if (code == "fa") "ir" else code
        val local = "https://dearbulut.github.io/iptv/epg/$country.xml.gz"
        val custom = mirror?.takeIf { it.startsWith("https://") }?.trimEnd('/')?.plus("/epg/$code.xml.gz")
        if (code != "fa") {
            val sources = listOfNotNull(custom,
                if (code == "tr") "https://epgshare01.online/epgshare01/epg_ripper_TR1.xml.gz" else null, local)
            return update(code, sources, now, force, ::stopped)
        }
        // One regional success cannot hide another provider's exclusive stations.
        val feeds = listOf(
            "bundle" to (custom ?: "https://raw.githubusercontent.com/sadrazkh/kashi-live/guide-v1/fa.xml.gz"),
            "fa" to "https://raw.githubusercontent.com/Samhouston010/persiana-tv-epg/main/final.xml.gz",
            "regional" to local
        )
        var total = 0
        var failed = false
        for ((slot,url) in feeds) {
            if (stopped()) break
            val count = update(slot,listOf(url),now,force,::stopped)
            if (count < 0) failed = true else total += count
        }
        return if (failed && total == 0 && !cancelled()) -1 else total
    }

    private fun update(code: String, sources: List<String>, now: Long, force: Boolean,
                       stopped: () -> Boolean): Int {
        val db = Guide(app, code)
        val remaining = prefs.getLong(code,0L) - now
        if (!force && remaining in 1L..6*HOUR_MS && (db.installed() || remaining <= HOUR_MS)) return 0
        val conditional = code == "bundle" && mirror == null
        for (url in sources) {
            if (stopped()) return 0
            var tag: String? = null
            val count = runCatching {
                fun store(input: InputStream) = db.replace(input,now,stopped)
                if (fetch != null) store(fetch.invoke(url)) else {
                    val connection = URL(url).openConnection() as HttpsURLConnection
                    try {
                        connection.connectTimeout = 5000
                        connection.readTimeout = 7000
                        connection.instanceFollowRedirects = false
                        connection.useCaches = false
                        connection.setRequestProperty("Accept-Encoding","identity")
                        if (conditional && db.installed() && !force) {
                            tag = prefs.getString("bundle-etag",null)
                            tag?.let { connection.setRequestProperty("If-None-Match",it) }
                        }
                        val status = connection.responseCode
                        if (status == 304 && tag != null && db.installed()) 0 else {
                            val limit = if (conditional) 500_000 else 4*1024*1024
                            require(status == 200 && connection.contentLengthLong <= limit)
                            if (conditional) tag = connection.getHeaderField("ETag")?.takeIf { it.length in 1..128 }
                            val raw = connection.inputStream
                            store(if (conditional) LimitedInput(raw,{ check(!stopped()) },bytes=limit) else raw)
                        }
                    } finally { connection.disconnect() }
                }
            }.getOrNull()
            if (count != null) {
                val delay = if (conditional) db.bundleInterval(now) else 6*HOUR_MS
                val edit = prefs.edit().putLong(code,now+delay)
                if (code == "bundle") edit.putString("bundle-etag",tag)
                edit.apply()
                return count
            }
        }
        if (stopped()) return 0
        prefs.edit().putLong(code,now+HOUR_MS).apply()
        return -1
    }
}
