package ir.kashi.live

import android.content.Context
import android.os.SystemClock
import android.util.Xml
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

/** Read dated IRIB schedules only. Never follow media, images, scripts or links from a page. */
internal object DomesticGuide {
    private val zone = ZoneId.of("Asia/Tehran")
    private val stamp = DateTimeFormatter.ofPattern("yyyyMMddHHmmss",Locale.ROOT).withZone(ZoneOffset.UTC)
    internal val stations = linkedMapOf(
        "tv3.ir" to "IRIB3.ir", "varzeshtv.ir" to "VarzeshTV.ir", "tvnasim.ir" to "Nasim.ir",
        "namayeshtv" to "NamayeshTV.ir",
        "tv1.ir" to "IRIB1.ir", "tv2.ir" to "IRIB2.ir", "tv4.ir" to "IRIB4.ir",
        "tv5.ir" to "TehranTV.ir", "tv7.ir" to "AmouzeshTV.ir", "doctv.ir" to "IRIBMostanad.ir",
        "salamattv.ir" to "SalamatTV.ir", "qurantv.ir" to "QuranTV.ir"
    )
    // Mixed-channel portals sometimes respond with the first channel's page for a missing key.
    private val portal = mapOf(
        "namayeshtv" to "نمایش", "tamashatv" to "تماشا"
    )
    private val portalTitle = Regex("""<title>\s*جدول پخش شبکه\s+([^<\-]{1,32})\s*-""")
    internal fun fixture(host:String) = if (host in portal) "guide8-$host" else "dom6-$host"
    private val date = Regex("""data-date=["']([0-9-]{10})["']""")
    private val clock = Regex("""text-center['"]>\s*([0-9]{2}:[0-9]{2})\s*</div>""")
    private val title = Regex("""program-name['"]>\s*<a\s[^>]{0,500}?title=['"]([^'"<>]{1,180})['"]""")
    private val duration = Regex("""([0-9]{2}:[0-9]{2}:[0-9]{2})\s*</div>""")
    private val docClock = Regex("""class='time'>\s*<span>([0-9]{2}:[0-9]{2})""")
    private val docTitle = Regex("""<img\s[^>]{0,500}?alt='([^'<>]{1,180})'""")
    private val docDuration = Regex("""مدت\s*:\s*([0-9]{2}:[0-9]{2}(?::[0-9]{2})?)""")
    private const val CAP = 640 * 1024

    internal fun parse(html:String, day:LocalDate, documentary:Boolean = false): List<Programme> {
        if (date.find(html)?.groupValues?.get(1) != day.toString() || !html.contains("</html>",true))
            return emptyList()
        val endTag = if (documentary) "</li>" else "</tr>"
        val events = sortedMapOf<Long,Programme>()
        var offset = 0
        // Times have minute precision. Keep the longest listing for coincident short bumpers.
        for (i in 0 until 600) {
            val end = html.indexOf(endTag,offset)
            if (end < 0) break
            val row = html.substring(maxOf(end-18000,offset),end)
            offset = end+endTag.length
            val at = (if (documentary) docClock else clock).find(row) ?: continue
            val name = (if (documentary) docTitle else title).find(row,at.range.last)?.groupValues?.get(1)
                ?.replace("&amp;","&")?.replace("&quot;","\"")?.trim()?.takeIf { it.isNotBlank() } ?: continue
            val span = (if (documentary) docDuration else duration).find(row,at.range.last)?.groupValues?.get(1)
                ?: continue
            val seconds = runCatching { LocalTime.parse(if (span.length==5) "00:$span" else span).toSecondOfDay() }
                .getOrNull()?.takeIf { it in 1..21600 } ?: continue
            val start = runCatching { day.atTime(LocalTime.parse(at.groupValues[1])).atZone(zone).toInstant().toEpochMilli() }
                .getOrNull() ?: continue
            val stop = start + seconds*1000L
            if (stop > (events[start]?.end ?: 0)) events[start] = Programme(name,start,stop)
        }
        val rows = events.values.toList()
        return rows.mapIndexed { i,p ->
            val next = rows.getOrNull(i+1)?.start
            if (next != null && next-p.end <= 59000) p.copy(end=next) else p
        }
    }

    internal fun download(input:InputStream, cancelled:()->Boolean):String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            check(!cancelled())
            val n = input.read(buf)
            if (n < 0) break
            require(out.size()+n <= CAP)
            out.write(buf,0,n)
        }
        return out.toString("UTF-8")
    }

    internal fun importDay(context:Context, now:Long, cancelled:()->Boolean, page:(String)->String):Int {
        val day = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val bytes = ByteArrayOutputStream()
        val xml = Xml.newSerializer()
        xml.setOutput(bytes,"UTF-8")
        xml.startTag(null,"tv")
        for ((host,id) in stations + ("tamashatv" to "Tamasha.ir")) {
            if (cancelled()) return 0
            val rows = runCatching {
                val html = page(host)
                val expected = portal[host]
                if (expected != null) require(portalTitle.find(html)?.groupValues?.get(1)?.trim() == expected)
                parse(html,day,host=="doctv.ir")
            }.getOrNull() ?: continue
            if (rows.size < 2) continue
            for (p in rows) {
                if (p.end <= now) continue
                xml.startTag(null,"programme").attribute(null,"channel",id)
                    .attribute(null,"start",stamp.format(Instant.ofEpochMilli(p.start)))
                    .attribute(null,"stop",stamp.format(Instant.ofEpochMilli(p.end)))
                xml.startTag(null,"title").text(p.title).endTag(null,"title")
                xml.endTag(null,"programme")
            }
        }
        xml.endTag(null,"tv")
        xml.flush()
        if (cancelled()) return 0
        return Guide(context,"domestic").replace(bytes.toByteArray().inputStream(),now,cancelled)
    }

    fun update(context:Context, force:Boolean, cancelled:()->Boolean):Int {
        val prefs = context.getSharedPreferences("guide-check",0)
        val now = System.currentTimeMillis()
        if (cancelled() || !force && prefs.getLong("domestic",0)-now in 1..25*HOUR_MS) return 0
        val deadline = SystemClock.elapsedRealtime()+35_000L
        val stop = { cancelled() || SystemClock.elapsedRealtime() > deadline }
        val count = runCatching {
            importDay(context,now,cancelled) { host ->
                check(!stop())
                val path = if (host in portal) "iribtv.ir/conductor?ch=$host" else "$host/conductor"
                val conn = URL("https://$path").openConnection() as HttpsURLConnection
                try {
                    conn.instanceFollowRedirects = false
                    conn.connectTimeout = 3000
                    conn.readTimeout = 3500
                    conn.useCaches = false
                    require(conn.responseCode == 200 && conn.contentLengthLong <= CAP)
                    conn.inputStream.use { download(it,stop) }
                } finally { conn.disconnect() }
            }
        }.getOrDefault(0)
        if (!cancelled()) {
            val nextDay = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1)
                .atStartOfDay(zone).plusMinutes(5).toInstant().toEpochMilli()
            prefs.edit().putLong("domestic",if (count > 0) nextDay else now+2*HOUR_MS).apply()
        }
        return count
    }
}
