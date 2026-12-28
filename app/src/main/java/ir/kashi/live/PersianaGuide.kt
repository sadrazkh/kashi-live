package ir.kashi.live

import android.content.Context
import android.os.SystemClock
import android.util.JsonReader
import android.util.JsonToken
import android.util.Xml
import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.io.InputStream
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

/** Public day listings. Use the provider's Unix seconds, including across UTC midnight. */
internal object PersianaGuide {
    private val ids = listOf("Cinema","Comedy","Docs","Family","Fight","Folk","Iranian",
        "Junior","Korea","Medical","Nostalgia","Plus","Podcast","Reality","Series","SetMix",
        "Travel","Turkiye","Voyage").associate { station ->
        val slug = when (station) {
            "Turkiye" -> "turkey"
            "Podcast", "Voyage" -> station // Broadcaster channel IDs are case-sensitive.
            else -> station.lowercase(Locale.ROOT)
        }
        slug to "Persiana$station.fr"
    }
    private val stamp = DateTimeFormatter.ofPattern("yyyyMMddHHmmss",Locale.ROOT).withZone(ZoneOffset.UTC)
    private const val CAP = 1024 * 1024

    fun update(context: Context, force: Boolean, cancelled: () -> Boolean): Int {
        if (cancelled()) return 0
        val prefs = context.getSharedPreferences("guide-check",0)
        val now = System.currentTimeMillis()
        if (!force && prefs.getLong("persiana",0L) - now in 1L..6*HOUR_MS) return 0
        val deadline = SystemClock.elapsedRealtime()+18_000
        val stop = { cancelled() || SystemClock.elapsedRealtime() > deadline }
        val utc = Instant.ofEpochMilli(now).atZone(ZoneOffset.UTC)
        val today = utc.toLocalDate()
        val days = mutableListOf(today,today.plusDays(1))
        if (utc.hour < 6) days.add(today.minusDays(1))
        val count = runCatching {
            val data = combine(days,now,stop) { day ->
                val connection = URL("https://persianagroup.tv/api/v1/programs?date=$day")
                    .openConnection() as HttpsURLConnection
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 4000
                connection.readTimeout = 5000
                connection.useCaches = false
                connection.setRequestProperty("Accept","application/json")
                try {
                    require(connection.responseCode == 200 && connection.contentLengthLong <= CAP)
                    object : FilterInputStream(connection.inputStream) {
                        override fun close() {
                            try { super.close() } finally { connection.disconnect() }
                        }
                    }
                } catch (e: Exception) { connection.disconnect(); throw e }
            }
            Guide(context,"persiana").replace(data,now,stop)
        }.getOrDefault(0)
        if (!cancelled()) prefs.edit().putLong("persiana",now + if(count>0) 6*HOUR_MS else HOUR_MS).apply()
        return count
    }

    internal fun combine(days: List<LocalDate>, now: Long, stop: () -> Boolean,
                         open: (LocalDate) -> InputStream): InputStream {
        require(days.size in 1..3)
        val bytes = ByteArrayOutputStream()
        val xml = Xml.newSerializer()
        xml.setOutput(bytes,"UTF-8")
        xml.startTag(null,"tv")
        var total = 0
        var validDays = 0
        for (day in days) {
            check(!stop())
            val rows = mutableListOf<Pair<String,Programme>>()
            // Validate every response before admitting any of its rows.
            try {
                val midnight = day.atStartOfDay(ZoneOffset.UTC).toEpochSecond()
                var date = ""
                var listSeen = false
                val limited = object : FilterInputStream(open(day)) {
                    var left = CAP
                    override fun read(b: ByteArray, off: Int, len: Int): Int {
                        check(!stop())
                        return super.read(b,off,len).also {
                            if (it > 0) { left -= it; require(left >= 0) }
                        }
                    }
                }
                JsonReader(limited.reader(Charsets.UTF_8)).use { r ->
                    fun field() = when(r.peek()) {
                        JsonToken.STRING, JsonToken.NUMBER -> r.nextString()
                        else -> { r.skipValue(); "" }
                    }
                    r.beginObject()
                    while (r.hasNext()) when (r.nextName()) {
                        "date" -> date = field()
                        "programs" -> {
                            require(!listSeen)
                            listSeen = true
                            r.beginArray()
                            while (r.hasNext()) {
                                check(!stop())
                                require(++total <= 2400)
                                var channel = ""
                                var fa = ""
                                var en = ""
                                var start = 0L
                                var end = 0L
                                r.beginObject()
                                while (r.hasNext()) when (r.nextName()) {
                                    "channel_id" -> channel = field()
                                    "title_fa" -> fa = field()
                                    "title_en" -> en = field()
                                    "starts_at" -> start = field().toLongOrNull() ?: 0
                                    "ends_at" -> end = field().toLongOrNull() ?: 0
                                    else -> r.skipValue()
                                }
                                r.endObject()
                                val id = ids[channel] ?: continue
                                if (start !in midnight until midnight+86400 || end !in start+1..start+21600 ||
                                    end <= now/1000 || start*1000 >= now+48*HOUR_MS) continue
                                val title = listOf(fa,en).map { it.trim() }.firstOrNull { name ->
                                    name.length in 1..160 && name.any { it.isLetterOrDigit() } &&
                                        name.none { it.isISOControl() }
                                } ?: continue
                                rows.add(id to Programme(title,start*1000,end*1000))
                            }
                            r.endArray()
                        }
                        else -> r.skipValue()
                    }
                    r.endObject()
                    require(listSeen && date == day.toString() && r.peek() == JsonToken.END_DOCUMENT)
                }
            } catch (e:Exception) {
                check(!stop())
                require(total <= 2400)
                if (days.size==1) throw e
                continue
            }
            validDays++
            for ((id,p) in rows) {
                xml.startTag(null,"programme").attribute(null,"channel",id)
                    .attribute(null,"start",stamp.format(Instant.ofEpochMilli(p.start)))
                    .attribute(null,"stop",stamp.format(Instant.ofEpochMilli(p.end)))
                    .startTag(null,"title").text(p.title).endTag(null,"title").endTag(null,"programme")
            }
        }
        require(validDays>0 && !stop())
        xml.endTag(null,"tv")
        xml.flush()
        return bytes.toByteArray().inputStream()
    }
}
