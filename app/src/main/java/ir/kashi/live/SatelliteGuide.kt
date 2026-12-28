package ir.kashi.live

import android.content.Context
import android.os.SystemClock
import android.util.Xml
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

/** Day and clock values in these schedules use Tehran wall time. */
internal object SatelliteGuide {
    private const val FILM = "iFilm2.ir"
    private const val PERSIAN = "iFilmPersian.ir"
    private const val VOA = "VoATVPersian.us"
    private const val CAP = 192 * 1024
    private val tehran = ZoneOffset.ofHoursMinutes(3,30)
    private val stamp = DateTimeFormatter.ofPattern("yyyyMMddHHmmss",Locale.ROOT).withZone(ZoneOffset.UTC)

    fun update(context: Context, force: Boolean, cancelled: () -> Boolean): Int {
        val prefs = context.getSharedPreferences("guide-check",0)
        val now = System.currentTimeMillis()
        if (cancelled() || !force && prefs.getLong("satellite",0)-now in 1L..6*HOUR_MS) return 0
        val deadline = SystemClock.elapsedRealtime()+22_000
        val stop = { cancelled() || SystemClock.elapsedRealtime() >= deadline }
        val today = Instant.ofEpochMilli(now).atOffset(tehran).toLocalDate()
        val count = runCatching {
            val data = encode(listOf(today,today.plusDays(1)),now,cancelled,additional={ id,day ->
                check(!stop())
                UtcSatellite.request(id,day)
            }) { id,day ->
                check(!stop())
                val url = if (id == FILM || id == PERSIAN) {
                    val host = if (id == FILM) "fa2" else "www"
                    "https://$host.ifilmtv.ir/Schedule/GetItemInDay?strDate=$day%2000%3A00%3A00"
                }
                else "https://ir.voanews.com/schedule/tv/86/${day.year}/${day.monthValue}/${day.dayOfMonth}"
                val conn = URL(url).openConnection() as HttpsURLConnection
                conn.connectTimeout = 3000
                conn.readTimeout = 4000
                conn.instanceFollowRedirects = false
                try {
                    require(conn.responseCode == 200 && conn.contentLengthLong <= CAP)
                    object : FilterInputStream(conn.inputStream) {
                        override fun close() { try { super.close() } finally { conn.disconnect() } }
                    }
                } catch (e:Exception) { conn.disconnect(); throw e }
            }
            Guide(context,"satellite").replace(data,now,cancelled)
        }.getOrDefault(0)
        if (!cancelled()) prefs.edit().putLong("satellite",now+if(count>0) 6*HOUR_MS else HOUR_MS).apply()
        return count
    }

    private val selected = Regex("""href="/schedule/tv/86/(\d{4})/(\d\d?)/(\d\d?)"[^>]{0,400}calendar__day-link--selected""")
    private val range = Regex("""schedule__time [^>]{0,100}>\s*([0-9]{2}:[0-9]{2}) - ([0-9]{2}:[0-9]{2})</span>""")
    private val heading = Regex("""<h4 class="schedule__item-title[^"]{0,80}">\s*(?:<a [^>]{1,300}>\s*)?([^<]{1,250})""")
    private fun time(day: LocalDate, value: String) =
        day.atTime(LocalTime.parse(value)).toInstant(tehran).toEpochMilli()

    private fun voa(page:String, day:LocalDate):List<Programme> {
        val date = requireNotNull(selected.find(page)).groupValues
        require(LocalDate.of(date[1].toInt(),date[2].toInt(),date[3].toInt()) == day)
        val rows = range.findAll(buildString(page.length) { for(c in page) append(c.digitToIntOrNull()?.digitToChar() ?: c) }).take(97).toList()
        require(rows.size <= 96)
        return rows.mapIndexedNotNull { index,match ->
            val title = heading.find(page,match.range.last)?.takeIf {
                it.range.first < (rows.getOrNull(index+1)?.range?.first ?: page.length)
            }?.groupValues?.get(1)?.trim()?.replace("&amp;","&") ?: return@mapIndexedNotNull null
            var start = time(day,match.groupValues[1])
            var end = time(day,match.groupValues[2])
            if (end < start) {
                if (index == 0 && rows.size>1 && rows[1].groupValues[1] < match.groupValues[1])
                    start -= 24*HOUR_MS
                else end += 24*HOUR_MS
            }
            Programme(title,start,end)
        }
    }

    internal fun encode(days: List<LocalDate>, now: Long, stop: () -> Boolean,
                        additional: ((String,LocalDate) -> InputStream)? = null,
                        fetch: (String,LocalDate) -> InputStream): InputStream {
        require(days.size in 1..2)
        val films = mapOf(FILM to sortedMapOf<Long,String>(), PERSIAN to sortedMapOf<Long,String>())
        val news = mutableListOf<Programme>()
        for (day in days) for (id in listOf(FILM,VOA,PERSIAN)) {
            check(!stop())
            runCatching {
                val page = fetch(id,day).use { input ->
                    val bytes = ByteArrayOutputStream()
                    val chunk = ByteArray(4096)
                    while (true) {
                        check(!stop())
                        val n = input.read(chunk)
                        if (n < 0) break
                        require(n > 0 && bytes.size()+n <= CAP)
                        bytes.write(chunk,0,n)
                    }
                    bytes.toString("UTF-8")
                }
                if (id == VOA) news.addAll(voa(page,day))
                else {
                    val rows = JSONArray(page)
                    require(rows.length() <= 96)
                    val items = (0 until rows.length()).associate {
                        val row = rows.getJSONObject(it)
                        val start = time(day,row.getString("Time"))
                        require(row.getString("Date") == "/Date($start)/")
                        start to row.getString("Title").trim()
                    }
                    films.getValue(id).putAll(items)
                }
            }
        }
        check(!stop())
        val output = ByteArrayOutputStream()
        val xml = Xml.newSerializer()
        xml.setOutput(output,"UTF-8")
        xml.startTag(null,"tv")
        fun emit(id:String,p:Programme) {
            if (p.end <= now || p.end-p.start !in 1..6*HOUR_MS || p.title.length !in 1..160 ||
                p.title.none { it.isLetterOrDigit() } || p.title.any { it.isISOControl() }) return
            xml.startTag(null,"programme").attribute(null,"channel",id)
                .attribute(null,"start",stamp.format(Instant.ofEpochMilli(p.start)))
                .attribute(null,"stop",stamp.format(Instant.ofEpochMilli(p.end)))
                .startTag(null,"title").text(p.title).endTag(null,"title").endTag(null,"programme")
        }
        if (additional!=null) UtcSatellite.ingest(now,stop,additional,::emit)
        news.distinctBy { it.start }.forEach { emit(VOA,it) }
        for ((id,film) in films) film.entries.zipWithNext { a,b ->
            if (b.key-a.key <= 3*HOUR_MS) emit(id,Programme(a.value,a.key,b.key))
        }
        xml.endTag(null,"tv")
        xml.flush()
        return output.toByteArray().inputStream()
    }
}
