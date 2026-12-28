package ir.kashi.live

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.TrackGroup
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class TrackMenuTest {
    private val app get()=RuntimeEnvironment.getApplication()
    private fun group(id:String,lang:String,sub:Boolean=false):Tracks.Group {
        val format=Format.Builder().setLanguage(lang).setId(id)
            .setSampleMimeType(if(sub) "text/vtt" else "audio/mp4a-latm").build()
        return Tracks.Group(TrackGroup(id,format),false,intArrayOf(C.FORMAT_HANDLED),booleanArrayOf(false))
    }

    @Test fun rememberByStationAndRestoreAcrossDifferentManifests() {
        val player=ExoPlayer.Builder(app).build()
        try {
            val menu=TrackMenu(app,player)
            menu.reset("News")
            menu.changed(Tracks(listOf(group("1","tr"),group("2","en"),group("3","fa",true))))
            val english=menu.options(false){}.last()
            english.select()
            menu.options(true){}.last().select()
            assertEquals(2,player.trackSelectionParameters.overrides.size)
            menu.reset("Other")
            english.select()
            assertTrue(player.trackSelectionParameters.overrides.isEmpty())
            assertTrue(C.TRACK_TYPE_TEXT in player.trackSelectionParameters.disabledTrackTypes)
            menu.reset("News")
            val newAudio=group("5","en-GB")
            menu.changed(Tracks(listOf(newAudio,group("6","de",true))))
            assertTrue(newAudio.mediaTrackGroup in player.trackSelectionParameters.overrides)
            assertTrue(C.TRACK_TYPE_TEXT in player.trackSelectionParameters.disabledTrackTypes)
            menu.changed(Tracks(listOf(newAudio,group("7","fa",true))))
            assertEquals(2,player.trackSelectionParameters.overrides.size)
            assertFalse(C.TRACK_TYPE_TEXT in player.trackSelectionParameters.disabledTrackTypes)
            assertEquals(listOf("News"),TrackQuery.parse("با زیرنویس فارسی")!!.ids(app,null))
            menu.options(true){}.first().select()
            menu.reset("News")
            assertTrue(C.TRACK_TYPE_TEXT in player.trackSelectionParameters.disabledTrackTypes)
        } finally { player.release() }
    }

    @Test fun distinguishSpokenAndTextLanguage() {
        val filter=TrackQuery.parse("شبکه ترکی با زیرنویس فارسی")!!
        assertEquals("ترکی",filter.rest)
        assertFalse(filter.matches("afa,ttr"))
        assertTrue(filter.matches("atr,tfa"))
        assertEquals("فیلم",TrackQuery.parse("فیلم دوبله فارسی")!!.rest)
        assertTrue(TrackQuery.parse("فیلم دوبله فارسی")!!.matches("afa,ten"))
        assertNull(TrackQuery.parse("جم فود"))
        assertEquals("fa",trackCode("fas"))
        assertEquals("tr",trackCode("tr-TR"))
        assertEquals("",trackCode("und"))
    }
}
