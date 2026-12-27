package ir.kashi.live

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class ExtraGuideTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val first = "https://example.org/fa.xml.gz"
    private val second = "https://example.org/en.xmltv"
    private fun feed(id:String,title:String):String {
        val now = Instant.now()
        val clock = DateTimeFormatter.ofPattern("yyyyMMddHHmmss",Locale.ROOT).withZone(ZoneOffset.UTC)
        val start = clock.format(now.minusSeconds(200))
        val end = clock.format(now.plusSeconds(1000))
        return """<tv><programme channel="$id" start="$start" stop="$end"><title>$title</title></programme></tv>"""
    }

    @Test fun normalizeAndRejectCredentialsAndPrivateUrlsAtomically() {
        assertTrue(ExtraGuide.set(app,"https://EXAMPLE.org:443/fa.xml.gz\n$first   $second"))
        assertEquals("$first $second", ExtraGuide.urls(app))
        val invalid = listOf("https://user:password@example.org/data.xml", "http://example.org/t.xml",
            "https://127.0.0.1/t.xml","https://host.local/t.xml","$first#fragment","$first?username=b",
            "https://example.org:8443/t.xml","https://example.org/../t.xml","https://example.org/token/t.xml",
            "https://example.org/%2e%2e/t.xml","https://example.org/live.m3u8","$first $second https://example.org/a.xml https://example.org/b.xml")
        invalid.forEach { assertFalse(it,ExtraGuide.set(app,it)) }
        assertEquals("$first $second",ExtraGuide.urls(app))
    }

    @Test fun independentSnapshotsFallbackBackoffAndClear() {
        val db = Guide(app)
        assertTrue(ExtraGuide.set(app,"$first $second"))
        assertEquals(2,ExtraGuide.refresh(app,false,{false}) { url,store ->
            val xml = if (url==first) feed("IRIB3.ir","Old") else feed("IRIB1.ir","Other")
            store(xml.byteInputStream())
        })
        var calls = 0
        assertEquals(0,ExtraGuide.refresh(app,false,{false}) { _,_ -> calls++; 0 })
        assertEquals(0,calls)
        assertEquals(1,ExtraGuide.refresh(app,true,{false}) { url,store ->
            if (url==first) error("Offline")
            store(feed("IRIB1.ir","Updated").byteInputStream())
        })
        assertEquals("Old",db.schedule("IRIB3.ir").single().title)
        assertEquals("Updated",db.schedule("IRIB1.ir").single().title)
        assertTrue(ExtraGuide.set(app,first))
        assertTrue(db.schedule("IRIB1.ir").isEmpty())
        assertEquals(0,ExtraGuide.refresh(app,true,{true}) { _,_ -> calls++; 0 })
        assertEquals(0,calls)
        assertTrue(ExtraGuide.set(app,""))
        assertFalse(db.available())
    }
}
