package ir.kashi.live

import android.app.Activity
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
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
@Config(sdk = [35], qualifiers = "land-xhdpi")
@LooperMode(LooperMode.Mode.PAUSED)
class PlayerScreenTest {
    private class Fake(
        val status: (String) -> Unit,
        val playing: (Boolean) -> Unit
    ) : LiveEngine {
        override var activeSource: Source? = null
        override var positionMs = 0L
        override val moving get() = true
        var starts = 0
        var toggles = 0
        var retries = 0
        var closes = 0
        override var heights=listOf(360,720)
        override var resolution="1280×720"
        override val videoInfo="25 fps  ·  H.264"
        var notifySize:(String)->Unit={}
        override fun onResolution(receive:(String)->Unit) { notifySize=receive }
        var quality = VideoLimit.AUTO
        var audioChoice = 0
        var emit: (String) -> Unit = {}

        override fun quality(value: VideoLimit) { quality = value }
        override fun options(captions: Boolean): List<StreamOption> = if (captions) emptyList() else
            (0 until 7).map { n -> StreamOption("audio-$n", audioChoice == n) { audioChoice = n } }
        override fun onCaption(receive: (String) -> Unit) { emit = receive }

        override fun start(name: String, sources: List<Source>) {
            starts++
            activeSource = sources.firstOrNull()
            playing(true)
            status("در حال اتصال")
        }

        fun firstFrame() {
            playing(true)
            status("")
        }

        override fun retry() { retries++ }
        override fun toggle() { toggles++ }
        override fun close() { closes++ }
    }

    private val channel = Channel("Demo.tv", "Demo", "نمونه", "IR", "fas", "general")
    private val feeds = (1..7).map { Source("https://example.org/$it.m3u8", "HD", "fas", "720p") }
    private val moves = mutableListOf<Int>()
    private val watched = mutableListOf<Channel>()
    private lateinit var screen: PlayerScreen
    private lateinit var fake: Fake
    private var saved = false
    private var exits = 0

    @Before fun setup() {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        screen = PlayerScreen(TvUi(activity), { exits++ }, { moves.add(it) },
            { saved }, { saved = !saved; saved }, { watched.add(it) })
        screen.engineFactory = { _, status, playing -> Fake(status, playing).also { fake = it } }
        activity.setContentView(screen.view)
        screen.show(channel, feeds)
        shadowOf(Looper.getMainLooper()).idle()
    }

    @After fun cleanup() = screen.close()

    private fun key(code: Int) {
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            assertTrue(screen.key(KeyEvent(action, code)))
        }
    }

    private fun find(v: View, text: String): View? {
        if (v.visibility != View.VISIBLE) return null
        if (v.contentDescription == text || v is TextView && v.text.toString().startsWith(text)) return v
        if (v is ViewGroup) for (i in 0 until v.childCount) find(v.getChildAt(i), text)?.let { return it }
        return null
    }

    private fun tap(label: String) {
        val target = checkNotNull(find(screen.view, label)) { label }
        assertTrue(label, target.isFocusable && target.isClickable)
        assertTrue(label, target.performAccessibilityAction(AccessibilityNodeInfo.ACTION_FOCUS, null) || target.hasFocus())
        assertTrue(label, target.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, null))
    }

    @Test fun accessibleSourceActionsPinAndReportWithoutAnotherEngine() {
        fake.firstFrame()
        tap("نمایش کنترل پخش")
        tap("منبع پخش")
        tap("اولویت دادن")
        assertTrue(find(screen.view,"لغو اولویت") != null)
        tap("گزارش خرابی")
        assertEquals(0,fake.closes)
        assertFalse(SourceHealth(screen.view.context).preferred(channel.id,feeds.first()))
    }

    @Test fun recordKeyOpensDurationPickerWithoutStartingTransfer() {
        fake.firstFrame()
        key(KeyEvent.KEYCODE_MEDIA_RECORD)
        val dialog = org.robolectric.shadows.ShadowDialog.getLatestDialog()
        assertTrue(dialog.isShowing)
        assertTrue(find(dialog.window!!.decorView,"۳۰ دقیقه") != null)
        assertTrue(RecordBook(screen.view.context).all().isEmpty())
        dialog.dismiss()
    }

    @Test fun phoneCanOpenOverlaySelectAnAlternateAndReturn() {
        fake.firstFrame()
        tap("نمایش کنترل پخش")
        assertTrue(find(screen.view, "مکث")?.hasFocus() == true)
        tap("مکث")
        assertEquals(1, fake.toggles)
        tap("☆")
        assertTrue(saved)
        tap("منبع پخش")
        assertTrue(screen.back())
        assertTrue(find(screen.view, "منبع پخش")?.hasFocus() == true)
        tap("منبع پخش")
        tap("بعدی")
        tap("منبع ۵")
        assertEquals(feeds[4], fake.activeSource)
        fake.firstFrame()
        assertEquals(listOf(channel), watched)
        assertTrue(screen.back())
        assertFalse(screen.back())
    }

    @Test fun hiddenRemoteKeysAndClickableActionsSwitchOncePerPress() {
        key(KeyEvent.KEYCODE_DPAD_UP)
        key(KeyEvent.KEYCODE_DPAD_DOWN)
        key(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        assertEquals(1, fake.toggles)
        fake.playing(false)
        fake.status("توقف")
        tap("تلاش دوباره")
        assertEquals(1, fake.retries)
        tap("شبکهٔ بعدی")
        tap("شبکهٔ قبلی")
        tap("فهرست")
        assertEquals(listOf(1, -1, 1, -1), moves)
        assertEquals(1, exits)
    }

    @Test fun controlsFadeOnlyAfterPictureAndCloseIsIdempotent() {
        tap("نمایش کنترل پخش")
        shadowOf(Looper.getMainLooper()).idleFor(7, TimeUnit.SECONDS)
        assertTrue(screen.back())
        fake.firstFrame()
        tap("نمایش کنترل پخش")
        shadowOf(Looper.getMainLooper()).idleFor(7, TimeUnit.SECONDS)
        assertFalse(screen.back())
        screen.show(channel.copy(id = "next"), feeds)
        assertEquals(2, fake.starts)
        screen.close()
        screen.close()
        fake.firstFrame()
        assertEquals(listOf(channel), watched)
        assertEquals(1, fake.closes)
        assertFalse(screen.key(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_UP)))
    }

    @Test fun qualityShortcutSupportsRemoteAndStationPreference() {
        fake.firstFrame()
        tap("نمایش کنترل پخش")
        assertTrue(find(screen.view,"کیفیت  ·  720p HD")!=null)
        tap("کیفیت")
        assertNull(find(screen.view,"۱۰۸۰"))
        tap("همهٔ شبکه‌ها")
        tap("۷۲۰")
        assertEquals(VideoLimit.HD,fake.quality)
        assertTrue(find(screen.view,"کیفیت")?.hasFocus()==true)
        screen.show(channel.copy(id="Other.ir"),feeds)
        assertEquals(VideoLimit.AUTO,fake.quality)
        screen.show(channel,feeds)
        assertEquals(VideoLimit.HD,fake.quality)
        fake.firstFrame()
        tap("نمایش کنترل پخش")
        tap("کیفیت")
        tap("بعدی")
        tap("پیش‌فرض برنامه")
        assertEquals(VideoLimit.AUTO,fake.quality)
    }

    @Test fun menuRefreshesWhenManifestArrivesAndKeepsSelectedScope() {
        fake.heights=emptyList()
        tap("نمایش کنترل پخش")
        tap("کیفیت")
        tap("همهٔ شبکه‌ها")
        assertNull(find(screen.view,"۵۷۶"))
        fake.heights=listOf(576,720)
        fake.notifySize("1280×720")
        assertNotNull(find(screen.view,"فقط این شبکه"))
        tap("۵۷۶")
        assertEquals(VideoLimit(576),fake.quality)
        screen.show(channel.copy(id="Other.ir"),feeds)
        assertEquals(VideoLimit.AUTO,fake.quality)
    }

    @Test fun singleQualityDoesNotAdvertiseOtherResolutions() {
        fake.heights=listOf(720)
        fake.firstFrame()
        tap("نمایش کنترل پخش")
        tap("کیفیت")
        assertNotNull(find(screen.view,"این منبع فقط یک کیفیت دارد"))
        assertNull(find(screen.view,"کم‌مصرف"))
        assertNull(find(screen.view,"۳۶۰"))
        assertTrue(screen.back())
        assertTrue(find(screen.view,"کیفیت")?.hasFocus()==true)
    }

    @Test fun qualityPersistsAndNestedMenusRestoreFocus() {
        fake.firstFrame()
        tap("نمایش کنترل پخش")
        tap("تنظیمات")
        tap("کیفیت")
        shadowOf(Looper.getMainLooper()).idleFor(7, TimeUnit.SECONDS)
        tap("کم‌مصرف")
        assertEquals(VideoLimit.SAVE, fake.quality)
        assertEquals("SAVE", screen.view.context.getSharedPreferences("video", 0).getString("limit", ""))
        assertTrue(find(screen.view, "کیفیت")?.hasFocus() == true)
        tap("کیفیت")
        assertTrue(find(screen.view, "کم‌مصرف")?.hasFocus() == true)
        tap("۷۲۰")
        assertEquals(VideoLimit.HD, fake.quality)
        assertEquals(1, fake.starts)
        assertTrue(screen.back())
        assertTrue(find(screen.view, "تنظیمات")?.hasFocus() == true)
        assertTrue(screen.back())
        assertFalse(screen.back())
    }

    @Test fun localCaptionClockSurvivesCancelledReplacementAndStopsOnChannelChange() {
        screen.pickCaption={}
        fun pick() {
            tap("نمایش کنترل پخش")
            tap("تنظیمات")
            tap("زیرنویس")
            tap("فایل زیرنویس")
        }
        fun advance() = shadowOf(Looper.getMainLooper()).idleFor(200, TimeUnit.MILLISECONDS)
        fake.firstFrame()
        pick()
        screen.finishPicker(LocalCaptions.parse(("1\n00:00:00,000 --> 00:00:01,000\nFirst text\n\n"+
            "2\n00:00:01,000 --> 00:00:05,000\nNext text\n").byteInputStream()))
        advance()
        assertTrue(find(screen.view,"First text")!=null)
        pick()
        screen.pausePicker()
        advance()
        screen.finishPicker(null)
        fake.firstFrame()
        advance()
        fake.positionMs=1600
        advance()
        assertTrue(find(screen.view,"Next text")!=null)
        screen.show(channel.copy(id="Other.tv"),feeds)
        advance()
        assertTrue(find(screen.view,"Next text")==null)
    }

    @Test fun openSubtitleFileUsingAccessibilityAndReturnOnCancel() {
        var opened=false
        screen.pickCaption={ opened=true }
        fake.firstFrame()
        tap("نمایش کنترل پخش")
        tap("تنظیمات")
        tap("زیرنویس")
        tap("فایل زیرنویس")
        assertTrue(opened)
        screen.finishPicker(null)
        assertTrue(find(screen.view,"فایل زیرنویس")==null)
        fake.emit("نمایش پس از لغو")
        assertTrue(find(screen.view,"نمایش پس از لغو")!=null)
    }

    @Test fun trackChoicesPageAndCaptionsNeverCoverControls() {
        fake.firstFrame()
        fake.emit("نمونهٔ زیرنویس")
        assertTrue(find(screen.view, "نمونهٔ زیرنویس") != null)
        tap("نمایش کنترل پخش")
        assertTrue(find(screen.view, "نمونهٔ زیرنویس") == null)
        tap("تنظیمات")
        tap("زیرنویس")
        assertTrue(find(screen.view, "برای این پخش") != null)
        tap("زبان صدا")
        tap("بعدی")
        tap("audio-5")
        assertEquals(5, fake.audioChoice)
        tap("زبان صدا")
        assertTrue(find(screen.view, "audio-5")?.hasFocus() == true)
        repeat(3) { assertTrue(screen.back()) }
        assertTrue(find(screen.view, "نمونهٔ زیرنویس") != null)
        fake.emit("")
        assertTrue(find(screen.view, "نمونهٔ زیرنویس") == null)
    }
}
