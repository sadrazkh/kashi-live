package ir.kashi.live

import android.content.Context
import androidx.media3.common.PlaybackException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SourceHealthTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val data get() = app.getSharedPreferences("source_health", Context.MODE_PRIVATE)
    private val first = Source("https://a.example/live.m3u8", "main", "fas", "720p")
    private val second = first.copy(url = "https://b.example/live.mpd")
    private val base = listOf(first, second)
    private var time = 1_800_000_000_000L
    private val health by lazy { SourceHealth(app) { time } }

    @Test fun interlacedRoutesRequireProofOnlyForAutomaticUse() {
        for (slug in listOf("gmfood2","gmkid")) {
            val route=first.copy(url="https://cp12.adabmedia.com/hls/$slug/stream.m3u8")
            val paths=listOf(first,route)
            health.togglePin("channel",route)
            assertEquals(paths,health.order(paths,"channel"))
            assertEquals(listOf(first),health.retrySources(paths))
            assertEquals(paths.reversed(),health.retrySources(paths.reversed()))
            health.stable(route)
            assertEquals(paths,health.retrySources(paths))
            health.frozen(route)
            assertTrue(health.manualOnly(route))
            health.stable(route)
            time+=24*HOUR_MS
            assertTrue(health.manualOnly(route))
        }
        assertEquals(base,health.retrySources(base))
    }

    @Test fun failedTrialRevokesProofAfterASuccess() {
        val route=first.copy(url="https://cp12.adabmedia.com/hls/gmfood2/stream.m3u8")
        health.stable(route)
        assertTrue(health.recentSuccess(listOf(route)))
        health.rejectTrial(route)
        assertTrue(health.manualOnly(route))
        assertFalse(health.recentSuccess(listOf(route)))
        time+=HOUR_MS
        assertFalse(health.label(first)==health.label(route))
        assertEquals(listOf(first),health.retrySources(listOf(first,route)))
    }

    @Test fun hardwareTrialsAreBoundedAndFailureSurvivesRoutineCleanup() {
        assertFalse(health.trialBlocked(0,true))
        assertTrue(health.trialBlocked(0,false))
        val route=first.copy(url="https://cp13.adabmedia.com/hls/gmkid/stream.m3u8")
        health.rejectTrial(route)
        val rejected=data.all.values.single() as Long
        time+=HOUR_MS
        health.stable(first)
        assertTrue(data.all.containsValue(rejected))
        assertTrue(health.trialBlocked(rejected,true))
        time+=23*HOUR_MS
        assertFalse(health.trialBlocked(rejected,true))
        assertTrue(health.trialBlocked(rejected,false))
        health.stable(route)
        assertFalse(health.manualOnly(route))
    }

    @Before fun reset() {
        health.clear()
        app.getSharedPreferences("library", Context.MODE_PRIVATE).edit().putBoolean("remember", true).apply()
    }

    @Test fun pictureBreaksTiesButStabilityWins() {
        val paths = listOf(first,second)
        health.stable(first,900,videoHeight=480)
        health.stable(second,900,videoHeight=1080)
        assertEquals(second,health.order(paths).first())
        health.stable(second,900,stalls=1,videoHeight=1080)
        assertEquals(first,health.order(paths).first())
    }

    @Test fun channelReportCountsDistinctSourcesWithoutDisplayingAddresses() {
        health.stable(first)
        val live = Programme("Current show",time-1,time+60000)
        val detail = channelStatus(app,"demo",listOf(first,first,second),listOf(live),time)
        assertTrue(detail.contains("Current show"))
        assertTrue(detail.contains("تعداد نشانی‌های پخش   ۲"))
        assertTrue(detail.contains("نشانی‌های موفق در ۲۴ ساعت گذشته   ۱"))
        assertFalse(detail.contains("https"))
        assertFalse(channelStatus(app,"demo",base,listOf(live),time+60000).contains("Current show"))
    }

    @Test fun sourceLabelsExpireAndRespectPrivacy() {
        assertEquals("بدون سابقه",health.evidence(first))
        health.stable(first)
        assertEquals("پخش موفق",health.evidence(first))
        health.report("abc",first)
        assertEquals("خطای اخیر",health.evidence(first))
        time+=6*60000
        assertEquals("بدون سابقه",health.evidence(first))
        app.getSharedPreferences("library",0).edit().putBoolean("remember",false).apply()
        assertEquals("",health.evidence(first))
    }

    @Test fun directAndRemoteRoutesLearnSeparately() {
        val previous = Names.elsewhere
        try {
            Names.elsewhere = { true }
            health.stable(second)
            assertEquals(second,health.order(base).first())
            Names.elsewhere = { false }
            assertEquals(first,health.order(base).first())
            health.clear()
            Names.elsewhere = { true }
            assertFalse(health.recentSuccess(base))
        } finally { Names.elsewhere = previous }
    }

    @Test fun stableStartSurvivesReopeningAndRespectsLanguageEditionAndManualOverride() {
        val english = second.copy(lang = "eng")
        val local = second.copy(feed = "local")
        val mixed = listOf(first, english, local, second)
        health.stable(second)
        time++
        health.stable(english)
        health.stable(local)
        val reopened = SourceHealth(app) { time }
        val ranked = reopened.order(mixed)
        assertEquals(listOf(second, english, local, first), ranked)
        assertEquals(second, Recovery(ranked).current)
        val explicit = Recovery(listOf(first) + (ranked - first))
        assertEquals(first, explicit.current)
        assertTrue(explicit.advance(1, false))
        assertEquals(second, explicit.current)
        assertFalse(explicit.advance(2, false))
        time += 86_400_000L
        assertEquals(mixed, reopened.order(mixed))
    }

    @Test fun endpointFailureCoolsDownAndExpiresWithoutRemovingSources() {
        health.failed(first, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS)
        assertEquals(base.reversed(), health.order(base))
        time += 300_000
        assertEquals(base, health.order(base))
        health.failed(first, PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED)
        assertEquals(base.reversed(), health.order(base))
        health.stable(first)
        assertEquals(base, health.order(base))
        val single = listOf(first)
        assertSame(single, health.order(single))
    }

    @Test fun networkClockAndDecoderEventsDoNotDemoteSources() {
        for (code in listOf(PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW, PlaybackException.ERROR_CODE_DECODING_FAILED)) {
            health.failed(first, code)
        }
        assertTrue(data.all.isEmpty())
        health.stable(second)
        time -= 1_000
        assertEquals(base, health.order(base))
        assertFalse(Recovery(listOf(first, first, second.copy(lang = "ara"))).hasAlternatives)
    }

    @Test fun onlyAStableEquivalentCanCoolAPinnedStutteringSource() {
        health.stable(first)
        assertTrue(health.togglePin("one",first))
        health.stable(second.copy(lang="eng"), replacedAfterStalls = first)
        health.stable(second.copy(feed="delay"), replacedAfterStalls = first)
        assertTrue(health.recentSuccess(listOf(first)))
        health.stable(second, replacedAfterStalls = first)
        assertFalse(health.recentSuccess(listOf(first)))
        assertEquals(second, health.order(base, "one").first())
        assertTrue(health.preferred("one",first))
        time += 300_000L
        assertEquals(first, health.order(base, "one").first())
        Library(app).remember = false
        health.stable(second, replacedAfterStalls = first)
        assertTrue(data.all.isEmpty())
    }

    @Test fun stableNetworkWithFewerStallsCanBeatFasterButUnreliableStart() {
        assertFalse(health.recentSuccess(base))
        health.stable(second,1800)
        time += 5_000
        health.stable(first,800,1,1500)
        assertEquals(base.reversed(),health.order(base))
        assertTrue(health.recentSuccess(listOf(first)))
        health.stable(first,600)
        assertEquals(base,health.order(base))
        time += 86_400_000
        assertFalse(health.recentSuccess(base))
    }

    @Test fun recentSuccessHandlesOldTimestampsAndDisablingHistory() {
        health.stable(first,400)
        data.edit().putLong(data.all.keys.single(),time).apply()
        assertTrue(health.recentSuccess(base))
        health.failed(first,PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS)
        assertFalse(health.recentSuccess(base))
        health.stable(second)
        Library(app).remember = false
        assertFalse(health.recentSuccess(base))
    }

    @Test fun pinReportAndPrivacyAreLocalAndEditionBound() {
        health.stable(first)
        assertTrue(health.togglePin("one",second))
        assertEquals(second,health.order(base,"one").first())
        assertEquals(first,health.order(base,"two").first())
        assertEquals(first,health.order(listOf(first,second.copy(feed="delay")),"one").first())
        assertEquals(time,health.lastSuccess(base))
        health.report("one",second)
        assertFalse(health.preferred("one",second))
        assertEquals(first,health.order(base.reversed(),"one").first())
        health.togglePin("one",second)
        time += 301_000
        assertEquals(second,health.order(base,"one").first())
        Library(app).remember = false
        assertFalse(health.togglePin("one",second))
        Library(app).remember = true
        assertFalse(health.preferred("one",second))
        assertEquals(0L,health.lastSuccess(base))
    }

    @Test fun storageIsBoundedAndContainsNoUrls() {
        repeat(103) {
            time++
            health.stable(first.copy(url = first.url + "?secret=" + it))
        }
        assertEquals(96, data.all.size)
        assertTrue(data.all.keys.all { it.length == 22 && !it.contains("secret") && !it.contains("https:") })
        assertTrue(data.all.values.all { it is Long })
    }

    @Test fun disablingOrClearingHistoryDiscardsLearning() {
        val library = Library(app)
        health.stable(second)
        library.clearRecent()
        assertTrue(data.all.isEmpty())
        health.stable(second)
        library.remember = false
        health.stable(second)
        health.failed(first, PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS)
        assertTrue(data.all.isEmpty())
        assertEquals(base, health.order(base))
        library.remember = true
        assertEquals(base, health.order(base))
    }
}
