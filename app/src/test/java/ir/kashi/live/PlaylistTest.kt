package ir.kashi.live

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.InterruptedIOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlaylistTest {
    private val playlist get() = Playlist(RuntimeEnvironment.getApplication())
    private val a = "https://tv.example.org/a.m3u8"
    private val b = "https://tv.example.org/b.mpd"
    @Test fun nationalGeographicRequiresExplicitEditionAndKeepsProviderId() {
        playlist.replace(("#EXTM3U\n#EXTINF:-1,National Geographic UK\n$a\n" +
            "#EXTINF:-1,Nat Geo Wild UK HD\n$b\n" +
            "#EXTINF:-1,Nat Geo\nhttps://tv.example.org/c.m3u8\n" +
            "#EXTINF:-1 tvg-id=\"original\",Nat Geo UK\nhttps://tv.example.org/d.m3u8").byteInputStream())
        val hits = playlist.search("نشنال جئوگرافیک",10,0)
        assertEquals(4,hits.size)
        assertEquals(listOf("NationalGeographic.uk","NationalGeographicWild.uk",null,"original"),
            hits.map { playlist.guideId(it.id) })
        assertEquals(hits[1].id,playlist.search("national geographic wild",10,0).single().id)
    }

    private val list = """
        #EXTM3U
        #EXTINF:-1 tvg-id="One.ir" group-title="ورزش، خبر, Live",شبكه ٣
        $a
        #EXTINF:-1 tvg-name="Second",
        #EXTGRP:News
        $b
        #EXTINF:-1,Duplicate
        $a
    """.trimIndent()

    @Before fun clear() = playlist.clear()

    @Test fun remoteRowsRefreshWithoutRemovingLocalImports() {
        val address="https://example.org/live.m3u"
        val p=playlist
        p.replace(a.byteInputStream())
        assertEquals(1,p.importOnline("$a\n$b".byteInputStream(),address,""){false})
        assertEquals(address,p.online())
        assertEquals(2,p.search("",10,0).size)
        assertTrue(runCatching { p.importOnline("invalid".byteInputStream(),address,address){false} }.isFailure)
        assertTrue(runCatching { p.importOnline(b.byteInputStream(),address,address){true} }.isFailure)
        assertEquals(2,p.search("",10,0).size)
        val other="https://tv.example.org/c.m3u8"
        p.importOnline(other.byteInputStream(),address,address){false}
        assertEquals(listOf(a,other),p.search("",10,0).map { p.sources(it.id).single().url })
        p.importOnline("".byteInputStream(),"",address){false}
        assertEquals("",p.online())
        assertEquals(1,p.search("",10,0).size)
        assertTrue(runCatching { p.importOnline(b.byteInputStream(),address,address){false} }.isFailure)
    }

    @Test fun onlineListsRejectPrivateAddressesAndTokens() {
        val url="https://example.org/free.m3u"
        assertEquals(url,OnlineList.canonical(url))
        for(bad in listOf("http://example.org/free.m3u","https://127.0.0.1/free.m3u",
            "https://box.local/x.m3u","https://example.org/../x.m3u",url+"?token=x",url+"#secret",
            "https://user@example.org/live.m3u")) {
            assertTrue(bad,runCatching { OnlineList.canonical(bad) }.isFailure)
        }
    }

    @Test fun alternativesRequireOptInExactGuideAndAnUnambiguousCatalogEdition() {
        val store = playlist
        val main = Source(a, "Main", "fa", "HD")
        val original = listOf(main)
        val extra = "https://tv.example.org/fit.M3U8"
        store.replace("""
            #EXTM3U
            #EXTINF:-1 tvg-id="gemfit.tr",GEMFit.tr
            https://tv.example.org/other.m3u8
            #EXTINF:-1,GEMFit.tr
            https://tv.example.org/name.m3u8
            #EXTINF:-1 tvg-id="GEMFit.tr",Duplicate
            $a
            #EXTINF:-1 tvg-id="GEMFit.tr",DASH
            $b
            #EXTINF:-1 tvg-id="GEMFit.tr",Different title
            $extra
        """.trimIndent().byteInputStream())
        assertFalse(store.alternativesEnabled)
        assertEquals(original, store.alternatives("GEMFit.tr", original))
        playlist.alternativesEnabled = true
        assertEquals(original + Source(b,"Main","fa","") + Source(extra, "Main", "fa", ""), store.alternatives("GEMFit.tr", original))
        assertEquals(original, store.alternatives("", original))
        assertEquals(original, store.alternatives("GEMFit", original))
        assertTrue(store.alternatives("GEMFit.tr", emptyList()).isEmpty())
        for (other in listOf(main.copy(feed = "West"), main.copy(lang = "en"))) {
            val editions = original + other
            assertEquals(editions, store.alternatives("GEMFit.tr", editions))
        }
        store.alternativesEnabled = false
        assertEquals(original, store.alternatives("GEMFit.tr", original))
    }

    @Test fun gemAliasSuggestionsKeepTheEditionAndRequireApproval() {
        val store=playlist
        store.replace("""
            #EXTINF:-1,GEM Fitness HD
            https://tv.example.org/fit.m3u8
            #EXTINF:-1,جم آشپزی
            https://tv.example.org/food.m3u8
            #EXTINF:-1,جم فود دو
            https://tv.example.org/food2.m3u8
            #EXTINF:-1,GEM Food 3
            https://tv.example.org/wrong.m3u8
        """.trimIndent().byteInputStream())
        val channels=Catalog(RuntimeEnvironment.getApplication()).use { it.search("","gem",32) }
        val matches=store.suggestions(channels)
        assertEquals(listOf("GEMFit.tr","GEMFood.tr","GEMFood2.tr"), matches.map { it.channel.id })
        assertTrue(store.approved().isEmpty())
    }

    @Test fun personalNameMatchNeedsApprovalAndExpiresOnReplacement() {
        val store=playlist
        val fit=Channel("GEMFit.tr","GEM Fit TV","جم فیت","","","")
        val other=Channel("GEMFood.tr","GEM Food","جم فود","","","")
        val original=listOf(Source(a,"Main","fa",""))
        val url="https://second.example.org/fit.m3u8"
        val data="""
            #EXTINF:-1,GemFit HD
            $url
            #EXTINF:-1,جم‌فیت
            https://third.example.org/fit.m3u8
            #EXTINF:-1,GEM Fit 2
            https://third.example.org/fit2.m3u8
            #EXTINF:-1 tvg-id="GEMFood.tr",GEM Fit
            https://third.example.org/food.m3u8
        """.trimIndent()
        store.replace(data.byteInputStream())
        store.alternativesEnabled=true
        val catalog=Catalog(RuntimeEnvironment.getApplication()).use { it.search("","fas",2048) }
        assertTrue(catalog.any { it.id==other.id })
        val rows=store.suggestions(catalog)
        assertTrue(rows.all { it.channel.id==fit.id })
        assertEquals(listOf("second.example.org","third.example.org"),rows.map { it.host })
        assertEquals(original,store.alternatives(fit.id,original))
        store.approve(rows.take(1))
        assertEquals(listOf(a,url),store.alternatives(fit.id,original).map { it.url })
        store.alternativesEnabled=false
        assertEquals(original,store.alternatives(fit.id,original))
        store.replace(data.byteInputStream())
        assertTrue(store.approved().isEmpty())
    }

    @Test fun alternativesRespectRecoveryLimitAndReadLatestSnapshot() {
        val store = playlist
        val original = listOf(Source(a, "Main", "", ""))
        fun url(i: Int) = "https://tv.example.org/$i.m3u8"
        fun entry(i: Int) = "#EXTINF:-1 tvg-id=\"One.ir\",One\n${url(i)}"
        fun urls() = store.alternatives("One.ir", original).map { it.url }
        store.alternativesEnabled = true
        store.replace(entry(1).byteInputStream())
        assertEquals(listOf(a, url(1)), urls())
        store.merge((2..7).joinToString("\n") { entry(it) }.byteInputStream())
        assertEquals(listOf(a, url(1), url(2), url(3), url(4)), urls())
        store.replace(entry(8).byteInputStream())
        assertEquals(listOf(a, url(8)), urls())
        store.clear()
        assertEquals(listOf(a), urls())
    }

    @Test fun mergeAppendsDistinctLinksAndPreservesExistingNamesGuideIdsAndFavorites() {
        assertEquals(2, playlist.merge(list.byteInputStream()))
        val original = playlist.search("", 10, 0)
        val more = """
            #EXTM3U
            #EXTINF:-1 tvg-id="Other.ir",Renamed
            $a
            #EXTINF:-1 tvg-id="Fit.tr" group-title="جم",جم فیت | GEM Fit
            https://tv.example.org/fit.m3u8
            $b
        """.trimIndent()
        assertEquals(1, playlist.merge(more.byteInputStream()))
        assertEquals(0, playlist.merge(more.byteInputStream()))
        val fit = playlist.search("Gemfit", 10, 0).single()
        assertEquals(original + fit, playlist.search("", 10, 0))
        assertEquals(fit, playlist.search("جم فیت", 10, 0).single())
        assertEquals("One.ir", playlist.guideId(original.first().id))
        assertEquals("Fit.tr", playlist.guideId(fit.id))
        assertEquals(original, playlist.personal(original.map { it.id }, ""))
        assertEquals(1, playlist.replace(b.byteInputStream()))
        assertNull(playlist.channel(fit.id))
        playlist.clear()
        assertFalse(playlist.installed())
    }

    @Test fun rejectedOrCancelledMergeLeavesOriginalIntact() {
        playlist.replace(a.byteInputStream())
        val previous = playlist.search("", 10, 0)
        for (bad in listOf("", "http://box.local/test.m3u8", "$b\n#EXTINF:-1,Incomplete")) {
            assertTrue(runCatching { playlist.merge(bad.byteInputStream()) }.isFailure)
        }
        var ticks = 0
        val error = runCatching { playlist.merge(list.byteInputStream()) { ++ticks >= 8 } }.exceptionOrNull()
        assertTrue(error is InterruptedIOException)
        assertEquals(previous, playlist.search("", 10, 0))
    }

    @Test fun mergedSnapshotCannotExceedTotalLimit() {
        val full = (1..10_000).joinToString("\n") { "https://tv.example.org/$it.mpd" }
        assertEquals(10_000, playlist.replace(full.byteInputStream()))
        assertEquals(0, playlist.merge("https://tv.example.org/1.mpd".byteInputStream()))
        assertTrue(runCatching { playlist.merge(a.byteInputStream()) }.exceptionOrNull() is TooManyChannels)
        val last = playlist.search("",2,9_999).single()
        assertEquals("https://tv.example.org/10000.mpd",playlist.sources(last.id).single().url)
    }

    @Test fun localizedSearchPagingIdsAndSavedOrderSurviveReimport() {
        assertEquals(2, playlist.replace(("\uFEFF" + list.replace("\n", "\r\n")).byteInputStream()))
        assertTrue(playlist.installed())
        val one = playlist.search("شبکه ۳", 1, 0).single()
        val two = playlist.search("", 1, 1).single()
        assertEquals("Second", two.name)
        assertTrue(one.id.startsWith("m3u:"))
        assertEquals("One.ir", playlist.guideId(one.id))
        assertNull(playlist.guideId(two.id))
        assertEquals(one, playlist.channel(one.id))
        assertEquals(one, playlist.search("ورزش", 10, 0).single())
        assertEquals(two, playlist.search("news", 10, 0).single())
        assertEquals(listOf(two, one), playlist.personal(listOf(two.id, "One.ir", one.id), ""))
        assertEquals(listOf(one), playlist.personal(listOf(two.id, one.id), "3"))
        assertEquals(a, playlist.sources(one.id).single().url)
        assertEquals(1, playlist.replace(a.byteInputStream()))
        assertEquals(a, playlist.sources(one.id).single().url)
        assertNull(playlist.channel(two.id))
        playlist.clear()
        assertFalse(playlist.installed())
        assertTrue(playlist.sources(one.id).isEmpty())
    }

    @Test fun onlyPlainPublicHttpsManifestsAreKept() {
        val sample = """
            #EXTM3U
            http://example.org/clear.m3u8
            https://127.0.0.1/hidden.m3u8
            https://[::1]/private.mpd
            https://box.local/inner.m3u8
            https://example.org:8080/a.m3u8
            https://user:pass@example.org/live.mpd
            https://example.org/a.m3u8?token=secret
            https://example.org/%2e%2e/a.m3u8
            https://example.org/live/user/pass/123.m3u8
            https://example.org/a.m3u8|User-Agent=test
            #EXTINF:-1 http-referrer="https://ref.example.org",Requires header
            https://example.org/ref.m3u8
            #EXTINF:-1,Custom
            #EXTVLCOPT:http-user-agent=Player
            https://example.org/custom.m3u8
            $b
        """.trimIndent()
        assertEquals(1, playlist.replace(sample.byteInputStream()))
        val only = playlist.search("", 10, 0).single()
        assertEquals(b, playlist.sources(only.id).single().url)
    }

    @Test fun badFilesAndCancellationKeepTheLastGoodSnapshot() {
        playlist.replace(a.byteInputStream())
        val previous = playlist.search("", 10, 0)
        for (text in listOf("", "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=450000\n$b",
            "$b\n#EXT-X-ENDLIST", "$b\n#EXTINF:-1,Dangling", "$b\n" + "x".repeat(4097),
            "$b\n" + "# comment\n".repeat(40001))) {
            assertTrue(runCatching { playlist.replace(text.byteInputStream()) }.isFailure)
            assertEquals(previous, playlist.search("", 10, 0))
        }
        var ticks = 0
        val error = runCatching { playlist.replace(list.byteInputStream()) { ++ticks >= 6 } }.exceptionOrNull()
        assertTrue(error is InterruptedIOException)
        assertEquals(previous, playlist.search("", 10, 0))
    }
}
