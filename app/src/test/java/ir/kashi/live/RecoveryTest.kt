package ir.kashi.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecoveryTest {
    @Test fun transferSampleUsesElapsedTimeAndIgnoresTinyLoads() {
        org.junit.Assert.assertEquals("4.0 Mbps",measuredRate(500000,1000))
        org.junit.Assert.assertEquals("",measuredRate(20,1000))
        org.junit.Assert.assertEquals("",measuredRate(500000,0))
    }

    private val a = Source("https://a.example/live.m3u8", "primary", "fas", "720p")
    private val b = a.copy(url = "https://b.example/live.mpd", quality = "480p")
    private val c = a.copy(url = "https://c.example/live.m3u8")
    private val hour = 3_600_000L

    @Test fun aChannelThatPlayedIsTriedAgainForAboutAQuarterOfAnHour() {
        val comeback=Comeback()
        comeback.played()
        val waits=generateSequence { comeback.next(false) }.toList()
        assertEquals(listOf(5_000L,10_000L,20_000L,30_000L,30_000L),waits.take(5))
        assertEquals(30,waits.size)
        assertTrue(waits.sum() in 800_000L..900_000L)
        assertNull(comeback.next(true))
        comeback.played()
        assertEquals(5_000L,comeback.next(false))
    }

    @Test fun aChannelThatNeverPlayedIsTriedAgainOnlyWhenTheConnectionMayBeAtFault() {
        val comeback=Comeback()
        assertNull(comeback.next(false))
        assertEquals(4,generateSequence { comeback.next(true) }.count())
        comeback.renew()
        assertEquals(5_000L,comeback.next(true))
    }

    @Test fun theViewersRetryKeepsWhatIsKnownAndAnotherChannelDoesNot() {
        val comeback=Comeback()
        comeback.played()
        repeat(30) { comeback.next(false) }
        comeback.renew()
        assertEquals(5_000L,comeback.next(false))
        comeback.newChannel()
        assertNull(comeback.next(false))
    }

    @Test fun autoQualityWaitsForStabilityAfterRepeatedStalls() {
        assertEquals(30000L,qualityHoldMs(1,true))
        assertEquals(45000L,qualityHoldMs(2,true))
        assertEquals(75000L,qualityHoldMs(10,true))
        assertEquals(30000L,qualityHoldMs(10,false))
    }

    @Test fun preferKnownWorkingBackupOverRetryWithoutChangingEdition() {
        val recovery=Recovery(listOf(a,b.copy(lang="eng"),c))
        assertTrue(recovery.advance(100,true) { it==c })
        assertEquals(c,recovery.current)
        val unknown=Recovery(listOf(a,c))
        assertTrue(unknown.advance(100,true) { false })
        assertEquals(a,unknown.current)
    }

    @Test fun classicAndAnamorphicBroadcastsKeepTheirDisplayRatio() {
        assertEquals(1440 to 1080, fitVideo(1920, 1080, 4.0 / 3))
        assertEquals(1920 to 1080, fitVideo(1920, 1080, 720.0 * (64.0 / 45) / 576))
        assertEquals(1280 to 540, fitVideo(1280, 720, 64.0 / 27))
    }

    @Test fun waitForLayoutAndValidVideoDimensionsBeforeResizing() {
        assertNull(fitVideo(0, 0, 1.0))
        assertNull(fitVideo(1920, 1080, Double.NaN))
        assertNull(fitVideo(1920, 1080, 0.0))
    }

    @Test fun rendererWatchRequiresContinuousEligibleStall() {
        val watch = FrameWatch()
        assertFalse(watch.frozen(0, 400))
        assertFalse(watch.frozen(7_900, 401))
        assertTrue(watch.progressing(8_000))
        assertFalse(watch.frozen(14_000, 401))
        assertFalse(watch.progressing(14_000))
        assertTrue(watch.frozen(15_900, 401))
        assertFalse(watch.frozen(16_000, null))
        assertFalse(watch.frozen(60_000, null))
        assertFalse(watch.frozen(66_000, 401))
        watch.reset()
        assertFalse(watch.frozen(80_000, 401))
        assertFalse(watch.frozen(83_000, 0))
    }

    @Test fun fallbackNeverRaisesTheChosenLimit() {
        assertEquals(VideoLimit.HD, lowerLimit(VideoLimit.AUTO,1080))
        assertEquals(VideoLimit.SD, lowerLimit(VideoLimit.HD,1080))
        assertEquals(VideoLimit.SAVE, lowerLimit(VideoLimit.FULL,480))
        assertEquals(VideoLimit.SAVE, lowerLimit(VideoLimit.SAVE,0))
    }

    @Test fun interlacedTrialRejectsBothFrozenAndVerySlowPictures() {
        val frames=FrameWatch()
        assertFalse(frames.frozen(100,10,true))
        assertTrue(frames.frozen(4100,10,true))
        assertFalse(frames.tooSlow(100,10))
        assertTrue(frames.tooSlow(6100,39))
        assertFalse(frames.tooSlow(12100,111))
        frames.reset()
        assertFalse(frames.tooSlow(20000,111))
        assertFalse(frames.tooSlow(27000,null))
        assertFalse(frames.tooSlow(34000,112))
        assertFalse(frames.tooSlow(41000,5))
    }

    @Test fun frozenVideoRequiresAStableReplacement() {
        val plan=Recovery(listOf(a,b.copy(lang="eng"),c))
        plan.frozenVideo()
        assertTrue(plan.advance(100,false))
        assertEquals(c,plan.current)
        assertEquals(a,plan.stable())
        assertNull(plan.stable())
        val single=Recovery(listOf(a))
        single.frozenVideo()
        assertNull(single.stable())
    }

    @Test fun noFeedDoesNotRetry() {
        val plan = Recovery(emptyList())
        assertNull(plan.current)
        assertFalse(plan.advance(0, true))
    }

    @Test fun onlySameLanguageAndEditionCanReplaceChosenSource() {
        val plan = Recovery(listOf(a, a.copy(quality = "auto"), b.copy(lang = "eng"),
            c.copy(feed = "delayed"), b))
        assertEquals(a, plan.current)
        assertTrue(plan.advance(500, false))
        assertEquals(b, plan.current)
        assertFalse(plan.advance(1_000, false))
    }

    @Test fun onlyOneQuickRetryAndAtMostFourAlternatives() {
        val d = a.copy(url = "https://d.example/live.m3u8")
        val e = a.copy(url = "https://e.example/live.m3u8")
        val plan = Recovery(listOf(a,b,c,d,e,a.copy(url="https://f.example/live.m3u8")))
        plan.timeout(0)
        for ((index, expected) in listOf(a,b,c,d,e).withIndex()) {
            assertTrue(plan.advance(300L * (index + 1), true))
            assertEquals(expected, plan.current)
        }
        assertFalse(plan.advance(1_500, true))
    }

    @Test fun slowOriginsShareOneBudgetIncludingBackoff() {
        val plan = Recovery(listOf(a, b, c))
        var now = 0L
        for (expected in listOf(a, b, c)) {
            assertEquals(expected, plan.current)
            now += plan.timeout(now)
            if (expected != c) {
                assertTrue(plan.advance(now, true))
                now += 250
            }
        }
        assertEquals(12_000L, now)
        assertFalse(plan.advance(now, true))
    }

    @Test fun oneSourceCannotRetryForever() {
        val plan = Recovery(listOf(a))
        assertEquals(7_000L, plan.timeout(0))
        assertTrue(plan.advance(7_000, true))
        assertEquals(4_750L, plan.timeout(7_250))
        assertFalse(plan.advance(12_000, true))
    }

    @Test fun uninterruptedPlaybackDoesNotExpireAfterFourHours() {
        val plan = Recovery(listOf(a, b))
        plan.timeout(0)
        assertTrue(plan.advance(1_000, false))
        plan.ready()
        plan.stable()
        val now = 4 * hour
        assertEquals(b, plan.current)
        assertEquals(6_000L, plan.timeout(now))
        assertTrue(plan.advance(now + 50, true))
        assertEquals(b, plan.current)
        assertTrue(plan.advance(now + 600, true))
        assertEquals(a, plan.current)
    }

    @Test fun aSingleFrameDoesNotReplenishTheRetryCounter() {
        val plan = Recovery(listOf(a))
        assertTrue(plan.advance(100, true))
        plan.ready()
        assertFalse(plan.advance(200, true))
    }

    @Test fun briefStallsUseARollingWindowAndSkipTheSameUrlRetry() {
        val plan = Recovery(listOf(a,b,c))
        assertFalse(plan.rebuffer(0))
        assertFalse(plan.rebuffer(20_000))
        assertNull(plan.stable())
        assertFalse(plan.rebuffer(31_000))
        assertTrue(plan.rebuffer(50_000))
        assertTrue(plan.advance(50_000, transient = false))
        assertEquals(b, plan.current)
        assertFalse(plan.rebuffer(51_000))
        plan.ready()
        assertEquals(a, plan.stable())
        assertNull(plan.stable())
    }

    @Test fun pauseAndClockRollbackDiscardPriorInterruptions() {
        val plan = Recovery(listOf(a,b))
        assertFalse(plan.rebuffer(500))
        assertFalse(plan.rebuffer(1_000))
        plan.resetStalls()
        assertFalse(plan.rebuffer(2_000))
        assertFalse(plan.rebuffer(3_000))
        assertFalse(plan.rebuffer(2_500))
        assertFalse(plan.rebuffer(3_500))
        assertTrue(plan.rebuffer(4_000))
    }

    @Test fun shortStallsNeverAbandonTheLastPlayableSourceOrCrossEditions() {
        val plan = Recovery(listOf(a,b,c.copy(lang="eng"),c.copy(feed="delayed")))
        assertTrue(plan.advance(0, transient = false))
        assertFalse(plan.hasNext)
        repeat(6) { assertFalse(plan.rebuffer(500L * it)) }
        assertEquals(b, plan.current)
        assertNull(plan.stable())
        assertTrue(plan.hasNext)
        val single = Recovery(listOf(a, a.copy(quality="auto")))
        repeat(6) { assertFalse(single.rebuffer(500L * it)) }
    }

    @Test fun rtaWaitsForSeparateTracksWithoutRestartingHalfway() {
        run {
            val n=2
            val source=a.copy(url="https://rta-tv.akamaized.net/live/SD/RTA-$n/RTA/RTA-$n.m3u8")
            val plan=Recovery(listOf(source))
            assertEquals(12_000L,plan.timeout(0))
            assertEquals(5_000L,plan.timeout(7_000))
            assertFalse(plan.finishStartup(0))
        }
    }

    @Test fun slowGemPrimariesOnlyExtendForBufferedDataAndLeaveTimeForTheBackup() {
        for (slug in listOf("gemf2","gemkids")) {
            val item=a.copy(url="https://ib.abntv.live/hls/$slug.m3u8")
            val single=Recovery(listOf(item))
            assertEquals(12_000L,single.timeout(0))
            assertFalse(single.finishStartup(0))
            assertTrue(single.finishStartup(1000))
            assertFalse(single.finishStartup(1000))
            assertFalse(single.advance(18_000,true))
            val plan=Recovery(listOf(item,b))
            assertEquals(9_000L,plan.timeout(0))
            assertTrue(plan.finishStartup(500))
            assertTrue(plan.advance(15_000,false))
            assertEquals(b,plan.current)
            assertFalse(plan.finishStartup(2000))
            assertEquals(7_000L,plan.timeout(15_250))
        }
        val normal=Recovery(listOf(a))
        assertEquals(7_000L,normal.timeout(0))
        assertFalse(normal.finishStartup(1000))
    }

    @Test fun longGemStartupCannotConsumeTheReconnectBudgetAfterStablePlayback() {
        val item=a.copy(url="https://ib.abntv.live/hls/gemf2.m3u8")
        val plan=Recovery(listOf(item))
        plan.stable()
        assertEquals(7_000L,plan.timeout(0))
        assertTrue(plan.advance(7_000,true))
        assertEquals(11_750L,plan.timeout(7_250))
        assertFalse(plan.advance(19_000,true))
    }

    @Test fun expiryOfAnAttemptSliceGivesTheNextUrlTimeEvenWithFiveChoices() {
        val plan = Recovery(listOf(a,b,c,a.copy(url="d"),a.copy(url="e")))
        val expires = plan.timeout(0)
        assertEquals(2_400L, expires)
        assertTrue(plan.advance(expires, transient = !plan.hasNext))
        assertEquals(b, plan.current)
        assertTrue(plan.timeout(expires + 250) > 0)
    }
}
