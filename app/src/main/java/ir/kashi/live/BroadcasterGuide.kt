package ir.kashi.live

import android.content.Context
import android.util.Xml
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URL
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.net.ssl.HttpsURLConnection
import org.json.JSONArray
import org.json.JSONTokener

/** Read only public schedule fields. No browser, JavaScript interpreter or linked resources. */
internal object BroadcasterGuide {
    private const val channel = "IranInternational.uk"
    private val fmt = DateTimeFormatter.ofPattern("yyyyMMddHHmmss", Locale.ROOT).withZone(ZoneOffset.UTC)
    private const val limit = 480 * 1024
    private val duration = Regex("""(\d{2}):([0-5]\d):([0-5]\d):\d{2}""")

    fun update(context: Context, force: Boolean, cancelled: () -> Boolean): Int {
        val prefs = context.getSharedPreferences("guide-check",0)
        val now = System.currentTimeMillis()
        if (cancelled() || !force && prefs.getLong("intl",0)-now in 1L..6*HOUR_MS) return 0
        val db = Guide(context, "ii")
        val count = runCatching {
            val conn = URL("https://www.iranintl.com/en/tvschedule").openConnection() as HttpsURLConnection
            try {
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 5000
                conn.readTimeout = 7000
                conn.useCaches = false
                require(conn.responseCode == 200 && conn.contentLengthLong <= limit)
                val data = conn.inputStream.use { parse(it,cancelled) }
                db.replace(data,now,cancelled)
            } finally { conn.disconnect() }
        }.getOrDefault(0)
        if (!cancelled()) prefs.edit().putLong("intl",now+if(count>0) 6*HOUR_MS else HOUR_MS).apply()
        return count
    }

    fun parse(input: InputStream, cancelled: () -> Boolean): InputStream {
        val buffer = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        val deadline = android.os.SystemClock.elapsedRealtime()+15000
        while (true) {
            check(!cancelled() && android.os.SystemClock.elapsedRealtime()<deadline)
            val n = input.read(chunk)
            if (n<0) break
            require(buffer.size()+n<=limit)
            buffer.write(chunk,0,n)
        }
        val text = buffer.toString("UTF-8")
        val start = text.indexOf("\\\"scheduleData\\\":[")
        require(start >= 0)
        val index = text.lastIndexOf("self.__next_f.push([1,", start)
        require(index >= 0)
        val payload = JSONTokener(text.substring(index+"self.__next_f.push([1,".length)).nextValue() as String
        val array = JSONTokener(payload.substringAfter("\"scheduleData\":","")).nextValue() as JSONArray
        require(array.length() in 1..10)
        val result = ByteArrayOutputStream()
        val out = Xml.newSerializer()
        out.setOutput(result,"UTF-8")
        out.startTag(null,"tv")
        for (d in 0 until array.length()) {
            check(!cancelled())
            val items = array.getJSONObject(d).getJSONArray("items")
            require(items.length() <= 192)
            for (j in 0 until items.length()) {
                val item = items.getJSONObject(j)
                if (!item.optString("id").startsWith("btsschedule.iitv.")) continue
                val title = item.optJSONObject("programme")?.optString("title")?.trim().orEmpty()
                if (title.isBlank() || title == "null") continue
                val at = Instant.parse(item.getString("broadcastTime"))
                val (h,m,s) = duration.matchEntire(item.optString("duration"))?.destructured ?: continue
                val seconds = h.toLong()*3600+m.toLong()*60+s.toLong()
                if (seconds !in 1L..86400) continue
                out.startTag(null,"programme").attribute(null,"channel",channel)
                    .attribute(null,"start",fmt.format(at)).attribute(null,"stop",fmt.format(at.plusSeconds(seconds)))
                    .startTag(null,"title").text(title.take(160)).endTag(null,"title").endTag(null,"programme")
            }
        }
        out.endTag(null,"tv")
        out.flush()
        return result.toByteArray().inputStream()
    }
}
