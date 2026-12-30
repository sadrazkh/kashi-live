package ir.kashi.live

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.net.URI

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupSourcesTest {
    private val app get() = RuntimeEnvironment.getApplication()

    @Test fun bundledAlternatesPreservePrimaryLanguageEditionAndLimit() {
        Catalog(app).use { db ->
            val persian = db.search("","fas",db.count())
            assertEquals(259,persian.size)
            assertEquals(persian.drop(256).map { it.id },db.search("","fas",256,256).map { it.id })
            assertEquals(db.count(), db.guideKeys().distinct().size)
            var withAlternate = 0
            var added = 0
            var changed = 0
            for (c in persian) {
                val before = db.primarySources(c.id)
                val after = db.sources(c.id)
                assertEquals(before,after.take(before.size))
                if (after.groupBy { it.feed to it.lang }.values.any { it.size > 1 }) withAlternate++
                if (after == before) continue
                changed++
                added += after.size - before.size
                assertTrue(after.size <= 5)
                val hosts = before.map { URI(it.url).host }.toMutableSet()
                for (s in after.drop(before.size)) {
                    assertTrue(before.any { it.feed == s.feed && it.lang == s.lang })
                    assertTrue(s.url.startsWith("https://") && s.url.endsWith(".m3u8"))
                    assertTrue(hosts.add(URI(s.url).host))
                }
            }
            assertEquals(74,changed)
            assertEquals(162,added)
            assertEquals(111,withAlternate)
            assertEquals(2,db.sources("SimayeAzadi.uk").size)
            assertEquals(4,db.sources("IranInternational.uk").size)
            assertEquals(listOf("live.presstv.ir","ip2stream.iranpress.com"),
                db.sources("IranPress.ir").map { URI(it.url).host })
            assertEquals(4,db.sources("IRIB1.ir").size)
            assertTrue(db.sources("HabibTV.ir").all { it.lang == "ara" })
            assertEquals(2,db.sources("MohabatTV.us").size)
        }
    }

    @Test fun removedOrReassignedAnchorDoesNotReceiveBackups() {
        val anchor = Source("https://a.example/main.m3u8","SD","fas","")
        val rows = (1..7).joinToString("\n") {
            "Test\t" + anchor.url + "\tSD\tfas\t720p\thttps://b$it.example/stream.m3u8"
        }
        val table = BackupSources((rows+"\n"+rows).reader().buffered())
        assertEquals(5,table.append("Test",listOf(anchor)).size)
        for (item in listOf(anchor.copy(url="https://other.example/a.m3u8"),
                anchor.copy(lang="eng"),anchor.copy(feed="US"))) {
            assertEquals(listOf(item),table.append("Test",listOf(item)))
        }
        assertTrue(table.append("Test",emptyList()).isEmpty())
        assertEquals(listOf(anchor),table.append("Wrong",listOf(anchor)))
    }
}
