package ir.kashi.live

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class GuideModeTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val now = Instant.parse("2026-12-27T12:00:00Z").toEpochMilli()
    private fun show(id:String, start:String, end:String, name:String) =
        """<programme channel="IRIB$id.ir" start="20261227$start +0000" stop="20261227$end +0000"><title>$name</title></programme>"""

    @Test fun partialDayReplacementRetainsOtherStationsAndRemovesConflicts() {
        val db = Guide(app,"domestic")
        val original = show("1","1100","1210","Old")+show("2","1150","1230","فوتبال")
        val fresh = show("1","1155","1215","فیلم امروز")
        db.replace("<tv>$original</tv>".byteInputStream(),now)
        assertEquals(1,db.replace("<tv>$fresh</tv>".byteInputStream(),now))
        val guide = Guide(app)
        assertEquals(2,guide.stations(now).size)
        assertEquals("فیلم امروز",guide.schedule("IRIB1.ir",now).single().title)
        val intent = ProgrammeQuery.parse("")
        assertEquals(setOf("IRIB1.ir"),guide.picks(GuideMode.FILMS,intent,now).keys)
        assertEquals(setOf("IRIB2.ir"),guide.picks(GuideMode.SPORTS,intent,now).keys)
        assertTrue(guide.picks(GuideMode.SAVED,intent,now,setOf("IRIB2.ir")).isEmpty())
        assertTrue(guide.updatedAt()>0)
    }

    @Test fun partialImportsDoNotRefreshMissingStations() {
        val bundle=Guide(app,"bundle")
        val one=show("1","1100","1300","A")
        val two=show("2","1200","1400","B")
        bundle.replace("<tv>$one$two</tv>".byteInputStream(),now)
        bundle.replace("<tv>$two</tv>".byteInputStream(),now+60000)
        val guide=Guide(app)
        assertEquals(now,guide.receivedAt("IRIB1.ir"))
        assertEquals(now+60000,guide.receivedAt("IRIB2.ir"))
        assertEquals(0L,guide.receivedAt("Unknown"))
    }

    @Test fun currentOnlyIncludesEventsSpanningNow() {
        val db=Guide(app)
        val one=show("1","1100","1300","A")+show("1","1300","1400","B")
        val two=show("2","1330","1400","C")
        db.replace("<tv>$one$two</tv>".byteInputStream(),now)
        val result=db.picks(GuideMode.NOW,ProgrammeQuery.parse(""),now)
        assertEquals(setOf("IRIB1.ir"),result.keys)
        assertEquals("A",result.values.single().single().title)
        assertEquals(Instant.parse("2026-12-27T14:30:00Z").toEpochMilli(),
            GuideMode.TONIGHT.evening(now,ZoneId.of("Asia/Tehran")))
        assertEquals(now,GuideMode.TONIGHT.evening(now,ZoneId.of("Asia/Tokyo")))
    }

    @Test fun dayUsesLocalMidnightAndRespectsDst() {
        val start = Instant.parse("2026-03-29T00:00:00Z").toEpochMilli()
        val end = GuideMode.TODAY.until(start, ZoneId.of("Europe/London"))
        assertEquals(23*HOUR_MS,end-start)
        assertEquals(Instant.parse("2026-12-27T20:30:00Z").toEpochMilli(),
            GuideMode.TODAY.until(now,ZoneId.of("Asia/Tehran")))
    }
}
