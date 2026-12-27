package ir.kashi.live

import java.io.FilterInputStream
import java.io.InputStream
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

internal object UtcSatellite {
    private const val BBC="BBCPersian.uk"
    private const val SAT="Sat7Pars.cy"
    private const val CAP=192*1024

    fun request(id:String,day:LocalDate):InputStream {
        val url=if (id==SAT) "https://sat7pars.com/Page/Broad-cast-schedule"
            else "https://wspartners.bbc.com/graphql"
        val conn=URL(url).openConnection() as HttpsURLConnection
        conn.connectTimeout=3000
        conn.readTimeout=4000
        conn.instanceFollowRedirects=false
        try {
            if(id==BBC) {
                val query="""{dayBroadcasts(channel:"bbc_persian_tv",date:"$day"){broadcasts{brand title start end offAir}}}"""
                val bytes=JSONObject().put("query",query).toString().toByteArray()
                conn.doOutput=true
                conn.requestMethod="POST"
                conn.setRequestProperty("Content-Type","application/json")
                conn.setFixedLengthStreamingMode(bytes.size)
                conn.outputStream.use { it.write(bytes) }
            }
            require(conn.responseCode==200 && conn.contentLengthLong<=CAP)
            return object:FilterInputStream(conn.inputStream) {
                override fun close() { try { super.close() } finally { conn.disconnect() } }
            }
        } catch(e:Exception) { conn.disconnect(); throw e }
    }

    private fun bbc(page:String,day:LocalDate):List<Programme> {
        val root=JSONObject(page)
        require(!root.has("errors"))
        val rows=root.getJSONObject("data").getJSONObject("dayBroadcasts").getJSONArray("broadcasts")
        require(rows.length() in 1..96)
        return (0 until rows.length()).mapNotNull { index ->
            val row=rows.getJSONObject(index)
            if (row.optBoolean("offAir") || row.isNull("brand")) return@mapNotNull null
            val start=Instant.parse(row.getString("start"))
            if (start.atOffset(ZoneOffset.UTC).toLocalDate()!=day) return@mapNotNull null
            Programme(row.getString("brand").trim(),start.toEpochMilli(),Instant.parse(row.getString("end")).toEpochMilli())
        }
    }

    private val satRow = Regex("""class="sat7-broadcast-show"[\s>]""")
    private val satTime = Regex("""(?s)air-time-hour">([0-9]{1,2})<.{1,220}?air-time-minutes">([0-9]{2})<.{1,140}?air-time-period">(AM|PM)<""")
    private val entity=Regex("""&#(x[0-9A-Fa-f]{1,6}|[0-9]{1,7});""")
    private val satTitle = Regex("""class="sat7-broadcast-show-title">\s*([^<]{1,1280})<""")
    private fun pars(page:String,day:LocalDate):List<Programme> {
        require("""class="sat7-broadcast-schedule-calendar-link active" data-id="$day"""" in page && "</html>" in page)
        val rows=satRow.split(page,98).drop(1)
        require(rows.size in 2..96)
        val base=day.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        var previous=-1
        var crossed=false
        val slots=rows.mapIndexed { i,row ->
            val parts=requireNotNull(satTime.find(row)).groupValues
            val hour=parts[1].toInt()
            val minute=parts[2].toInt()
            require(hour in 1..12 && minute in 0..59)
            var at=(hour%12 + if(parts[3]=="PM") 12 else 0)*60+minute
            if (i==0 && at>=21*60) at-=1440
            if (previous>=21*60 && at<3*60) crossed=true
            if (crossed) at+=1440
            require(i==0 || at>previous)
            previous=at
            val raw=satTitle.find(row)?.groupValues?.get(1)?.trim().orEmpty()
            val title=entity.replace(raw) {
                val n=it.groupValues[1]
                val code=if(n.startsWith("x")) n.substring(1).toInt(16) else n.toInt()
                if(code in 32..0x10ffff && code !in 0xd800..0xdfff) String(Character.toChars(code)) else ""
            }.replace("&amp;","&")
            Programme(title,base+at*60_000L,0L)
        }
        return slots.zipWithNext { a,b -> a.copy(end=b.start) }
            .filter { it.start<base+24*HOUR_MS && it.end-it.start<=3*HOUR_MS }
    }

    fun ingest(now:Long,stop:()->Boolean,fetch:(String,LocalDate)->InputStream,emit:(String,Programme)->Unit) {
        val utc=Instant.ofEpochMilli(now).atOffset(ZoneOffset.UTC).toLocalDate()
        for ((id,day) in listOf(BBC to utc,SAT to utc,BBC to utc.plusDays(1))) {
            check(!stop())
            runCatching {
                val page=fetch(id,day).use { input ->
                    val data=java.io.ByteArrayOutputStream()
                    val chunk=ByteArray(4096)
                    while(true) {
                        check(!stop())
                        val n=input.read(chunk)
                        if(n<0) break
                        require(n>0 && data.size()+n<=CAP)
                        data.write(chunk,0,n)
                    }
                    data.toString("UTF-8")
                }
                val rows=if (id==BBC) bbc(page,day) else pars(page,day)
                rows.forEach { emit(id,it) }
            }
        }
        check(!stop())
    }
}
