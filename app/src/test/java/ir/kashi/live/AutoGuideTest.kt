package ir.kashi.live

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AutoGuideTest {
    @Test fun mirrorFallbackExpiryAndManualPriority() {
        val app = RuntimeEnvironment.getApplication()
        val now = System.currentTimeMillis()
        val fmt = DateTimeFormatter.ofPattern("yyyyMMddHHmmss",Locale.ROOT).withZone(ZoneOffset.UTC)
        fun stamp(h: Int) = fmt.format(Instant.ofEpochMilli(now+h*HOUR_MS))
        fun row(h: Int, name: String) = """<programme channel="IRIB1.ir" start="${stamp(h)}" stop="${stamp(h+2)}"><title>$name</title></programme>"""
        fun xml(title: String) = ("<tv>"+row(-1,title)+row(1,"Next")+row(49,"Later")+"</tv>").byteInputStream()
        val urls = mutableListOf<String>()
        val auto = AutoGuide(app,"https://example.org") { url ->
            urls.add(url)
            if (urls.size == 2) xml("کاشی") else "<tv/>".byteInputStream()
        }
        val db = Guide(app)
        assertEquals(2,auto.refresh("IR",true))
        assertEquals("https://example.org/epg/fa.xml.gz",urls.first())
        assertEquals(0,auto.refresh())
        assertEquals(2,urls.size)
        assertEquals("کاشی",db.search("كاشي").single().second.title)
        assertEquals(2,db.search("",200,now).size)
        assertEquals(-1,auto.refresh(force=true))
        assertEquals(0,auto.refresh())
        assertEquals(2,db.nowNext(listOf("IRIB1.ir")).getValue("IRIB1.ir").size)
        assertEquals(3,db.replace(xml("Manual")))
        assertEquals("Manual",db.schedule("IRIB1.ir").first().title)
        db.clear()
        assertEquals("کاشی",db.schedule("IRIB1.ir").first().title)
        Guide(app,"fa").clear()
    }
}
