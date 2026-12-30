package ir.kashi.live

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink

/** Offset the video reference clock without buffering or rewriting audio samples. */
@androidx.annotation.OptIn(UnstableApi::class)
internal class SyncRenderers(context:Context):DefaultRenderersFactory(context) {
    // If codec initialization fails, let Media3 try the next installed decoder.
    init { setEnableDecoderFallback(true) }

    @Volatile var delayMs=context.getSharedPreferences("tracks-v1",0).getInt("offset",0)
    override fun buildAudioSink(context:Context,enableFloatOutput:Boolean,
                                enableAudioTrackPlaybackParams:Boolean):AudioSink? {
        val sink=super.buildAudioSink(context,enableFloatOutput,enableAudioTrackPlaybackParams) ?: return null
        return object:ForwardingAudioSink(sink) {
            override fun getCurrentPositionUs(sourceEnded:Boolean):Long =
                shiftedClock(super.getCurrentPositionUs(sourceEnded),delayMs)
        }
    }
}

internal fun shiftedClock(us:Long,delayMs:Int):Long =
    if(us==Long.MIN_VALUE || us==C.TIME_UNSET || delayMs==0) us
    else (us+delayMs.coerceIn(-250,250)*1000L).coerceAtLeast(0L)
