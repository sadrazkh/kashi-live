package ir.kashi.live

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class RadioTelevisionTest {
    private val app get() = RuntimeEnvironment.getApplication()
    @Test fun profilesAndOverlappingSchedules() {
        assertEquals(DeviceProfile.LOW,DeviceProfile.select(true,4096,256))
        assertEquals(DeviceProfile.NORMAL,DeviceProfile.select(false,2048,128))
        assertEquals(DeviceProfile.HIGH,DeviceProfile.select(false,4096,256))
        val db = Guide(app)
        val a = Programme("First",20,40)
        val b = Programme("Second",40,60)
        val c = Programme("Conflict",19,41)
        val d = Programme("Earlier",1,20)
        assertEquals(listOf(d,a,b),db.mergeGuide(listOf(a),listOf(d,c,b),4))
    }
    @Test fun iribUsesProgrammeNames() {
        val keys = RadioTelevision.ids(app)
        assertEquals("IRIB3.ir",keys["tv3"])
        val db = Guide(app,"rb")
        val now = Instant.parse("2026-12-27T12:00:00Z").toEpochMilli()
        val xml = """<tv><programme channel="tv3" start="20261227110000" stop="20261227130000"><title>6 دی 1405</title><sub-title>فوتبال استقلال</sub-title></programme></tv>"""
        assertEquals(1,db.replace(xml.byteInputStream(),now))
        assertEquals("فوتبال استقلال",db.schedule("IRIB3.ir",now).single().title)
        assertTrue(db.discover(ProgrammeQuery.parse("فوتبال الان"),now).isNotEmpty())
    }
    @Test fun personalGuideUsesExplicitStationKeysAndConflictsAreSkipped() {
        val db = Guide(app,"extra0")
        val now = Instant.parse("2026-12-27T12:00:00Z").toEpochMilli()
        val xml = buildString {
            append("<tv><channel id='local'><display-name>شبکه استانی سهند HD</display-name></channel>")
            append("<channel id='telewebion:tv3'><display-name>شبکه دو</display-name></channel>")
            for (key in listOf("telewebion:abadan","tv3","local","telewebion:tv3")) {
                append("<programme channel='$key' start='202612271100' stop='202612271300'><title>News</title></programme>")
            }
            append("</tv>")
        }
        assertEquals(2,db.replace(xml.byteInputStream(),now))
        assertEquals(setOf("AbadanTV.ir","SahandTV.ir"),db.stations(now).toSet())
        val raw = """<tv generator-info-name="IRIB Extractor by @kgkaku">
            <programme channel="tv3" start="202612271100" stop="202612271300">
            <title>6 دی 1405</title><sub-title>خبر</sub-title></programme></tv>"""
        assertEquals(1,db.replace(raw.byteInputStream(),now))
        assertEquals("خبر",db.schedule("IRIB3.ir",now).single().title)
    }

    @Test fun tomorrowSearchAppliesWindowBeforeRowLimit() {
        val db = Guide(app)
        val day = java.time.LocalDate.of(2026,12,27)
        val now = day.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val utc = java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss",java.util.Locale.ROOT)
            .withZone(java.time.ZoneOffset.UTC)
        fun stamp(seconds:Long) = utc.format(Instant.ofEpochMilli(now).plusSeconds(seconds))
        val xml = buildString {
            append("<tv>")
            for (s in (1L..265L)+90000L) {
                append("<programme channel='IRIB3.ir' start='"+stamp(s)+"' stop='"+stamp(s+1)+"'><title>News</title></programme>")
            }
            append("</tv>")
        }
        assertEquals(266,db.replace(xml.byteInputStream(),now))
        assertEquals(now+90000000L,db.discover(ProgrammeQuery.parse("News tomorrow"),now).single().second.start)
    }

    @Test fun measureSameClockCoverage() {
        val regions = listOf("KASHI_IRIB_EXPORT","KASHI_IRAN_EXPORT","KASHI_INTL_EXPORT")
        val paths = regions.map { System.getenv(it) }
        org.junit.Assume.assumeTrue(paths.all { !it.isNullOrBlank() })
        val now = Instant.parse("2026-12-27T12:00:00Z").toEpochMilli()
        fun stream(index:Int) = java.io.File(requireNotNull(paths[index])).inputStream()
        // Exercise exclusion of the legacy archive even when upgrading with a cached copy.
        Guide(app,"rb").replace(stream(0),now)
        assertTrue(Guide(app).stations(now).isEmpty())
        Guide(app,"fa").replace(stream(1),now)
        Guide(app,"ii").replace(stream(2).use { BroadcasterGuide.parse(it){false} },now)
        val domestic = System.getenv("KASHI_DOMESTIC_DIR")
        if (!domestic.isNullOrEmpty()) {
            DomesticGuide.importDay(app,now,{false}) { host ->
                java.io.File(domestic,DomesticGuide.fixture(host)).readText()
            }
        }
        val sat = System.getenv("KASHI_SATELLITE_DIR")
        if (!sat.isNullOrEmpty()) {
            val days = listOf(java.time.LocalDate.parse("2026-12-27"),java.time.LocalDate.parse("2026-12-28"))
            val xml = SatelliteGuide.encode(days,now,{false},additional={ id,day ->
                java.io.File(sat,if(id=="Sat7Pars.cy") "sat8-sat.txt" else "sat8-broadcast${day.dayOfMonth}.txt").inputStream()
            }) { id,day ->
                if (id=="iFilmPersian.ir") error("No historical fixture")
                val tag = if (id=="iFilm2.ir") (if(day.dayOfMonth==27) "filmfa2" else "fa2tomorrow")
                    else (if(day.dayOfMonth==27) "voa" else "voa2")
                java.io.File(sat,"sat6-$tag.txt").inputStream()
            }
            Guide(app,"satellite").replace(xml,now)
        }
        Catalog(app).use { catalog ->
            val ids = catalog.search("","fas",catalog.count()).map { it.id }
            val lists = Guide(app).nowNext(ids,now)
            val current = lists.values.count { rows -> rows.any { now in it.start until it.end } }
            val both = lists.values.count { rows -> rows.any { now in it.start until it.end } && rows.any { it.start > now } }
            val alternatives = ids.count { id ->
                catalog.sources(id).groupBy { it.lang to it.feed }.values.any { it.distinctBy { s -> s.url }.size > 1 }
            }
            val report = java.io.File("build/reports/persian-coverage.csv")
            requireNotNull(report.parentFile).mkdirs()
            report.bufferedWriter().use { out ->
                out.write("\uFEFFObserved UTC,Station ID,Display name,Has listing,On now,Now and next,URL count,Matching alternative,Provider hosts\n")
                for (id in ids) {
                    val station = requireNotNull(catalog.channel(id))
                    val live = lists[id].orEmpty()
                    val feeds = catalog.sources(id)
                    val active = live.any { now in it.start until it.end }
                    val next = active && live.any { it.start > now }
                    val backup = feeds.groupBy { it.lang to it.feed }.values.any { group -> group.map { it.url }.distinct().size > 1 }
                    val hosts = feeds.map { java.net.URI(it.url).host }.distinct().size
                    val values = listOf(Instant.ofEpochMilli(now),id,station.fa.ifBlank { station.name },live.isNotEmpty(),active,next,feeds.size,backup,hosts)
                    out.write(values.joinToString(",") { field ->
                        val value = field.toString().replace("\"","\"\"")
                        val prefix = if (value.firstOrNull() in listOf('=', '+', '@', '-')) "'" else ""
                        "\"$prefix$value\""
                    }+"\n")
                }
            }
            println("Same clock coverage of ${ids.size} Persian channels: ${lists.size} with listings, $current current, $both current and next, $alternatives with a second URL")
            assertTrue("IRIB3.ir" in lists && "IranInternational.uk" in lists)
            assertTrue(current in 1..lists.size && both <= current)
        }
    }

    @Test fun replayRegionalGuide() {
        val path = System.getenv("KASHI_IRIB_EXPORT")
        org.junit.Assume.assumeTrue(!path.isNullOrBlank())
        val db = Guide(app,"rb")
        val now = Instant.parse("2026-12-27T12:00:00Z").toEpochMilli()
        val count = db.replace(java.io.File(requireNotNull(path)).inputStream(),now)
        val ids = db.search("",256,now).map { it.first }.distinct()
        println("IRIB guide replay $count programmes ${ids.size} channels $ids")
        assertTrue("IRIB3.ir" in ids)
    }
}
