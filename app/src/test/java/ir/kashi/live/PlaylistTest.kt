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
