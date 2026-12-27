package ir.kashi.live

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Looper
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@LooperMode(LooperMode.Mode.PAUSED)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LogoTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private fun png(): ByteArray {
        val logo = Bitmap.createBitmap(512, 256, Bitmap.Config.ARGB_8888)
        logo.eraseColor(Color.BLUE)
        return ByteArrayOutputStream().apply {
            check(logo.compress(Bitmap.CompressFormat.PNG, 100, this))
        }.toByteArray()
    }

    @Test fun everyBundledLogoHasAnAllowedOriginAndRepliesAreBounded() {
        val cache = LogoCache(context) { fail("No network"); null }
        val rows = context.assets.open("logos.tsv").bufferedReader().use { it.readLines() }
        assertTrue(rows.size > 4000)
        for (row in rows) {
            assertNotNull(row, cache.address(row.substringBefore('\t')))
        }
        assertNull(cache.address("not-in-catalog"))
        for (bad in listOf("http://example.org", "i1234567?x", "wfoo/../evil", "j//evil", "w%2f")) {
            assertNull(LogoIndex.url(bad))
        }
        assertNull(LogoCache.readLimited(ByteArray(131073).inputStream()))
        assertEquals(131072, LogoCache.readLimited(ByteArray(131072).inputStream())?.size)
    }

    @Test fun regionalNoticeIsNotDisplayedAsChannelArtwork() {
        assertTrue(LogoCache.regionNotice("Content not available in your country", 34641))
        assertTrue(LogoCache.regionNotice(null, 34641))
        assertFalse(LogoCache.regionNotice("OK", 34641))
        assertFalse(LogoCache.regionNotice("", 12971))
    }

    @Test fun pngIsDownsampledAndReusedByANewLoader() {
        val cache = LogoCache(context) { png() }
        val id = "BBCPersian.uk"
        val first = checkNotNull(cache.load(id))
        assertTrue(first.width in 1..128)
        val reopened = LogoCache(context) { fail("Should reuse the cache"); null }
        assertEquals(first.width, reopened.load(id)?.width)
    }

    @Test fun disabledAndPausedBindingsRemainLocalAndStaleFetchCannotReplaceNewBadge() {
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val image = ImageView(controller.get())
        val badge = TextView(controller.get())
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val count = AtomicInteger()
        val data = png()
        val loader = LogoLoader(context, LogoCache(context) {
            count.incrementAndGet()
            started.countDown()
            runCatching { release.await(2, TimeUnit.SECONDS) }
            data
        })
        try {
            loader.bind("IranInternational.uk", image, badge)
            assertEquals(View.GONE, image.visibility)
            loader.pause()
            loader.enabled = true
            assertEquals(0, count.get())
            loader.resume()
            assertTrue(started.await(3, TimeUnit.SECONDS))
            loader.bind("unknown", image, badge)
            release.countDown()
            loader.enabled = false
            shadowOf(Looper.getMainLooper()).idle()
            assertEquals(View.VISIBLE, badge.visibility)
            assertNull(image.drawable)
            loader.unbind(image)
        } finally {
            release.countDown()
            loader.close()
            controller.pause().stop().destroy()
        }
    }
}
