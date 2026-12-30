package ir.kashi.live

import android.app.Activity
import android.os.Looper
import android.view.SurfaceView
import android.widget.FrameLayout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@LooperMode(LooperMode.Mode.PAUSED)
class EngineTest {
    @Test fun realMedia3EngineCanInitializeAndReleaseWithoutANetworkSource() {
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        val surface = SurfaceView(activity)
        activity.setContentView(FrameLayout(activity).apply { addView(surface) })
        var status = ""
        var playing = false
        val engine = Playback(activity, surface, { status = it }, { playing = it })
        try {
            var last: String? = null
            engine.onResolution { last = it }
            assertEquals("",last)
            assertEquals("",engine.resolution)
            for (preset in listOf(VideoLimit.AUTO,VideoLimit.SAVE,VideoLimit.SD,VideoLimit.HD,VideoLimit.FULL,VideoLimit(2160))) engine.quality(preset)
            engine.start("نمونه", emptyList())
            assertFalse(playing)
            assertTrue(status.contains("منبع"))
            assertTrue(engine.options(false).isEmpty())
            assertTrue(engine.options(true).isEmpty())
            engine.retry()
            assertFalse(playing)
        } finally {
            engine.close()
            engine.close()
            shadowOf(Looper.getMainLooper()).idle()
            assertFalse(surface.keepScreenOn)
            controller.pause().stop().destroy()
        }
    }
}
