package ir.kashi.live

import android.os.Bundle
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager.LayoutParams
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
        Library(org.robolectric.RuntimeEnvironment.getApplication()).apply { auto = false; logos = false }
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

    @Test fun settingsTitleShowsIsolatedLiveVersion() {
        val settings = SettingsPanel(TvUi(activity),Library(activity),"",{}, {})
        val version = activity.getString(R.string.live_version)
        assertTrue(version.isNotBlank())
        val labels = settings.view.walk().filterIsInstance<TextView>().map { it.text.toString() }.toList()
        assertTrue("نسخهٔ \u2066$version\u2069" in labels)
    }

    @Config(sdk = [28,30,34], qualifiers = "w960dp-h540dp-large-land-television-xhdpi")
    @Test fun tvWindowSuppressesAutomaticImeAndDownSelectsFirstStation() {
        fun checkBrowse() {
            val mode = activity.window.attributes.softInputMode
            assertEquals(LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN,mode and LayoutParams.SOFT_INPUT_MASK_STATE)
            assertEquals(LayoutParams.SOFT_INPUT_ADJUST_PAN,mode and LayoutParams.SOFT_INPUT_MASK_ADJUST)
            assertFalse(editor().showSoftInputOnFocus)
            // Page count is available before the worker has bound the first tile.
            fun firstTile() = views().firstOrNull { it.contentDescription?.startsWith("ایران اینترنشنال") == true }
            waitFor { firstTile()!=null }
            assertTrue(editor().requestFocus())
            key(KeyEvent.KEYCODE_DPAD_DOWN)
            assertSame(firstTile(),activity.window.decorView.findFocus())
        }
        checkBrowse()
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        waitFor { started==1 }
        key(KeyEvent.KEYCODE_BACK)
        waitFor { closed==1 }
        checkBrowse()
        controller.pause().stop().restart().start().resume().visible()
        checkBrowse()
    }

    @Test fun personalChannelSurvivesFavoritesAndOffersLiveScheduleWithoutRestart() {
        button("تنظیمات").click()
        button("فهرست و جدول پخش").click()
        assertNull(text("جایگزینی فهرست"))
        fun import(kind: FileKind, data: String) {
            val uri = android.net.Uri.parse("content://example.org/fixture/" + kind.code)
            shadowOf(activity.contentResolver).registerInputStream(uri, data.byteInputStream())
            org.robolectric.util.ReflectionHelpers.callInstanceMethod<Unit>(
                activity,"onActivityResult",
                org.robolectric.util.ReflectionHelpers.ClassParameter.from(Int::class.javaPrimitiveType,kind.code),
                org.robolectric.util.ReflectionHelpers.ClassParameter.from(Int::class.javaPrimitiveType,android.app.Activity.RESULT_OK),
                org.robolectric.util.ReflectionHelpers.ClassParameter.from(android.content.Intent::class.java,android.content.Intent().setData(uri)))
        }
        import(FileKind.PLAYLIST, """#EXTM3U
#EXTINF:-1 tvg-id="BoxSpecial.ir" group-title="خبری",شبکه شخصی
https://example.org/test.m3u8""")
        waitFor { text("۱ شبکه به «فهرست من» وارد شد.") != null }
        assertTrue(button("افزودن فایل M3U").isFocusable)
        assertTrue(button("جایگزینی فهرست").isFocusable)
        import(FileKind.PLAYLIST, """#EXTM3U
https://example.org/test.m3u8
#EXTINF:-1,Second
https://example.org/second.m3u8
#EXTINF:-1,Third
https://example.org/third.mpd""")
        waitFor { text("۲ شبکه به «فهرست من» وارد شد.") != null }
        val fmt = java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss",java.util.Locale.US)
            .withZone(java.time.ZoneOffset.UTC)
        val now = java.time.Instant.now()
        import(FileKind.GUIDE, """<tv><programme channel="BoxSpecial.ir"
            start="${fmt.format(now.minusSeconds(600))}" stop="${fmt.format(now.plusSeconds(3600))}">
            <title>خبر آزمایشی</title></programme></tv>""")
        waitFor { text("۱ برنامه ذخیره شد.") != null }
        key(KeyEvent.KEYCODE_BACK)
        key(KeyEvent.KEYCODE_BACK)
        button("فهرست من").click()
        waitFor { text("شبکه شخصی") != null && text("Second") != null }
        views().first { it.contentDescription?.startsWith("شبکه شخصی") == true }.click()
        waitFor { started == 1 }
        key(KeyEvent.KEYCODE_INFO)
        waitFor { views().filterIsInstance<TextView>().any { it.text.startsWith("اکنون") && it.text.contains("خبر آزمایشی") } }
        key(KeyEvent.KEYCODE_BACK)
        assertEquals(0,closed)
        views().first { it.contentDescription == "نمایش کنترل پخش" }.click()
        button("جدول پخش").click()
        waitFor { views().filterIsInstance<TextView>().any { it.text.contains("خبر آزمایشی") } }
        button("بستن").click()
        views().first { it.contentDescription == "نمایش کنترل پخش" }.click()
        button("☆  افزودن به علاقه‌ها").click()
        button("فهرست").click()
        button("علاقه‌مندی‌ها").click()
        waitFor { text("شبکه شخصی") != null && button("علاقه‌مندی‌ها").isSelected }
        assertEquals(1, started)
        assertEquals(1, closed)
    }

    @Test fun guideWithKashiInputReminderAndLiveReturn() {
        val format = java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss", java.util.Locale.US)
            .withZone(java.time.ZoneOffset.UTC)
        val now = java.time.Instant.now()
        val first = format.format(now.minusSeconds(600))
        val next = format.format(now.plusSeconds(1200))
        val end = format.format(now.plusSeconds(2400))
        val xml = """<tv>
            <programme channel="IranInternational.uk" start="$first" stop="$next"><title>گزارش روز</title></programme>
            <programme channel="IranInternational.uk" start="$next" stop="$end"><title>خبر تازه</title></programme>
        </tv>"""
        assertEquals(2,Guide(activity).replace(xml.byteInputStream()))
        button("همهٔ شبکه‌ها").click()
        waitFor { views().any { it.contentDescription?.contains("خبر تازه") == true } }
        button("الان چی پخش می‌شه؟").click()
        waitFor { editor().hasFocus() }
        send("خبر")
        waitFor { views().any { it.contentDescription?.startsWith("یادآوری ") == true } }
        views().first { it.contentDescription?.startsWith("یادآوری ") == true }.click()
        assertEquals(1,activity.getSharedPreferences("reminders",0).all.size)
        views().first { it.contentDescription?.startsWith("لغو یادآوری ") == true }.click()
        assertEquals(0,activity.getSharedPreferences("reminders",0).all.size)
        assertEquals(0,started)
        button("پاک کردن").click()
        waitFor { views().any { it.contentDescription?.contains("گزارش روز") == true } }
        views().first { it.contentDescription?.contains("گزارش روز") == true }.click()
        waitFor { started == 1 }
        key(KeyEvent.KEYCODE_BACK)
        waitFor { text("جدول پخش") != null && views().any { it.contentDescription?.contains("گزارش روز") == true } }
        key(KeyEvent.KEYCODE_BACK)
        waitFor { text("الان چی پخش می‌شه؟") != null && text("صفحهٔ ۱") != null }
        assertEquals(1,closed)
    }

    @Test fun toggleAutomaticDownloads() {
        button("تنظیمات").click()
        button("دریافت خودکار خاموش است").click()
        assertTrue(Library(activity).auto)
        button("دریافت خودکار روشن است").click()
        assertFalse(Library(activity).auto)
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

    @Test fun suggestionsChangeAsYouTypeAndStartTheMatchingChannel() {
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        for (letter in "نسیم") button(letter.toString()).click()
        waitFor { views().any { it.contentDescription?.let { d -> d.startsWith("پخش ") && d.contains("نسیم") } == true } }
        val old = views().first { it.contentDescription?.startsWith("پخش ") == true }
        button("پاک کردن").click()
        assertFalse(old.isShown)
        for (letter in "ورزش") button(letter.toString()).click()
        waitFor { views().any { it.contentDescription?.let { d -> d.startsWith("پخش ") && d.contains("ورزش") } == true } }
        views().first { it.contentDescription?.let { d -> d.startsWith("پخش ") && d.contains("ورزش") } == true }.click()
        waitFor { started == 1 }
        key(KeyEvent.KEYCODE_BACK)
        assertEquals("ورزش", editor().text.toString())
        assertTrue(activity.window.decorView.findFocus()?.contentDescription?.contains("ورزش") == true)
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
        button("دسته‌های بیشتر").click()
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

    @Test fun organizeFavoritesWithRemoteAndReadPersistedGroup() {
        for (i in 0..1) {
            views().filter { it.contentDescription?.contains("، ") == true && it.isClickable }.elementAt(i).click()
            waitFor { started == i+1 }
            views().first { it.contentDescription == "نمایش کنترل پخش" }.click()
            button("☆  افزودن به علاقه‌ها").click()
            button("فهرست").click()
        }
        val order = Library(activity).favorites
        assertEquals(2,order.size)
        button("علاقه‌مندی‌ها").click()
        waitFor { text("چیدمان") != null }
        button("چیدمان").click()
        activity.window.decorView.findFocus()!!.click()
        button("یک ردیف پایین‌تر").click()
        assertEquals(order.reversed(),Library(activity).favorites)
        button("گروه ۱").click()
        assertEquals(listOf(order.first()), Library(activity).members(1))
        waitFor { text("همهٔ علاقه‌ها") != null }
        button("همهٔ علاقه‌ها").click()
        waitFor { text("گروه ۱") != null && text("بی‌بی‌سی فارسی") != null }
        assertNull(text("ایران اینترنشنال"))
        assertEquals(2,started)
    }

    @Test fun liveShortcutAndPhoneFindOnlyCurrentTitles() {
        val clock = java.time.Instant.now()
        val stamp = java.time.format.DateTimeFormatter.ofPattern("yyyyMMddHHmmss",java.util.Locale.US)
            .withZone(java.time.ZoneOffset.UTC)
        val first = stamp.format(clock.minusSeconds(90))
        val next = stamp.format(clock.plusSeconds(900))
        val end = stamp.format(clock.plusSeconds(1800))
        val xml = """<tv>
          <programme channel="IRIB3.ir" start="$first" stop="$next"><title>فوتبال استقلال</title></programme>
          <programme channel="IRIB2.ir" start="$next" stop="$end"><title>فوتبال آینده</title></programme>
        </tv>"""
        assertEquals(2,Guide(activity).replace(xml.byteInputStream()))
        button("ورزش الان").click()
        waitFor { views().any { it.contentDescription?.contains("فوتبال استقلال") == true } }
        assertNull(text("شبکه دو"))
        send("فوتبال الان")
        // Press OK before the debounce expires. The highlighted station still matches.
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        waitFor { started == 1 }
        key(KeyEvent.KEYCODE_BACK)
        waitFor { closed == 1 }
    }

    @Test fun pendingClickMustNeverPlayAReplacementStation() {
        send("shabake se")
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        waitFor { text("شبکه سه") != null && text("ایران اینترنشنال") == null }
        assertEquals(0, started)
    }

    @Test fun numberAndLastChannelReuseEngine() {
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        waitFor { started == 1 }
        key(KeyEvent.KEYCODE_3)
        key(KeyEvent.KEYCODE_DPAD_CENTER)
        waitFor { started == 2 }
        key(KeyEvent.KEYCODE_LAST_CHANNEL)
        waitFor { started == 3 }
        assertEquals(0,closed)
        key(KeyEvent.KEYCODE_BACK)
        waitFor { closed == 1 }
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
