package ir.kashi.live

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class VideoQualityTest {
    private val app get()=RuntimeEnvironment.getApplication()
    private fun video(height:Int,role:Int=0)=Format.Builder().setSampleMimeType("video/avc")
        .setHeight(height).setRoleFlags(role).build()

    @Test fun onlyRestartsOnceForSustainedDecoderMismatch() {
        val pending=PictureSwitch()
        assertFalse(pending.needsRestart(0,240,480))
        pending.request(240)
        assertFalse(pending.needsRestart(1,480,480))
        assertFalse(pending.needsRestart(8000,240,480))
        assertFalse(pending.needsRestart(11999,240,480))
        assertTrue(pending.needsRestart(12000,240,480))
        assertFalse(pending.needsRestart(18000,240,480))
        assertFalse(pending.needsRestart(24000,240,480))
        pending.request(480)
        assertFalse(pending.needsRestart(25000,480,240))
        assertFalse(pending.needsRestart(27000,480,480))
        assertFalse(pending.needsRestart(31000,480,240))
        assertFalse(pending.needsRestart(37000,480,240))
        pending.request(240)
        assertFalse(pending.needsRestart(40000,240,480))
        pending.request()
        assertFalse(pending.needsRestart(46000,240,480))
    }

    @Test fun supportsOnlyPlayableVideoAndDeduplicatesHeights() {
        val group=TrackGroup("main",video(720),video(240),video(720),video(2160),
            video(360,C.ROLE_FLAG_TRICK_PLAY),video(-1))
        val support=IntArray(6) { C.FORMAT_HANDLED }.apply { this[3]=C.FORMAT_EXCEEDS_CAPABILITIES }
        val tracks=Tracks(listOf(Tracks.Group(group,true,support,BooleanArray(6){it==2})))
        val found=videoTracks(tracks)
        assertEquals(listOf(240,720),found.keys.toList())
        assertEquals(listOf(2),found[720]?.trackIndices)
        assertEquals(listOf(1),found[240]?.trackIndices)
        assertTrue(videoTracks(Tracks.EMPTY).isEmpty())
    }

    @Test fun factsUseAverageVideoRateAndIgnorePeakAndUnknownFields() {
        val format=video(1080).buildUpon().setFrameRate(29.97f).setAverageBitrate(2_000_000)
            .setPeakBitrate(4_000_000).build()
        assertEquals("29.97 fps  ·  H.264  ·  2.00 Mbps  ·  ≈ 0.90 GB/h",videoDetails(format))
        assertEquals("H.264",videoDetails(video(360).buildUpon().setPeakBitrate(500_000).build()))
        assertEquals("",videoDetails(null))
    }

    @Test fun singleRateStreamsUseMediaTimeAndIgnoreInvalidSamples() {
        val bps=segmentRate(1_250_000,1000,6000)
        assertEquals(2_000_000,bps)
        assertEquals("H.264  ·  ≈ 2.00 Mbps  ·  ≈ 0.90 GB/h",videoDetails(video(720),bps))
        assertEquals(0,segmentRate(1_250_000,C.TIME_UNSET,6000))
        assertEquals(0,segmentRate(1_250_000,5000,5000))
        assertEquals(0,segmentRate(Long.MAX_VALUE,100,5000))
        assertEquals(0,segmentRate(1,0,5000))
    }

    @Test fun savedPreferencesMigrateAndRemainIndependentAndBounded() {
        val prefs=app.getSharedPreferences("testQuality",0)
        prefs.edit().clear().putString("limit","FULL").apply()
        val store=QualityChoices(prefs)
        assertEquals(VideoLimit.FULL,store.current("a"))
        store.save("a",VideoLimit(576),true)
        store.save("b",VideoLimit.SAVE,false)
        assertEquals(VideoLimit(576),QualityChoices(prefs).current("a"))
        assertEquals(VideoLimit.SAVE,store.current("b"))
        store.save("a",null,true)
        assertFalse(store.custom("a"))
        assertEquals(VideoLimit.SAVE,store.current("a"))
        repeat(258){ store.save("ch$it",VideoLimit(240),true) }
        assertEquals(256,prefs.all.keys.count { it.startsWith("channel:") })
        assertFalse(store.custom("ch1"))
        assertEquals(VideoLimit(240),store.current("ch257"))
    }

    @Test fun badgesExpireAndHonorPrivacy() {
        var time=1_800_000_000_000L
        val health=SourceHealth(app){time}
        val library=app.getSharedPreferences("library",0)
        library.edit().putBoolean("remember",true).apply()
        for ((height,label) in listOf(720 to "HD",1080 to "FHD",2160 to "4K")) {
            health.rememberPicture("sample",height)
            assertEquals(label,health.pictureLabel("sample"))
        }
        library.edit().putBoolean("remember",false).apply()
        assertEquals("",health.pictureLabel("sample"))
        library.edit().putBoolean("remember",true).apply()
        time+=24*HOUR_MS
        assertEquals("",health.pictureLabel("sample"))
    }
}
