package ir.kashi.live

import android.app.Application
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SatelliteListTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()
    private val list get() = SatelliteList(app)
    private val file get() = listOf(File("../tools/reviewed9.json"),File("tools/reviewed9.json")).first { it.isFile }
    private val extra = """{"id":"GEMTest.tr","name":"GEM Test","fa":"جم آزمایش","country":"TR","cats":"movies","url":"https://ib.abntv.live/hls/gemtest.m3u8"}"""
    private fun install(text: String) = list.install(text.byteInputStream()) { false }

    @Test fun newCatalogRetriesSelectedPacksWithoutWaitingForYesterdayCooldown() {
        list.reset()
        val now = System.currentTimeMillis()
        assertFalse(list.beginCheck(now,"old.db",false))
        list.select(setOf("europe"))
        val state = app.getSharedPreferences("satellite-list-v1",0)
        state.edit().putString("checked","old.db").putLong("next",now + 7200000L).apply()
        assertFalse(list.beginCheck(now,"old.db",false))
        assertTrue(list.beginCheck(now,"new.db",false))
        assertFalse(list.beginCheck(now + 1,"new.db",false))
        assertTrue(list.beginCheck(now + 3600001L,"new.db",false))
        assertEquals(setOf("europe"),list.selected())
        list.reset()
    }

    @Test fun gemIsBundledAndTheMatchingFeedIsANoop() {
        list.reset()
        Catalog(app).use { db ->
            for (query in listOf("جم","GEM","جم گروپ","gem group")) {
                val hits = db.search(query,"")
                assertTrue(query,hits.size >= 18)
                assertTrue(query,hits.all { "fas" in it.langs })
            }
            assertEquals("GEMFit.tr",db.search("جم فیت","fas").first().id)
            assertEquals("GEMFood.tr",db.search("GemFood","").first().id)
            assertEquals("GEMFood2.tr",db.search("جم فود ۲","").first().id)
            assertEquals("IranFilmTV.ir",db.search("ایران فیلم","iran_movies").first().id)
            assertEquals("KhaneHonarmandan.live", db.search("خانه هنرمندان","iran_movies").first().id)
            assertEquals("RaviTV.us", db.search("راوی","fas").first().id)
            assertFalse(install(file.readText()))
            assertTrue(db.sources("GEMFit.tr").first().url.endsWith("/gemfit.m3u8"))
        }
    }

    @Test fun newStationAndUpdatedPathAreAtomicAndResettable() {
        list.reset()
        val updated = file.readText().replace("gemfit.m3u8","gemfitnew.m3u8")
            .trimEnd().dropLast(1) + "," + extra + "]"
        Catalog(app).use { before ->
            assertTrue(install(updated))
            assertFalse(install(updated))
            assertNull(before.channel("GEMTest.tr"))
            Catalog(app).use { after ->
                assertEquals(before.count()+1,after.count())
                assertEquals("GEMTest.tr", after.search("جم آزمایش","fas").first().id)
                assertEquals("GEMTest.tr", after.search("gemtest","movies").first().id)
                assertEquals(listOf("gemfitnew.m3u8","gemfit.m3u8","stream.m3u8","stream.m3u8"),after.sources("GEMFit.tr").map { it.url.substringAfterLast('/') })
            }
        }
        list.reset()
        Catalog(app).use { assertNull(it.channel("GEMTest.tr")) }
    }

    @Test fun multilingualFeedInstallsAtomicallyAndCanBeRetired() {
        list.reset()
        val daily = File(file.parentFile,"daily22.json").readText()
        val feed = file.readText().trimEnd().dropLast(1) + "," + daily.substringAfter('[')
        val first = org.json.JSONArray(daily).getJSONObject(0)
        val id = first.getString("id")
        val baseline = Catalog(app).use { it.count() }
        assertTrue(install(feed))
        assertFalse(install(feed))
        Catalog(app).use { db ->
            assertEquals(baseline + org.json.JSONArray(daily).length(), db.count())
            assertEquals(id, db.arrivals.first())
            assertEquals(id, db.search(first.getString("fa"), first.getString("lang")).first().id)
            assertEquals(first.getString("lang"), db.sources(id).single().lang)
        }
        for (bad in listOf(feed.replace("streams2.sofast.tv","evil.example"),
                feed.replace("streams2.sofast.tv/","streams2.sofast.tv/../"),feed.dropLast(3))) {
            assertTrue(runCatching { install(bad) }.isFailure)
            Catalog(app).use { assertNotNull(it.channel(id)) }
        }
        assertTrue(install(file.readText()))
        Catalog(app).use { assertNull(it.channel(id)) }
        list.reset()
    }

    @Test fun packsAreSelectiveAtomicAndReversible() {
        list.reset()
        val root = org.json.JSONObject(File(file.parentFile,"packs23.json").readText())
        val hashes = org.json.JSONObject()
        val payloads = ChannelPacks.keys.associateWith { key ->
            val data = root.getJSONArray(key).toString().toByteArray()
            hashes.put(key,java.security.MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) })
            data
        }
        val edition = org.json.JSONObject().put("version",1).put("base",org.json.JSONArray(file.readText())).put("packs",hashes)
        val requested=mutableSetOf<String>()
        fun apply(keys:Set<String>,bad:Boolean=false) = list.installEdition(edition.toString().byteInputStream(),keys,{false}) {
            requested.add(it)
            if (bad) byteArrayOf(1,2) else payloads.getValue(it)
        }
        val baseline = Catalog(app).use { it.count() }
        list.select(setOf("world"))
        assertTrue(apply(list.selected()))
        assertEquals(setOf("world"),requested)
        assertTrue(runCatching { apply(setOf("america"),true) }.isFailure)
        Catalog(app).use { assertEquals(baseline+root.getJSONArray("world").length(),it.count()) }
        assertTrue(apply(ChannelPacks.keys.toSet()))
        Catalog(app).use { assertEquals(baseline+ChannelPacks.keys.sumOf { key -> root.getJSONArray(key).length() },it.count()) }
        assertTrue(apply(emptySet()))
        Catalog(app).use { assertEquals(baseline,it.count()) }
        list.reset()
        assertTrue(list.selected().isEmpty())
    }

    @Test fun rejectedInputKeepsThePreviousCatalog() {
        list.reset()
        assertTrue(install("[$extra]"))
        for (bad in listOf("[]","[$extra,$extra]", " ".repeat(65537),
            "[$extra]".replace("ib.abntv.live","127.0.0.1"),
            "[$extra]".replace("gemtest.m3u8","gemtest.m3u8?token=x"),
            "[$extra]".replace("GEMTest.tr","TRTWorld.tr"),
            "[$extra]".replace("جم آزمایش","bad\\u202e"))) {
            assertTrue(bad.take(100),runCatching { install(bad) }.isFailure)
        }
        assertTrue(runCatching { list.install(file.readBytes().inputStream()) { true } }.isFailure)
        Catalog(app).use { assertNotNull(it.channel("GEMTest.tr")) }
        list.reset()
    }
}
