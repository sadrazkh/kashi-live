package ir.kashi.live

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class BroadcasterGuideTest {
    @Test fun invalidOrCancelledPageCannotReplaceGuide() {
        for (page in listOf("", "Not a schedule", "x".repeat(500000))) {
            assertTrue(runCatching { BroadcasterGuide.parse(page.byteInputStream()){false} }.isFailure)
        }
        assertTrue(runCatching { BroadcasterGuide.parse("".byteInputStream()){true} }.isFailure)
    }

    @Test fun replaySchedule() {
        val path = System.getenv("KASHI_INTL_EXPORT")
        org.junit.Assume.assumeTrue(!path.isNullOrEmpty())
        val xml = java.io.File(requireNotNull(path)).inputStream().use { BroadcasterGuide.parse(it){false} }
        val guide = Guide(RuntimeEnvironment.getApplication(),"ii")
        val now = Instant.parse("2026-12-27T06:00:00Z").toEpochMilli()
        val count = guide.replace(xml,now)
        println("Broadcaster schedule replay $count")
        assertTrue(count > 5)
        assertTrue(guide.schedule("IranInternational.uk",now).first().start <= now)
    }
}
