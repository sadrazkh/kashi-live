package ir.kashi.live

import java.io.File
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class DomesticGuideTest {
    private val day = LocalDate.parse("2026-12-27")
    private val now = Instant.parse("2026-12-27T12:00:00Z").toEpochMilli()
    private val app get() = RuntimeEnvironment.getApplication()

    private fun row(time:String,name:String,length:String) = """
        <tr><div class='text-center'>$time</div><div class='a program-name'>
        <a href='ignored' title='$name'>label</a></div><div><i></i> $length</div></tr>"""

    @Test fun datedTehranListingsAndCoincidentShortItems() {
        val page = """<html data-date="2026-12-27">""" +
            row("15:30","Promo","00:00:05") + row("15:30","A &amp; B","00:14:32") +
            row("15:45","Quiz","00:15:00") + row("29:01","Broken","01:00:00") + "</html>"
        val rows = DomesticGuide.parse(page,day)
        assertEquals(listOf(Programme("A & B",now,now+900000),Programme("Quiz",now+900000,now+1800000)),rows)
        assertTrue(DomesticGuide.parse(page,day.plusDays(1)).isEmpty())
        assertTrue(DomesticGuide.parse(page.dropLast(3),day).isEmpty())
        assertEquals(2,DomesticGuide.importDay(app,now,{false}) { if (it=="tv3.ir") page else "" })
        assertEquals(rows,Guide(app).schedule("IRIB3.ir",now))
        assertEquals(0,DomesticGuide.importDay(app,now,{true}) { error("Cancelled") })
        assertEquals(rows,Guide(app).schedule("IRIB3.ir",now))
    }

    @Test fun separateDocumentaryLayoutAndLimits() {
        val page = """<html data-date="2026-12-27"><li><div class='time'><span>15:30 <br/></span>
            <img src='unused' alt='Documentary'><p>مدت : 38:20</p></li></html>"""
        assertEquals(Programme("Documentary",now,now+2300000),DomesticGuide.parse(page,day,true).single())
        assertTrue(runCatching { DomesticGuide.download(ByteArray(640*1024+1).inputStream()){false} }.isFailure)
        assertTrue(runCatching { DomesticGuide.download(page.byteInputStream()){true} }.isFailure)
    }

    @Test fun portalRequiresChannelAndDate() {
        val page = """<html data-date="2026-12-27"><title>
            جدول پخش شبکه نمایش - 1405/10/06
            </title>""" + row("15:30","Film","01:00:00") + row("16:30","Trailer","00:05:00") + "</html>"
        assertEquals(2,DomesticGuide.importDay(app,now,{false}) { if(it.endsWith("tv")) page else "" })
        assertEquals("Film",Guide(app).schedule("NamayeshTV.ir",now).first().title)
        assertTrue(Guide(app).schedule("Tamasha.ir",now).isEmpty())
    }

    @Test fun replayPublicSchedulePages() {
        val dir = System.getenv("KASHI_DOMESTIC_DIR")
        org.junit.Assume.assumeTrue(!dir.isNullOrBlank())
        val count = DomesticGuide.importDay(app,now,{false}) { host ->
            File(requireNotNull(dir),DomesticGuide.fixture(host)).inputStream().use { DomesticGuide.download(it){false} }
        }
        val schedules = Guide(app).nowNext(DomesticGuide.stations.values.toList(),now)
        val current = schedules.values.count { rows -> rows.any { now in it.start until it.end } }
        println("Domestic guide replay $count listings on ${schedules.size} stations, $current current")
        assertEquals(DomesticGuide.stations.filterKeys { File(dir,DomesticGuide.fixture(it)).isFile }.values.toSet(),schedules.keys)
        assertTrue(current > 0)
    }
}
