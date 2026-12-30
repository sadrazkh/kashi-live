package ir.kashi.live

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.TextLayoutMode
import org.robolectric.shadows.ShadowInstrumentation
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@TextLayoutMode(TextLayoutMode.Mode.REALISTIC)
class FilmsTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val pm get() = app.packageManager
    private val hosted get() = ComponentName(app.packageName,"ir.kashi.vod.Films")
    private val away = ComponentName(Films.PACKAGE,"ir.kashi.vod.Main")

    private fun View.walk(): Sequence<View> = sequence {
        if (visibility == View.VISIBLE) {
            yield(this@walk)
            if (this@walk is ViewGroup) for (i in 0 until childCount) yieldAll(getChildAt(i).walk())
        }
    }
    private fun View.labels() = walk().filterIsInstance<TextView>().filter { it !is EditText }
    private fun View.label(text: String) = labels().firstOrNull { it.text.toString() == text }
    private val Activity.films get() = window.decorView.label("فیلم و سریال")

    private fun install(vararg categories: String) {
        shadowOf(pm).addActivityIfNotPresent(away)
        for (category in categories) shadowOf(pm).addIntentFilterForActivity(away,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(category) })
    }
    private fun host(enabled: Boolean) {
        shadowOf(pm).addActivityIfNotPresent(hosted)
        shadowOf(pm).addIntentFilterForActivity(hosted,IntentFilter(Films.OPEN))
        enable(enabled)
    }
    private fun enable(on: Boolean) = pm.setComponentEnabledSetting(hosted,
        if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,PackageManager.DONT_KILL_APP)

    @Before fun setup() { Library(app).apply { auto = false; logos = false } }
    @After fun teardown() {
        app.getSharedPreferences("kashi-live-ui",0).edit().clear().apply()
        LiveLanguage.load(app)
    }

    @Test fun nothingIsThereWithoutTheOtherApp() {
        assertNull(Films.find(app))
        host(false)
        assertNull("the host has it switched off",Films.find(app))
    }

    @Test fun theInstalledAppOpensByItsTvEntryAndElseByTheOther() {
        install(Intent.CATEGORY_LAUNCHER)
        val plain = requireNotNull(Films.find(app))
        assertEquals(away,plain.component)
        assertTrue(plain.hasCategory(Intent.CATEGORY_LAUNCHER))
        install(Intent.CATEGORY_LEANBACK_LAUNCHER)
        assertTrue(requireNotNull(Films.find(app)).hasCategory(Intent.CATEGORY_LEANBACK_LAUNCHER))
    }

    @Test fun theHostsOwnComesFirstInATaskOfItsOwn() {
        install(Intent.CATEGORY_LEANBACK_LAUNCHER)
        host(true)
        val intent = requireNotNull(Films.find(app))
        assertEquals(hosted,intent.component)
        assertEquals(Films.OPEN,intent.action)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        enable(false)
        assertEquals(away,requireNotNull(Films.find(app)).component)
    }

    @Test fun theButtonComesAndGoesWithResumeAndOpensIt() {
        host(false)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        try {
            assertNull(activity.films)
            val first = activity.window.decorView.findFocus()
            assertTrue(first is EditText)
            enable(true)
            controller.pause().resume()
            assertSame("the focus stays",first,activity.window.decorView.findFocus())
            assertTrue(requireNotNull(activity.films).performClick())
            assertEquals(hosted,shadowOf(activity).nextStartedActivity.component)
            assertTrue(requireNotNull(activity.films).requestFocus())
            controller.pause()
            enable(false)
            controller.resume()
            assertNull(activity.films)
            assertEquals("تنظیمات",(activity.window.decorView.findFocus() as TextView).text.toString())
        } finally { controller.pause().stop().destroy() }
    }

    @Test fun whatCannotBeStartedIsSaidAndNothingElse() {
        host(true)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        try {
            val button = requireNotNull(activity.films)
            enable(false)
            button.performClick()
            assertNull(shadowOf(activity).nextStartedActivity)
            assertEquals("فیلم و سریال باز نشد",ShadowToast.getTextOfLatestToast())
            assertNull(activity.films)
            assertFalse(activity.isFinishing)
        } finally { controller.pause().stop().destroy() }
    }

    @Config(qualifiers = "w960dp-h540dp-land-xhdpi")
    @Test fun theRowHasRoomForItInFullHd() = theRowHasRoomForItAndTheRemoteReachesItLast()

    @Test fun theRowHasRoomForItAndTheRemoteReachesItLast() {
        // As with a remote. The page buttons take no focus in touch mode.
        ShadowInstrumentation.getInstrumentation().setInTouchMode(false)
        for (language in listOf("fa","en")) {
            app.getSharedPreferences("kashi-live-ui",0).edit().putString("language",language).apply()
            LiveLanguage.load(app)
            val controller = Robolectric.buildActivity(Activity::class.java).setup()
            try {
                val browse = BrowseScreen(TvUi(controller.get()),{},{},{},{},{})
                controller.get().setContentView(browse.view)
                Catalog(app).use { browse.render(it.search("","",8),"",1,true,it.count(),emptySet()) }
                fun layout() {
                    fun exact(n: Int) = View.MeasureSpec.makeMeasureSpec(n,View.MeasureSpec.EXACTLY)
                    val screen = app.resources.displayMetrics
                    browse.view.measure(exact(screen.widthPixels),exact(screen.heightPixels))
                    browse.view.layout(0,0,screen.widthPixels,screen.heightPixels)
                }
                val end = if (LiveLanguage.english) View.FOCUS_RIGHT else View.FOCUS_LEFT
                val start = if (LiveLanguage.english) View.FOCUS_LEFT else View.FOCUS_RIGHT
                fun row(): List<TextView> {
                    layout()
                    val out = arrayListOf(requireNotNull(browse.view.label(liveText("کشورها","Countries"))))
                    while (true) {
                        val next = out.last().focusSearch(end) as? TextView ?: break
                        if (next === out.last() || next in out) break
                        out += next
                    }
                    return out
                }
                fun place(v: View) = v.left to v.right
                val before = row()
                val places = before.map(::place)
                browse.showFilms(true)
                val after = row()
                val films = requireNotNull(browse.view.label(liveText("فیلم و سریال","Films and series")))
                assertEquals(before + films,after)
                assertSame(before.last(),films.focusSearch(start))
                val card = films.focusSearch(View.FOCUS_UP)
                assertTrue("a card is above it",card.contentDescription != null && card.isShown)
                for (button in after) {
                    assertTrue("within its row: ${button.text}",button.left >= 0 && button.right <= (button.parent as View).width)
                    assertEquals("cut: ${button.text}",0,button.layout.getEllipsisCount(0))
                }
                browse.showFilms(false)
                assertEquals(before,row())
                assertEquals("as it was without it",places,before.map(::place))
            } finally { controller.pause().stop().destroy() }
        }
    }
}
