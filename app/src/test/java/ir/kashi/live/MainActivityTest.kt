package ir.kashi.live

import android.os.Bundle
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.EditText
import android.widget.TextView
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-mdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class MainActivityTest {
    private val controller by lazy { Robolectric.buildActivity(MainActivity::class.java) }
    private val activity get() = controller.get()
    private val looper = shadowOf(Looper.getMainLooper())
    private var started = 0
    private var closed = 0
    private var stopped = false

    private fun View.walk(): Sequence<View> = sequence {
        if (visibility == View.VISIBLE) {
            yield(this@walk)
            if (this@walk is ViewGroup) for (i in 0 until childCount) yieldAll(getChildAt(i).walk())
        }
    }
    private fun views() = activity.window.decorView.walk()
    private fun text(value: String) = views().filterIsInstance<TextView>().firstOrNull { it.text.toString() == value }
    private fun button(value: String) = checkNotNull(text(value)) { value }
    private fun editor() = views().filterIsInstance<EditText>().single()
    private fun waitFor(check: () -> Boolean) {
        repeat(400) {
            looper.idleFor(20,TimeUnit.MILLISECONDS)
            if (check()) return
            Thread.sleep(5)
        }
        error("Timed out. Visible labels: " + views().filterIsInstance<TextView>().map { it.text }.toList())
    }
    private fun View.click() {
        assertTrue(performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, null))
    }
    private fun send(text: String) {
        val field = editor()
        assertTrue(field.hasFocus())
        assertTrue(field.createAccessibilityNodeInfo().isEditable)
        val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) }
        assertTrue(field.performAccessibilityAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args))
        assertEquals(text,field.text.toString())
    }
    private fun key(code: Int) {
        activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN,code))
        activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_UP,code))
        looper.idle()
    }

    @Before fun setup() {
        controller.setup()
        activity.prepareScreen = { screen ->
            screen.engineFactory = { _, status, playing ->
                object : LiveEngine {
                    override var activeSource: Source? = null
                    override fun start(name:String, sources:List<Source>) {
                        activeSource = sources.first()
                        assertTrue(activeSource!!.url.startsWith("https://"))
                        started++
                        playing(true)
                        status("")
                    }
                    override fun toggle() = Unit
                    override fun retry() = Unit
                    override fun close() { closed++ }
                }
            }
        }
        waitFor { text("صفحهٔ ۱") != null }
    }

    @After fun teardown() {
        if (!stopped) controller.pause().stop()
        controller.destroy()
    }

    @Test fun phoneInputToPlaybackAndBackRestoresTheSelectedCard() {
        send("wrong query")
        send("ایران اینترنشنال")
        waitFor { text("نتایج جست‌وجو") != null && views().any { it.contentDescription?.startsWith("ایران اینترنشنال") == true } }
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        assertTrue("Focus: ${activity.window.decorView.findFocus()}",activity.window.decorView.findFocus()?.contentDescription?.startsWith("ایران اینترنشنال") == true)
        activity.window.decorView.findFocus()!!.click()
        waitFor { started == 1 }
        views().first { it.contentDescription == "نمایش کنترل پخش" }.click()
        button("☆  افزودن به علاقه‌ها").click()
        button("فهرست").click()
        assertEquals(1,closed)
        assertEquals("ایران اینترنشنال",editor().text.toString())
        assertTrue(activity.window.decorView.findFocus()?.contentDescription?.contains("علاقه‌مندی") == true)
        button("پاک کردن").click()
        button("علاقه‌مندی‌ها").click()
        waitFor { text("ایران اینترنشنال") != null && text("صفحهٔ ۱") != null }
        assertEquals(listOf("IranInternational.uk"),Library(activity).recent)
        assertEquals(listOf("IranInternational.uk"),Library(activity).favorites)
    }

    @Test fun keyboardCanSearchAndNavigatePagesWithNoIme() {
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        assertNotNull(text("دیدن نتایج"))
        for (letter in "نسیم") button(letter.toString()).click()
        assertEquals("نسیم",editor().text.toString())
        button("دیدن نتایج").click()
        waitFor { activity.window.decorView.findFocus()?.contentDescription?.contains("نسیم") == true }
        button("پاک کردن").click()
        waitFor { button("صفحهٔ بعد").isEnabled }
        button("صفحهٔ بعد").click()
        waitFor { text("صفحهٔ ۲") != null }
        button("صفحهٔ قبل").click()
        waitFor { text("صفحهٔ ۱") != null }
        button("ورزشی").click()
        waitFor { button("ورزشی").isSelected }
    }

    @Test fun homeOrInterruptionClosesTheOnlyPlayer() {
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        waitFor { started == 1 }
        controller.pause().stop()
        stopped = true
        assertEquals(1, closed)
    }

    @Test fun browseWithoutStoppingVideoThenSwitchToNextPage() {
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        waitFor { started == 1 }
        views().first { it.contentDescription == "نمایش کنترل پخش" }.click()
        button("مرور شبکه‌ها").click()
        button("بعد").click()
        waitFor { text("صفحهٔ ۲") != null }
        assertEquals(1, started)
        assertEquals(0, closed)
        button("شبکه نسیم").click()
        waitFor { started == 2 }
        key(KeyEvent.KEYCODE_MENU)
        assertNotNull(text("بستن"))
        key(KeyEvent.KEYCODE_BACK)
        assertEquals(0,closed)
        key(KeyEvent.KEYCODE_BACK)
        assertEquals(1,closed)
    }

    @Test fun countryPickerAcceptsKashiTextAndReturnsToSearch() {
        button("کشورها").click()
        send("United Kingdom")
        button("بریتانیا").click()
        waitFor { text("بریتانیا") != null && text("ایران اینترنشنال") != null }
        assertTrue(button("کشورها").isSelected)
        key(KeyEvent.KEYCODE_BACK)
        waitFor { !button("کشورها").isSelected }
        button("کشورها").click()
        waitFor { editor().hasFocus() && editor().isLaidOut }
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        waitFor { text("دیدن نتایج") != null }
        for (letter in "آلمان") button(letter.toString()).click()
        button("دیدن نتایج").click()
        val tile = activity.window.decorView.findFocus() as TextView
        assertFalse(tile is EditText)
        assertEquals("آلمان", tile.text.toString())
        tile.click()
        waitFor { text("کشورها")?.isSelected == true }
        assertNotNull(text("آلمان"))
    }

    @Test fun localPrivacySettingsSupportDisablingHistoryAndConfirmedClearing() {
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        waitFor { started == 1 }
        key(KeyEvent.KEYCODE_BACK)
        button("تنظیمات").click()
        button("ثبت سابقه روشن است").click()
        assertFalse(Library(activity).remember)
        button("پاک کردن سابقه").click()
        assertEquals(1,Library(activity).recent.size)
        key(KeyEvent.KEYCODE_BACK)
        assertEquals(1,Library(activity).recent.size)
        button("پاک کردن سابقه").click()
        button("تأیید حذف سابقه").click()
        assertTrue(Library(activity).recent.isEmpty())
        button("بازگشت").click()
        assertNotNull(text("همهٔ شبکه‌ها"))
    }

    @Test fun nextChannelCrossesPageWithoutCreatingAnotherSession() {
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        waitFor { started == 1 }
        for (n in 2..9) {
            key(KeyEvent.KEYCODE_DPAD_UP)
            waitFor { started == n }
        }
        assertEquals(0,closed)
        key(KeyEvent.KEYCODE_BACK)
        waitFor { text("صفحهٔ ۲") != null }
        assertTrue(activity.window.decorView.findFocus()?.contentDescription?.contains("نسیم") == true)
        assertEquals(1,closed)
    }
}
