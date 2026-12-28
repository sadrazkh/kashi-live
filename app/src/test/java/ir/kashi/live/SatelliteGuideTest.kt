package ir.kashi.live

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class SatelliteGuideTest {
    private val day = LocalDate.parse("2026-12-27")
    private val now = Instant.parse("2026-12-27T12:00:00Z").toEpochMilli()
    private val guide get() = Guide(RuntimeEnvironment.getApplication(),"satellite")

    @Test fun officialDayAndMidnightUseTehranRegardlessOfDeviceZone() {
        val page = """<a href="/schedule/tv/86/2026/12/27" class="calendar__day-link--selected">
            <span class="date schedule__time pos-rel" >۲۳:۰۰ - ۰۱:۰۰</span>
            <h4 class="schedule__item-title">شب</h4>"""
        fun load(html:String) = SatelliteGuide.encode(listOf(day),now,{false}) { id,_ ->
            if (id=="iFilm2.ir") error("Unavailable")
            html.byteInputStream()
        }
        assertEquals(1,guide.replace(load(page),now))
        val item = guide.schedule("VoATVPersian.us",now).single()
        assertEquals(Instant.parse("2026-12-27T19:30:00Z").toEpochMilli(),item.start)
        assertEquals(2*HOUR_MS,item.end-item.start)
        assertTrue(runCatching { guide.replace(load(page.replace("/27","/26")),now) }.isFailure)
        assertEquals(item,guide.schedule("VoATVPersian.us",now).single())
        assertTrue(runCatching { SatelliteGuide.encode(listOf(day),now,{true}) { _,_ -> load(page) } }.isFailure)
    }

    @Test fun movieFeedRequiresMatchingPerShowTimestamps() {
        val start = Instant.parse("2026-12-27T11:30:00Z").toEpochMilli()
        fun movie(second:Long, station:String="iFilm2.ir") = SatelliteGuide.encode(listOf(day),now,{false}) { id,_ ->
            require(id == station)
            """[{"Time":"15:00","Date":"/Date($start)/","Title":"Show"},
                {"Time":"16:00","Date":"/Date($second)/","Title":"Later"}]""".byteInputStream()
        }
        assertEquals(1,guide.replace(movie(start+HOUR_MS),now))
        assertEquals(Programme("Show",start,start+HOUR_MS),guide.schedule("iFilm2.ir",now).single())
        assertTrue(guide.schedule("iFilmPersian.ir",now).isEmpty())
        assertEquals(1,guide.replace(movie(start+HOUR_MS,"iFilmPersian.ir"),now))
        assertEquals(Programme("Show",start,start+HOUR_MS),guide.schedule("iFilmPersian.ir",now).single())
        assertTrue(runCatching { guide.replace(movie(start),now) }.isFailure)
    }

    @Test fun utcDaysAndInvalidProviderIsolation() {
        val current = """{"brand":"Show","start":"2026-12-27T12:15:00Z","end":"2026-12-27T13:00:00Z"}"""
        val off = current.replace("Show","Pause").replace("{","""{"offAir":true,""")
        val page = """{"data":{"dayBroadcasts":{"broadcasts":[$current,$off]}}}"""
        val rows = mutableListOf<Programme>()
        UtcSatellite.ingest(now,{false},{ id,_ ->
            if (id=="BBCPersian.uk") page.byteInputStream() else error("offline")
        }) { _,p -> rows.add(p) }
        assertEquals(listOf(Programme("Show",now+900000,now+HOUR_MS)),rows)
    }

    @Test fun replayPublicUtcSchedules() {
        val dir=System.getenv("KASHI_SATELLITE_DIR")
        assumeTrue(!dir.isNullOrEmpty() && File(dir,"sat8-sat.txt").exists())
        val data=SatelliteGuide.encode(listOf(day),now,{false},additional={ id,date ->
            File(dir,if(id=="Sat7Pars.cy") "sat8-sat.txt" else "sat8-broadcast${date.dayOfMonth}.txt").inputStream()
        }) { _,_ -> error("unavailable") }
        println("UTC guide replay "+guide.replace(data,now))
        for (id in listOf("BBCPersian.uk","Sat7Pars.cy")) {
            val rows=guide.schedule(id,now)
            assertTrue(id,rows.size>1 && now in rows.first().start until rows.first().end)
            assertTrue(rows.none { "&#" in it.title })
        }
    }

    @Test fun replayPublicSchedules() {
        val dir = System.getenv("KASHI_SATELLITE_DIR")
        assumeTrue(!dir.isNullOrEmpty())
        val data = SatelliteGuide.encode(listOf(day,day.plusDays(1)),now,{false}) { id,date ->
            if (id == "iFilmPersian.ir") error("No historical fixture")
            val name = if (id=="iFilm2.ir") (if (date==day) "filmfa2" else "fa2tomorrow")
                else (if(date==day) "voa" else "voa2")
            File(dir,"sat6-$name.txt").inputStream()
        }
        val count = guide.replace(data,now)
        println("Satellite guide replay $count")
        for (id in listOf("iFilm2.ir","VoATVPersian.us")) {
            val rows = guide.schedule(id,now)
            assertTrue(id,rows.size > 1 && now in rows.first().start until rows.first().end)
        }
    }
}
