package ir.kashi.live

import android.content.Context
import java.io.File
import java.io.InputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection

internal const val HOUR_MS = 3_600_000L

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
        val code = if (region.equals("ir", true)) "fa" else region.lowercase()
        if (!Regex("[a-z]{2}").matches(code)) return 0
        val sources = buildList {
            if (mirror?.startsWith("https://") == true) add(mirror.trimEnd('/') + "/epg/$code.xml.gz")
            when (code) {
                "fa" -> {
                    val root = "https://raw.githubusercontent.com/Samhouston010/persiana-tv-epg/main/"
                    add(root + "final.xml.gz")
                    add(root + "irib.xml.gz")
                }
                "tr" -> add("https://epgshare01.online/epgshare01/epg_ripper_TR1.xml.gz")
            }
        }
        if (sources.isEmpty()) return 0
        val now = System.currentTimeMillis()
        val db = Guide(app, code)
        val remaining = prefs.getLong(code,0L) - now
        if (!force && remaining in 1L..6*HOUR_MS && (db.installed() || remaining <= HOUR_MS)) return 0
        for (url in sources) {
            if (cancelled()) return 0
            val count = runCatching {
                fun store(input: InputStream) = db.replace(input, now, cancelled)
                if (fetch != null) store(fetch.invoke(url)) else {
                    val connection = URL(url).openConnection() as HttpsURLConnection
                    try {
                        connection.connectTimeout = 5000
                        connection.readTimeout = 7000
                        connection.instanceFollowRedirects = false
                        connection.useCaches = false
                        connection.setRequestProperty("Accept-Encoding","identity")
                        require(connection.responseCode == 200 && connection.contentLengthLong <= 16*1024*1024)
                        store(connection.inputStream)
                    } finally {
                        connection.disconnect()
                    }
                }
            }.getOrNull()
            if (count != null) {
                prefs.edit().putLong(code,now+6*HOUR_MS).apply()
                return count
            }
        }
        if (cancelled()) return 0
        prefs.edit().putLong(code,now+HOUR_MS).apply()
        return -1
    }
}
