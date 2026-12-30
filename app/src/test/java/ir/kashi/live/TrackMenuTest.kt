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
    private fun group(id:String,lang:String,sub:Boolean=false,selected:Boolean=false,role:Int=0,label:String=""):Tracks.Group {
        val format=Format.Builder().setLanguage(lang).setId(id).setRoleFlags(role).setLabel(label)
            .setSampleMimeType(if(sub) "text/vtt" else "audio/mp4a-latm").build()
        return Tracks.Group(TrackGroup(id,format),false,intArrayOf(C.FORMAT_HANDLED),booleanArrayOf(selected))
    }

    @Test fun renamedBackupTracksKeepTheRoleAndPersianLanguage() {
        val player=ExoPlayer.Builder(app).build()
        try {
            val menu=TrackMenu(app,player)
            menu.reset("Film")
            menu.changed(Tracks(listOf(group("1","pes",role=C.ROLE_FLAG_MAIN,label="Original"))))
            menu.options(false){}.last().select()
            menu.reset("Film")
            val main=group("2","fa",role=C.ROLE_FLAG_MAIN,label="Dub")
            menu.changed(Tracks(listOf(group("3","fa",role=C.ROLE_FLAG_COMMENTARY),main)))
            assertTrue(main.mediaTrackGroup in player.trackSelectionParameters.overrides)
        } finally { player.release() }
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

    @Test fun applyPrioritiesAndFollowAudioUnlessSubtitlesWereDisabledForStation() {
        app.getSharedPreferences("tracks-v1",0).edit()
            .putString("priority","tr,en,fa,tr").putBoolean("autoFa",true).apply()
        val player=ExoPlayer.Builder(app,SyncRenderers(app)).build()
        try {
            val menu=TrackMenu(app,player)
            val caption=group("sub","fa",true)
            val foreign=Tracks(listOf(group("en","en",selected=true),caption))
            menu.reset("Film")
            assertEquals(listOf("tr","en","fa"),player.trackSelectionParameters.preferredAudioLanguages.toList())
            menu.changed(foreign)
            assertTrue(menu.description().contains("انگلیسی"))
            assertTrue(LanguageSettings.observed(app,"Film").contains("زیرنویس فارسی"))
            assertTrue(caption.mediaTrackGroup in player.trackSelectionParameters.overrides)
            menu.changed(Tracks(listOf(group("fa","fa",selected=true),caption)))
            assertTrue(C.TRACK_TYPE_TEXT in player.trackSelectionParameters.disabledTrackTypes)
            menu.changed(foreign)
            menu.options(true){}.first().select()
            menu.reset("Film")
            menu.changed(foreign)
            assertTrue(C.TRACK_TYPE_TEXT in player.trackSelectionParameters.disabledTrackTypes)
            menu.reset("Other")
            menu.changed(foreign)
            assertFalse(C.TRACK_TYPE_TEXT in player.trackSelectionParameters.disabledTrackTypes)
        } finally { player.release() }
    }

    @Test fun adjustClockWithinBoundsAndPreserveSentinels() {
        assertEquals(Long.MIN_VALUE,shiftedClock(Long.MIN_VALUE,50))
        assertEquals(C.TIME_UNSET,shiftedClock(C.TIME_UNSET,-50))
        assertEquals(0L,shiftedClock(5000,-25))
        assertEquals(750000L,shiftedClock(1000000,-999))
        assertEquals(1025000L,shiftedClock(1000000,25))
        assertEquals(1000000L,shiftedClock(1000000,0))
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
