package ir.kashi.live

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class SearchDiscoveryTest {
    @Test fun timeWordsAndNatureUseProgrammeWindows() {
        val now=java.time.LocalDate.now().atTime(12,0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val evening=ProgrammeQuery.parse("فوتبال امشب")
        assertFalse(evening.matches(Programme("فوتبال",now,now+HOUR_MS),now))
        assertTrue(evening.matches(Programme("football",now+8*HOUR_MS,now+9*HOUR_MS),now))
        val next=ProgrammeQuery.parse("مسابقه فردا")
        assertTrue(next.matches(Programme("مسابقه فوتبال",now+24*HOUR_MS,now+25*HOUR_MS),now))
        assertFalse(next.matches(Programme("مسابقه",now+2*HOUR_MS,now+3*HOUR_MS),now))
        assertTrue(ProgrammeQuery.parse("مستند حیوانات").matches("مستند حیات وحش"))
        assertTrue(ProgrammeQuery.parse("سریال ترکی").matches("سریال"))
    }
    @Test fun variantsAndFacetsUseSameOfflineIndex() {
        Catalog(RuntimeEnvironment.getApplication()).use { catalog ->
            val names = mapOf(
                "IRIB3.ir" to listOf("shabakeh seh","shabake se","shabakeh ٣","شبکه سه","tv3","irib seh","se sima"),
                "IRIB1.ir" to listOf("shabakeh yek","شبكه ١"),
                "IRIB4.ir" to listOf("shabakeh char","shabakeh chahaar"),
                "IranInternational.uk" to listOf("xraninternational","iran internashnal","iran intl"),
                "BBCPersian.uk" to listOf("bbc parsi","bi bi si farsi"),
                "PersianaCinema.fr" to listOf("persiana film","پرشیانا سینما")
            )
            for ((id,queries) in names) for (q in queries) assertEquals(q,id,catalog.search(q,"",1).firstOrNull()?.id)
            assertTrue(catalog.search("shabakeh 8","").none { it.id=="IRIB3.ir" })
            assertTrue(catalog.search("جم","").all { "fas" in it.langs })
            assertTrue(catalog.search("شبکه آلمان","").let { rows -> rows.isNotEmpty() && rows.all { it.country=="DE" } })
            assertTrue(catalog.search("فوتبال الان","fas").let { rows ->
                rows.isNotEmpty() && rows.all { "sports" in it.cats && "fas" in it.langs }
            })
            assertEquals("IRIB3.ir",catalog.personal(listOf("IRIB1.ir","IRIB3.ir"),"shabakeh seh",8,0).single().id)
        }
    }

    @Test fun intentRetainsKeywordsWhileHandlingCurrentTimeAndLanguage() {
        val live = ProgrammeQuery.parse("فوتبال الان")
        assertEquals("sports",live.category)
        assertTrue(live.liveOnly)
        val game = Programme("پخش مستقیم فوتبال",20,30)
        assertTrue(live.matches(game,20))
        assertFalse(live.matches(game,30))
        assertFalse(live.matches("والیبال"))
        assertTrue(live.matches("Wednesday Football"))
        val team = ProgrammeQuery.parse("فوتبال esteghlal")
        assertTrue(team.matches("فوتبال استقلال و سپاهان"))
        assertFalse(team.matches("فوتبال پرسپولیس و سپاهان"))
        assertTrue(ProgrammeQuery.parse("کارتون").matches("انیمیشن"))
        assertTrue(ProgrammeQuery.parse("اخبار فارسی").matches("خبر شبانگاهی"))
        assertEquals("fas",ProgrammeQuery.parse("فیلم ایرانی").language)
        assertTrue(ProgrammeQuery.parse("آفتاب").terms.contains("آفتاب"))
        assertTrue(ProgrammeQuery.parse("").matches("برنامه"))
    }
}
