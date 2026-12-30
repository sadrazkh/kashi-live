package ir.kashi.live

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReviewedLinksTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val sample = """[{"id":"Sample.tr","url":"https://ib.abntv.live/hls/sample.m3u8"}]"""
    private val source = Source("https://tv.example/master.m3u8","HD","fas","720p")

    @Test fun damagedFileFallsBackToLastEditionAndResetClearsBoth() {
        ReviewedLinks(app).reset()
        val first=sample.replace("ib.abntv.live/hls/sample","cp13.adabmedia.com/hls/gmfit/stream")
        val second=sample.replace("sample.m3u8","new.m3u8")
        for (text in listOf(first,second)) {
            assertTrue(ReviewedLinks(app).install(text.byteInputStream()){false})
        }
        java.io.File(app.noBackupFilesDir,"reviewed-links-v1.json").writeText("broken")
        val links=ReviewedLinks(app)
        assertTrue(links.append("Sample.tr",listOf(source)).last().url.contains("cp13."))
        assertTrue(runCatching { links.install(first.replace("cp13.","cp15.").byteInputStream()){false} }.isFailure)
        links.reset()
        assertTrue(ReviewedLinks(app).keys().isEmpty())
    }

    @Test fun additiveOnlyAndResettable() {
        val primary = listOf(source)
        assertTrue(ReviewedLinks(app).install(sample.byteInputStream()){false})
        assertFalse(ReviewedLinks(app).install(sample.byteInputStream()){false})
        val refresh = Refresh(app)
        val merged = refresh.sources("Sample.tr",primary)
        assertEquals(2,merged.size)
        assertEquals(source,merged.first())
        assertEquals(source.copy(url="https://ib.abntv.live/hls/sample.m3u8",quality=""),merged.last())
        assertEquals(merged,refresh.sources("Sample.tr",merged))
        assertEquals(primary,refresh.sources("Other.tr",primary))
        assertEquals(1,refresh.sources("Sample.tr",listOf(source.copy(lang="eng"))).size)
        val ambiguous = listOf(source,source.copy(feed="UK"))
        assertEquals(ambiguous,refresh.sources("Sample.tr",ambiguous))
        assertTrue(refresh.sources("Sample.tr",emptyList()).isEmpty())
        refresh.reset()
        assertEquals(primary,refresh.sources("Sample.tr",primary))
        assertEquals(primary,Refresh(app).sources("Sample.tr",primary))
    }

    @Test fun unsafeInterruptedOrOversizedSnapshotsNeverReplaceGoodData() {
        assertTrue(ReviewedLinks(app).install(sample.byteInputStream()){false})
        for (bad in listOf("[]",sample.take(32)," ".repeat(32769),
                sample.replace("ib.abntv.live","localhost"),
                sample.replace("ib.abntv.live","ib.abntv.live.example.org"),
                sample.replace("https:","http:"),sample.replace(".m3u8",".m3u8?x=1"),
                sample.replace("/hls/","/hls/../"),sample.replace("Sample.tr","../test"))) {
            assertTrue(runCatching { ReviewedLinks(app).install(bad.byteInputStream()){false} }.isFailure)
        }
        assertTrue(runCatching { ReviewedLinks(app).install(sample.byteInputStream()){true} }.isFailure)
        assertEquals(2,Refresh(app).sources("Sample.tr",listOf(source)).size)
    }
}
