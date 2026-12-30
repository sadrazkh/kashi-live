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
    @Test fun persianSourcesMergeAndSurvivePartialFailure() {
        val app = RuntimeEnvironment.getApplication()
        val now = System.currentTimeMillis()
        val fmt = DateTimeFormatter.ofPattern("yyyyMMddHHmmss",Locale.ROOT).withZone(ZoneOffset.UTC)
        val start = fmt.format(Instant.ofEpochMilli(now-30000))
        val end = fmt.format(Instant.ofEpochMilli(now+HOUR_MS))
        val ids = listOf("GEMFit.tr","PersianaFamily.fr","HispanTV.ir")
        var calls = 0
        val auto = AutoGuide(app) { url ->
            val id = ids[calls++ % 3]
            if (calls == 1) assertTrue(url.endsWith("/guide-v1/fa.xml.gz"))
            if (calls > 3 && id != "HispanTV.ir") error("offline")
            """<tv><programme channel="$id" start="$start" stop="$end"><title>Show $calls</title></programme></tv>""".byteInputStream()
        }
        assertEquals(3,auto.refresh(force=true))
        assertEquals(0,auto.refresh())
        assertEquals(3,calls)
        assertEquals(1,auto.refresh(force=true))
        val rows = Guide(app).nowNext(ids,now)
        assertEquals(listOf("Show 1","Show 2","Show 6"),ids.map { rows[it]?.single()?.title })
        Catalog(app).use { db ->
            val summary = Guide(app).coverage(db,Refresh(app),now)
            // HispanTV is Spanish and must not inflate Persian coverage.
            assertTrue(summary,summary.contains("دارای جدول 2 "))
            assertTrue(summary,summary.contains("پشتیبان عمومی 111"))
            assertTrue(Guide(app).coverage(db,Refresh(app),now+2*HOUR_MS).contains("منقضی 2 "))
        }
    }

    @Test fun regionalRoutingAndStaleCleanup() {
        val app = RuntimeEnvironment.getApplication()
        val now = System.currentTimeMillis()
        val fmt = DateTimeFormatter.ofPattern("yyyyMMddHHmmss",Locale.ROOT).withZone(ZoneOffset.UTC)
        fun stamp(h: Int) = fmt.format(Instant.ofEpochMilli(now+h*HOUR_MS))
        val xml = """<tv><channel id="trt"><display-name>TRT WORLD HD</display-name></channel>
            <programme channel="trt" start="${stamp(-1)}" stop="${stamp(2)}"><title>Live</title></programme></tv>"""
        val urls = mutableListOf<String>()
        val auto = AutoGuide(app) { url -> urls.add(url); xml.byteInputStream() }
        assertEquals(0,auto.refresh("../",true))
        assertEquals(0,auto.refresh("TR",true) { true })
        assertTrue(urls.isEmpty())
        assertEquals(1,auto.refresh("TR",true))
        assertEquals("Live",Guide(app).schedule("TRTWorld.tr").single().title)
        assertEquals(-1,auto.refresh("UK",true))
        assertTrue(urls.last().endsWith("/epg/gb.xml.gz"))
        Guide.prune(app,now+98*HOUR_MS)
        assertFalse(Guide(app,"tr").installed())
    }

    @Test fun replayRegionalExportsWhenProvided() {
        val tr = System.getenv("KASHI_TURKEY_EXPORT")
        val ir = System.getenv("KASHI_IRAN_EXPORT")
        org.junit.Assume.assumeTrue(!tr.isNullOrBlank() && !ir.isNullOrBlank())
        val app = RuntimeEnvironment.getApplication()
        val now = Instant.parse("2026-12-27T12:00:00Z").toEpochMilli()
        for ((region,path) in listOf("fa" to ir, "tr" to tr)) {
            val reader = Guide(app,region)
            val count = reader.replace(java.io.File(requireNotNull(path)).inputStream(),now)
            println("Regional XMLTV $region: $count imported programmes")
            assertTrue(count > 0)
            assertTrue(reader.schedule(if (region == "fa") "HispanTV.ir" else "TRTWorld.tr",now).isNotEmpty())
            reader.clear()
        }
    }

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
        assertEquals(3,urls.size)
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
