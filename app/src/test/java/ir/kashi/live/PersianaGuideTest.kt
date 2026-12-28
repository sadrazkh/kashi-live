package ir.kashi.live

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class PersianaGuideTest {
    private val date = LocalDate.parse("2026-12-25")
    private val start = date.atStartOfDay(ZoneOffset.UTC).toEpochSecond()
    private val guide get() = Guide(RuntimeEnvironment.getApplication(),"persiana")
    private fun sample(slug:String, t:Long) = """{"channel_id":"$slug","title_fa":"—","title_en":"A & B","starts_at":$t,"ends_at":${t+3600}}"""

    @Test fun explicitMappingAndMidnightCarry() {
        val now = (start+86400)*1000
        val xml = PersianaGuide.combine(listOf(date,date.plusDays(1)),now,{false}) { day ->
            val row = if (day==date) sample("turkey",start+86300) else sample("sport2",start+87400)
            """{"date":"$day","programs":[$row]}""".byteInputStream()
        }
        assertEquals(1,guide.replace(xml,now))
        val result = guide.schedule("PersianaTurkiye.fr",now).single()
        assertEquals("A & B",result.title)
        assertEquals(now-100000,result.start)
    }

    @Test fun newStationsRequireExactBroadcasterIdsAndMatchBundledCatalog() {
        val now = start * 1000
        val rows = listOf("Podcast", "Voyage", "setmix", "podcast", "voyage", "SetMix")
            .mapIndexed { index, slug -> sample(slug, start + index * 3600L) }
        val xml = PersianaGuide.combine(listOf(date),now,{false}) {
            """{"date":"$date","programs":[${rows.joinToString(",")}]}""".byteInputStream()
        }
        assertEquals(3, guide.replace(xml,now))
        listOf("PersianaPodcast.fr", "PersianaVoyage.fr", "PersianaSetMix.fr").forEachIndexed { index, id ->
            assertEquals(now + index * 3600000L, guide.schedule(id,now).single().start)
        }
    }

    @Test fun rejectWrongDayCancelledStaleOrMalformedWithoutErasingCache() {
        val now = start*1000
        val record = sample("plus",start)
        fun load(data:String, cancelled:Boolean=false) {
            val xml = PersianaGuide.combine(listOf(date),now,{cancelled}) { data.byteInputStream() }
            guide.replace(xml,now)
        }
        val good = """{"date":"$date","programs":[$record]}"""
        load(good)
        for (bad in listOf(good.dropLast(1),good.replace("25","24"),
                good.replace(record,""),good.replace(record,sample("plus",start-7200)))) {
            assertTrue(runCatching { load(bad) }.isFailure)
        }
        assertTrue(runCatching { load(good,true) }.isFailure)
        assertEquals("A & B",guide.schedule("PersianaPlus.fr",now).single().title)
    }

    @Test fun tomorrowFailureDoesNotDiscardTodayOrLeakRowsFromInvalidDay() {
        val now = start*1000
        val data=PersianaGuide.combine(listOf(date,date.plusDays(1)),now,{false}) { day ->
            val row=if(day==date) sample("series",start) else sample("family",start+86400)
            """{"programs":[$row],"date":"$date"}""".byteInputStream()
        }
        assertEquals(1,guide.replace(data,now))
        assertEquals("A & B",guide.schedule("PersianaSeries.fr",now).single().title)
        assertTrue(guide.schedule("PersianaFamily.fr",now).isEmpty())
    }

    @Test fun historicalExportWhenProvided() {
        val path = System.getenv("KASHI_PERSIANA_EXPORT")
        assumeTrue(!path.isNullOrBlank())
        val now = start*1000
        val xml = PersianaGuide.combine(listOf(date),now,{false}) { File(requireNotNull(path)).inputStream() }
        val count = guide.replace(xml,now)
        println("Persiana historical replay: $count")
        assertTrue(count > 100)
        assertTrue(guide.schedule("PersianaFamily.fr",now).isNotEmpty())
    }
}
