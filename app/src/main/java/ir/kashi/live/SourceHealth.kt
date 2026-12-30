package ir.kashi.live

import android.content.Context
import android.util.Base64
import androidx.media3.common.PlaybackException
import java.security.MessageDigest
import kotlin.math.abs

/** The catalog worker reads a snapshot. Only the visible player and settings write on main. */
internal class SourceHealth(context: Context, private val now: () -> Long = System::currentTimeMillis) {
    private val prefs = context.getSharedPreferences("source_health", Context.MODE_PRIVATE)
    private val pins = context.getSharedPreferences("preferred_sources", Context.MODE_PRIVATE)
    private val library = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    private val pictures = context.getSharedPreferences("live-hd", Context.MODE_PRIVATE)
    fun rememberPicture(channel:String,height:Int) {
        if(!enabled || channel.isBlank() || height<720) return
        val edit=pictures.edit()
        if(pictures.all.size>=CAPACITY) edit.clear()
        edit.putLong(channel,MARK + (now() shl 14) + height.coerceAtMost(16383)).apply()
    }

    private fun pictureTime(value:Long)=if (value>=MARK) (value-MARK) ushr 14 else value

    fun pictureLabel(id:String):String {
        if (!enabled) return ""
        val value=pictures.getLong(id,0)
        if (value<MARK || now()-pictureTime(value) !in 0L until 24*HOUR_MS) return ""
        return qualityBadge((value and 16383).toInt())
    }

    fun observedHd():Set<String> {
        if(!enabled) return emptySet()
        val time=now()
        return pictures.all.filterValues { it is Long && time-pictureTime(it) in 0L until 24*HOUR_MS }.keys
    }

    private val enabled get() = library.getBoolean("remember", true)

    private fun key(source: Source): String {
        val identity = source.lang + "\u0000" + source.feed + "\u0000" + source.url
        return digest(if (Names.elsewhere()) "remote\u0000" + identity else identity)
    }

    private fun digest(identity:String):String {
        val digest = MessageDigest.getInstance("SHA-256").digest(identity.toByteArray())
        return Base64.encodeToString(digest, 0, 16, Base64.NO_WRAP or Base64.NO_PADDING)
    }

    // Older releases stored wall time alone. Successes add a marker and 10 bits of cost.
    private fun stamp(value: Long): Long = if (value >= MARK) (value - MARK) ushr 10 else abs(value)

    private fun rank(value: Any?, time: Long): Long {
        val result = score(value,time)
        if (result <= 0) return result
        val cost = if (value is Long && value >= MARK) value and 1023L else 0L
        // Within one point prefer the more recent sample. Age matters over a few hours.
        return result - cost * 600_000L
    }

    private fun score(value: Any?, time: Long): Long {
        if (value !is Long || value == Long.MIN_VALUE) return 0L
        val age = time - stamp(value)
        return when {
            age < 0 -> 0L
            value > 0 && age < 24 * 60 * 60_000L -> stamp(value)
            value < 0 && age < 5 * 60_000L -> value
            else -> 0L
        }
    }

    // Some Android decoders stop after the first frames on these interlaced feeds.
    fun needsProof(source:Source):Boolean {
        val url=source.url
        return (url.startsWith("https://cp12.adabmedia.com/hls/") ||
            url.startsWith("https://cp13.adabmedia.com/hls/")) &&
            (url.endsWith("/gmfood2/stream.m3u8") || url.endsWith("/gmkid/stream.m3u8"))
    }

    // Hardware capability permits one last-resort trial, never promotion.
    // Only a sustained decoded picture can make that route a preferred source.
    fun manualOnly(source:Source):Boolean {
        if (!needsProof(source)) return false
        if (!enabled) return true
        return trialBlocked(prefs.getLong(key(source),0L),hardwareAvc)
    }

    internal fun trialBlocked(value:Long, capable:Boolean):Boolean {
        if (score(value,now())>0) return false
        return !capable || (value < 0 && now() - stamp(value) in 0L until 24*HOUR_MS)
    }

    // The first item may be an explicit manual choice. Keep its working alternatives.
    fun retrySources(input:List<Source>) = input.filterIndexed { index, source ->
        index==0 || !manualOnly(source)
    }

    fun rejectTrial(source:Source) {
        if (needsProof(source) && enabled && score(prefs.getLong(key(source),0L),now())>=0L) record(source,false)
    }

    fun frozen(source:Source) {
        if (needsProof(source)) record(source,false)
    }

    /** Rank before binding the source picker. Never reorder an explicit choice or an active retry. */
    fun order(input: List<Source>, channel: String = ""): List<Source> {
        if (input.size < 2 || !enabled) return input
        val first = input.first()
        val slots = input.indices.filter { input[it].feed == first.feed && input[it].lang == first.lang }
        if (slots.size < 2) return input
        val state = prefs.all
        val pin = if (channel.isBlank()) null else pins.getString(digest(channel),null)
        if (state.isEmpty() && pin == null) return input
        val time = now()
        val ranked = slots.map {
            val id = key(input[it])
            val value = rank(state[id],time)
            input[it] to when {
                needsProof(input[it]) && value<=0 -> Long.MIN_VALUE
                value>=0 && id==pin -> Long.MAX_VALUE
                else -> value
            }
        }
            .sortedByDescending { it.second }
        return input.toMutableList().apply {
            slots.forEachIndexed { i, index -> this[index] = ranked[i].first }
        }
    }

    fun preferred(channel:String, source:Source) =
        enabled && pins.getString(digest(channel),null) == key(source)

    fun togglePin(channel:String, source:Source):Boolean {
        if (!enabled) return false
        val name = digest(channel)
        val edit = pins.edit()
        if (preferred(channel,source)) edit.remove(name)
        else {
            if (!pins.contains(name) && pins.all.size >= CAPACITY) edit.remove(pins.all.keys.first())
            edit.putString(name,key(source))
        }
        edit.apply()
        return true
    }

    fun report(channel:String, source:Source) {
        if (preferred(channel,source)) pins.edit().remove(digest(channel)).apply()
        record(source,false)
    }

    fun label(source:Source):String {
        if (!needsProof(source) || recentSuccess(listOf(source))) return evidence(source)
        val failed=enabled && prefs.getLong(key(source),0L).let { it<0 && now()-stamp(it) in 0L until 24*HOUR_MS }
        return when {
            failed -> liveText("توقف اخیر · دستی","Recent failure · manual")
            manualOnly(source) -> liveText("آزمون دستی","Manual test")
            else -> liveText("تأیید نشده","Unverified")
        }
    }

    fun evidence(source:Source):String {
        if(!enabled) return ""
        val value=score(prefs.getLong(key(source),0L),now())
        return when {
            value>0 -> liveText("پخش موفق", "Played")
            value<0 -> liveText("خطای اخیر", "Recent error")
            else -> liveText("بدون سابقه", "No history")
        }
    }

    fun recentSuccess(sources: List<Source>) = lastSuccess(sources) > 0

    fun lastSuccess(sources: List<Source>):Long {
        if (!enabled) return 0
        val time = now()
        return sources.maxOfOrNull { score(prefs.getLong(key(it),0), time) }?.coerceAtLeast(0) ?: 0L
    }

    fun stable(source: Source, startupMs: Long = 0, stalls: Int = 0, bufferingMs: Long = 0,
               replacedAfterStalls: Source? = null, videoHeight: Int = 0) {
        // A burst alone may be a network issue. Wait for a working equivalent on this device.
        if (replacedAfterStalls != null && replacedAfterStalls.url != source.url &&
            replacedAfterStalls.feed == source.feed && replacedAfterStalls.lang == source.lang) {
            record(replacedAfterStalls, false)
        }
        // A single stall outweighs the full picture bonus. Unknown heights retain legacy scoring.
        val pictureCost = when (videoHeight) {
            in 1..479 -> 20
            in 480..719 -> 14
            in 720..1079 -> 5
            else -> 0
        }
        val cost = startupMs.coerceIn(0,12_000) / 100 + pictureCost +
            stalls.coerceIn(0,8) * 50 + bufferingMs.coerceIn(0,24_000) / 100
        record(source,true,cost)
    }

    fun failed(source: Source, code: Int) {
        when (code) {
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED -> record(source, false)
        }
    }

    private fun record(source: Source, success: Boolean, cost: Long = 0L) {
        if (!enabled) return
        val time = now()
        if (time <= 0) return
        val id = key(source)
        val edit = prefs.edit()
        val retained = prefs.all.mapNotNull { (name, value) ->
            val stamp = score(value, time)
            when {
                name == id -> null
                stamp == 0L && value is Long && value < 0 && time + value in 0L until 24*HOUR_MS ->
                    name to -value
                stamp == 0L -> { edit.remove(name); null }
                else -> name to abs(stamp)
            }
        }
        if (retained.size >= CAPACITY) {
            retained.sortedByDescending { it.second }.drop(CAPACITY - 1).forEach { edit.remove(it.first) }
        }
        edit.putLong(id, if (success) MARK + (time shl 10) + cost else -time).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
        pins.edit().clear().apply()
        pictures.edit().clear().apply()
    }

    private companion object {
        val hardwareAvc by lazy {
            android.os.Build.VERSION.SDK_INT >= 29 && runCatching {
                android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
                    !info.isEncoder && info.isHardwareAccelerated && !info.isAlias &&
                        !info.name.contains("goldfish",true) && !info.name.contains("ranchu",true) &&
                        "video/avc" in info.supportedTypes &&
                        info.getCapabilitiesForType("video/avc").videoCapabilities
                            ?.areSizeAndRateSupported(1920,1080,25.0)==true
                }
            }.getOrDefault(false)
        }
        const val CAPACITY = 96
        const val MARK = 1L shl 61
    }
}

/** Local evidence only. A second address alone does not establish independent failover. */
internal fun channelStatus(context:Context, id:String, sources:List<Source>, shows:List<Programme>, now:Long):String {
    val paths = sources.distinctBy { it.url }
    val health = SourceHealth(context) { now }
    val successes = paths.count { health.recentSuccess(listOf(it)) }
    val last = health.lastSuccess(paths)
    val samples = paths.count { RecordProbe.verified(context,it.url) }
    val guide = shows.firstOrNull { it.end>now && it.start<now+24*HOUR_MS }
    val hd = id in health.observedHd()
    val status = listOf(
        liveText("تعداد نشانی‌های پخش", "Stream addresses") + "   " + paths.size,
        liveText("نشانی‌های موفق در ۲۴ ساعت گذشته", "Played in the past 24h") + "   " + successes,
        liveText("آخرین پخش موفق", "Last successful playback") + "   " + if (last>0) last.whenLabel() else "—",
        liveText("نمونه‌های موفق ضبط در ۲۴ ساعت گذشته", "Recording samples passed in 24h") + "   " + samples,
        if (hd) liveText("پخش اچ‌دی در ۲۴ ساعت گذشته", "HD observed in 24h") else "",
        if (guide==null) liveText("بدون جدول در ۲۴ ساعت آینده", "No listings in the next 24h")
        else (if (guide.start<=now) liveText("اکنون", "Now") else guide.start.whenLabel())+"   "+guide.title,
        liveText("بر اساس داده‌های همین دستگاه", "Based on this device’s records")
    )
    return status.filter { it.isNotBlank() }.joinToString("\n").faDigits()
}
