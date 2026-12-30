package ir.kashi.live

import android.content.SharedPreferences
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import java.util.Locale

/** Persist a height only. Track groups and their indices expire when the source changes. */
internal data class VideoLimit(val height:Int) {
    val label get() = when (this) {
        AUTO -> liveText("خودکار","Automatic")
        SAVE -> liveText("کم‌مصرف","Data saver")
        else -> height.toString().faDigits()+"p"
    }
    val token get() = when (this) { AUTO -> "AUTO"; SAVE -> "SAVE"; else -> height.toString() }

    companion object {
        val AUTO=VideoLimit(Int.MAX_VALUE)
        val SAVE=VideoLimit(0)
        val SD=VideoLimit(480)
        val HD=VideoLimit(720)
        val FULL=VideoLimit(1080)
        fun read(value:String?) = when(value) {
            "SAVE" -> SAVE
            "SD" -> SD
            "HD" -> HD
            "FULL" -> FULL
            else -> value?.toIntOrNull()?.takeIf { it in 1..16384 }?.let { VideoLimit(it) } ?: AUTO
        }
    }
}

internal class QualityChoices(private val prefs:SharedPreferences) {
    fun custom(id:String) = prefs.contains("channel:$id")
    fun current(id:String) = VideoLimit.read(prefs.getString("channel:$id",null) ?: prefs.getString("limit",null))

    fun save(id:String,value:VideoLimit?,local:Boolean) {
        val key="channel:$id"
        val edit=prefs.edit()
        if (local && value!=null) {
            if (!custom(id)) {
                val history=prefs.getString("order","").orEmpty().split('\n').filter { it.isNotEmpty() }
                if (history.size>=256) edit.remove("channel:"+history.first())
                edit.putString("order",(history.takeLast(255)+id).joinToString("\n"))
            }
            edit.putString(key,value.token)
        } else {
            if (custom(id)) {
                edit.remove(key)
                edit.putString("order",prefs.getString("order","").orEmpty().split('\n')
                    .filter { it!=id && it.isNotEmpty() }.joinToString("\n"))
            }
            if (value!=null) edit.putString("limit",value.token)
        }
        edit.apply()
    }
}

/** A decoder can keep its old output size after a successful track switch. */
internal class PictureSwitch {
    private var target=0
    private var mismatchSince=-1L

    fun request(height:Int=0) {
        target=height
        mismatchSince=-1L
    }

    fun needsRestart(now:Long,input:Int,output:Int):Boolean {
        if (target==0) return false
        if (output==target) request()
        else if (input!=target || output<=0) mismatchSince=-1L
        else if (mismatchSince<0) mismatchSince=now
        else if (now-mismatchSince>=4000L) {
            request()
            return true
        }
        return false
    }
}

internal fun qualityBadge(height:Int) = when {
    height>=2160 -> "4K"
    height>=1080 -> "FHD"
    height>=720 -> "HD"
    else -> ""
}

/** Media time, never transfer time. Ignore partials, init data and invalid clocks. */
internal fun segmentRate(bytes:Long,startMs:Long,endMs:Long):Int {
    if (bytes !in 16_384L..64_000_000L || startMs<0 || endMs<=startMs) return 0
    val length=endMs-startMs
    if (length !in 1_000L..30_000L) return 0
    return (bytes*8000L/length).takeIf { it in 32_000L..150_000_000L }?.toInt() ?: 0
}

internal fun videoDetails(format:Format?,sampleBps:Int=0):String {
    format ?: return ""
    val parts=ArrayList<String>(4)
    val fps=format.frameRate
    if (fps.isFinite() && fps>0) parts.add(String.format(Locale.ROOT,"%.2f",fps).trimEnd('0').trimEnd('.')+" fps")
    when (format.sampleMimeType) {
        "video/avc" -> "H.264"
        "video/hevc" -> "H.265"
        "video/av01" -> "AV1"
        "video/x-vnd.on2.vp9" -> "VP9"
        else -> null
    }?.let { parts.add(it) }
    // Avoid using instantaneous network transfer speed or an advertised peak as average usage.
    val bps=if (format.averageBitrate>0) format.averageBitrate else sampleBps
    if (bps>0) {
        val prefix=if (format.averageBitrate>0) "" else "≈ "
        parts.add(prefix+String.format(Locale.ROOT,"%.2f Mbps",bps/1e6))
        parts.add(String.format(Locale.ROOT,"≈ %.2f GB/h",bps*0.00000045))
    }
    return parts.joinToString("  ·  ")
}

/** Preserve adaptive selection for Auto. Manual choices affect the video renderer only. */
internal fun videoTracks(tracks:Tracks):Map<Int,TrackSelectionOverride> {
    val choices=sortedMapOf<Int,TrackSelectionOverride>()
    for (group in tracks.groups) {
        if (group.type!=C.TRACK_TYPE_VIDEO) continue
        for (index in 0 until group.length) {
            val fmt=group.getTrackFormat(index)
            if (!group.isTrackSupported(index) || fmt.height !in 1..16384 ||
                fmt.roleFlags and C.ROLE_FLAG_TRICK_PLAY!=0) continue
            if (fmt.height !in choices || group.isTrackSelected(index))
                choices[fmt.height]=TrackSelectionOverride(group.mediaTrackGroup,index)
        }
    }
    return choices
}
