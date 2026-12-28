package ir.kashi.live

import android.app.Activity
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-mdpi")
class ImportPanelTest {
    @Test fun remoteCanToggleAlternativesAndBusyPanelDisablesTheControl() {
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        val panel = ImportPanel(TvUi(activity), {}, {}, {}, {})
        activity.setContentView(panel.view)
        val store = Playlist(activity)
        val buttons = ArrayList<View>()
        panel.view.findViewsWithText(buttons, "منبع جایگزین", View.FIND_VIEWS_WITH_TEXT)
        val button = buttons.single()
        assertFalse(store.alternativesEnabled)
        fun press() {
            assertTrue(button.requestFocus())
            for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
                button.dispatchKeyEvent(KeyEvent(action, KeyEvent.KEYCODE_DPAD_CENTER))
            }
            shadowOf(Looper.getMainLooper()).idle()
        }
        press()
        assertTrue(store.alternativesEnabled)
        assertTrue(button.isSelected)
        panel.display(true, false, true, "")
        assertFalse(button.isFocusable)
        assertFalse(button.isEnabled)
        panel.display(true, false, false, "")
        press()
        assertFalse(store.alternativesEnabled)
        assertFalse(button.isSelected)
        controller.pause().stop().destroy()
    }
}
