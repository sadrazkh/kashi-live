package ir.kashi.live

import android.content.Context
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** Only accept broadcast keys already mapped by the catalog. Never read third-party stream URLs. */
internal object RadioTelevision {
    fun ids(app:Context) = Catalog(app).use { it.broadcastKeys() }

    fun update(app:Context,force:Boolean,cancelled:()->Boolean): Int {
        val prefs = app.getSharedPreferences("guide-check",0)
        val now = System.currentTimeMillis()
        if (cancelled() || !force && prefs.getLong("rb",0)-now in 1..6*HOUR_MS) return 0
        val count = runCatching {
            val started = android.os.SystemClock.elapsedRealtime()
            val link = URL("https://raw.githubusercontent.com/kgkaku/IRIB-Live-Channels-Playlist/refs/heads/main/epg.xml")
            val conn = link.openConnection() as HttpsURLConnection
            try {
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 4500
                conn.readTimeout = 6000
                conn.useCaches = false
                require(conn.responseCode == 200 && conn.contentLengthLong <= 4*1024*1024)
                Guide(app,"rb").replace(conn.inputStream,now) {
                    cancelled() || android.os.SystemClock.elapsedRealtime()-started > 20000
                }
            } finally { conn.disconnect() }
        }.getOrDefault(0)
        if (!cancelled()) prefs.edit().putLong("rb",now+if(count>0) 2*HOUR_MS else HOUR_MS).apply()
        return count
    }
}
