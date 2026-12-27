package ir.kashi.live

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

class SearchKeyTest {
    @Test fun normalizationMatchesTheAssetFormat() {
        assertEquals("شبکه3", SearchKey.normalize("شَـبكه ٣"))
        assertEquals("شبکه3", SearchKey.normalize("شبکه‌۳"))
        assertEquals("بیبیسیفارسی", SearchKey.normalize("بي بي سي فارسى"))
        assertEquals("ایفیلم", SearchKey.normalize("آی‌فیلم"))
        assertEquals("iraninternational", SearchKey.normalize("Iran International"))
        assertEquals("france24+", SearchKey.normalize("ＦＲＡＮＣＥ ۲٤+"))
        assertEquals("", SearchKey.normalize(".. %_*'"))
    }

    @Test fun typoCorrectionHandlesOneMistakeButPreservesServiceNumbersAndPlus() {
        val target = "iraninternational"
        for (input in listOf(target, "iraninternatonal", "iraninternatioonal", "iraninternatiobal", "iraninternationla")) {
            assertTrue(input, SearchKey.withinOneEdit(input, target))
        }
        assertFalse(SearchKey.withinOneEdit("iraninternatl", target))
        assertFalse(SearchKey.withinOneEdit("irib1", "irib3"))
        assertFalse(SearchKey.withinOneEdit("france24", "france42"))
        assertFalse(SearchKey.withinOneEdit("france24", "france2"))
        assertFalse(SearchKey.withinOneEdit("channel", "channel+"))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CatalogTest {
    @Test fun metadataIntersectsWithNameAliasesLanguageSidebarAndSavedIds() {
        Catalog(RuntimeEnvironment.getApplication()).use { catalog ->
            val countries = catalog.countries()
            assertEquals(countries.distinct().sorted(), countries)
            assertTrue(countries.containsAll(listOf("IR","UK","TR")))
            fun check(query: String, filter: String = "", test: (Channel) -> Boolean) {
                val matches = catalog.search(query, filter)
                assertTrue(query, matches.isNotEmpty() && matches.all(test))
            }
            check("ورزشی فارسی") { "fas" in it.langs && "sports" in it.cats }
            check("اخبار انگلیسی") { "eng" in it.langs && "news" in it.cats }
            check("ترکیه ورزشی") { it.country == "TR" && "sports" in it.cats }
            check("فیلم فارسی") { "fas" in it.langs && "movies" in it.cats }
            check("خبری ایران") { it.country == "IR" && "news" in it.cats }
            check("Persian news") { "fas" in it.langs && "news" in it.cats }
            check("بریتانیا") { it.country == "UK" }
            check("English", "country:uk") { it.country == "UK" && "eng" in it.langs }
            assertEquals("France24.fr", catalog.search("France 24 Arabic", "").first().id)
            assertEquals("ara", catalog.preferredLanguage("France 24 Arabic"))
            assertEquals("IranInternational.uk", catalog.search("ایران", "").first().id)
            assertTrue(catalog.search("Iran International", "country:IR").isEmpty())
            assertTrue(catalog.search("France 29 Arabic", "").none { it.id == "France24.fr" })
            assertTrue(catalog.search("خبری ایران", "country:UK").isEmpty())
            assertEquals(listOf("IranInternational.uk"),
                catalog.personal(listOf("IRIB3.ir", "IranInternational.uk"), "Persian news", 8, 0).map { it.id })
        }
    }

    @Test fun packagedCatalogSupportsSearchPagingAndReopeningWithoutNetwork() {
        val app = RuntimeEnvironment.getApplication()
        val fixture = listOf(File("../tools/cases.json"), File("tools/cases.json")).first { it.isFile }
        val cases = JSONArray(fixture.readText())
        val count = Catalog(app).use { catalog ->
            assertTrue(catalog.count() > 0)
            for (index in 0 until cases.length()) {
                val item = cases.getJSONObject(index)
                val query = item.getString("query")
                val expected = item.getString("expected_channel_id")
                assertEquals(query, expected, catalog.search(query, "").firstOrNull()?.id)
            }

            val iran = catalog.search("ایران اینترنشنال", "fas").single { it.id == "IranInternational.uk" }
            assertEquals(iran, catalog.channel(iran.id))
            val saved = listOf("stale-id", "IRIB3.ir", iran.id)
            assertEquals(listOf(iran), catalog.personal(saved, "", 8, 1))
            assertEquals(listOf(iran), catalog.personal(saved, "Iran Internatonal", 8, 0))
            assertEquals(listOf(iran), catalog.personal(saved, "ایران اینترنشنال", 8, 0))
            assertTrue(catalog.personal(saved, "ناسازگار", 8, 0).isEmpty())
            val streams = catalog.sources(iran.id)
            assertTrue(streams.isNotEmpty())
            assertTrue(streams.all { it.url.startsWith("https://") })
            assertTrue(catalog.search("", "sports").all { "sports" in it.cats.split(',') })
            assertTrue(catalog.search("", "fas").all { "fas" in it.langs.split(',') })
            assertTrue(catalog.search("%'_", "").isEmpty())
            assertTrue(catalog.search("", "fas' OR 1=1 --").isEmpty())
            assertTrue(catalog.sources("' OR 1=1 --").isEmpty())

            for (query in listOf("", "a", "بی بی سی")) {
                val first = catalog.search(query, "", limit = 10)
                val second = catalog.search(query, "", limit = 10, offset = 10)
                val combined = catalog.search(query, "", limit = 20)
                assertEquals(combined, first + second)
                assertEquals(combined, combined.distinctBy { it.id })
            }
            catalog.count()
        }
        Catalog(app).use { assertEquals(count, it.count()) }
    }
}
