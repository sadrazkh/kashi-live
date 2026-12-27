package ir.kashi.live

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.InterruptedIOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RefreshTest {
    private val host = "https://tv.example.org/"
    private val first = Source(host + "old.m3u8","HD","fas","720p")
    private val second = first.copy(url = host + "backup.m3u8")
    private val english = Source("https://other.example.org/en.mpd", "EN", "eng", "720p")
    private val original = listOf(first, second, english)
    private val refresh by lazy { Refresh(RuntimeEnvironment.getApplication()) }

    private fun row(url: String) = JSONObject().put("channel","Example").put("feed","HD").put("url",url)
    private fun lookup(id: String) = if (id == "Example") original else emptyList()
    private fun apply(rows: JSONArray) = refresh.applySnapshot(rows.toString().byteInputStream(), 1, ::lookup)
    @Before fun clear() = refresh.reset()

    /** Optional full-export pass. No network requests are made by the test runner. */
    @Test fun replayLocalExportWhenProvided() {
        val path = System.getenv("KASHI_STREAM_EXPORT")
        org.junit.Assume.assumeTrue("Provide KASHI_STREAM_EXPORT to run this test", !path.isNullOrEmpty())
        val input = java.io.File(requireNotNull(path))
        val app = RuntimeEnvironment.getApplication()
        Catalog(app).use { catalog ->
            val changed = input.inputStream().use {
                refresh.applySnapshot(it,catalog.count(),catalog::sources)
            }
            val reader = Refresh(app)
            assertTrue(reader.updatedAt() > 0)
            assertTrue(changed in 0..catalog.count())
            val id = "IranInternational.uk"
            val baseline = catalog.sources(id)
            assertTrue(reader.sources(id,baseline).containsAll(baseline))
            println("Directory replay: ${input.length()} bytes, $changed changed channels")
        }
    }

    @Test fun independentReaderGetsNewSourcesWithFallbackAndReset() {
        val reader = Refresh(RuntimeEnvironment.getApplication())
        val replacement = host + "new.m3u8"
        assertEquals(1,apply(JSONArray().put(row(replacement)).put(row(second.url))))
        assertEquals(original,reader.sources("Example",original))
        val updated = Refresh(RuntimeEnvironment.getApplication())
        assertTrue(updated.updatedAt() > 0)
        assertEquals(listOf(second, first.copy(url = replacement, quality = ""), first, english),
            updated.sources("Example", original))
        assertEquals(listOf(english), updated.sources("Example",listOf(english)))
        updated.reset()
        assertEquals(0L,updated.updatedAt())
        assertEquals(original,updated.sources("Example",original))
    }

    @Test fun untrustedChangesStayOut() {
        val rows = JSONArray().put(row(first.url))
        listOf(host+"a.m3u8?key=123", host+"token/test.m3u8", host+"%2e%2e/old.m3u8",
            host+"../escape.m3u8", host+"page.html", "https://u@tv.example.org/f.mpd",
            "http://tv.example.org/a.m3u8", "https://tv.example.org:8080/a.m3u8",
            "https://other.example.org/cross-feed.mpd").forEach { rows.put(row(it)) }
        rows.put(row(host+"a.mpd").put("channel","Other"))
            .put(row(host+"b.mpd").put("referrer","special"))
            .put(row(host+"c.mpd").put("user_agent","special"))
            .put(row(host+"d.mpd").put("feed","EN"))
        assertEquals(0,apply(rows))
        assertEquals(original,refresh.sources("Example",original))
    }

    @Test fun partialMalformedAndCancelledDownloadsPreserveLastGoodData() {
        val snapshot = JSONArray().put(row(second.url))
        apply(snapshot)
        val time = refresh.updatedAt()
        for (bad in listOf("[]","[","{}",snapshot.toString()+" trailing")) {
            assertThrows(Exception::class.java) { refresh.applySnapshot(bad.byteInputStream(),1,::lookup) }
        }
        assertThrows(IllegalArgumentException::class.java) {
            refresh.applySnapshot(snapshot.toString().byteInputStream(),4,::lookup)
        }
        assertThrows(InterruptedIOException::class.java) {
            refresh.applySnapshot(snapshot.toString().byteInputStream(),1,::lookup) { true }
        }
        val fresh = Refresh(RuntimeEnvironment.getApplication())
        assertEquals(time, fresh.updatedAt())
        assertEquals(listOf(second, first, english), fresh.sources("Example", original))
    }
}
