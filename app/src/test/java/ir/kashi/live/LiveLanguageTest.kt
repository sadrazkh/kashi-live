package ir.kashi.live

import android.app.AlertDialog
import android.os.Bundle
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.EditText
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode
import org.robolectric.shadows.ShadowAlertDialog
import java.util.Locale
import java.util.concurrent.TimeUnit

@Config(sdk=[35], qualifiers="w960dp-h540dp-land-mdpi")
@RunWith(RobolectricTestRunner::class)
@LooperMode(LooperMode.Mode.PAUSED)
class LiveLanguageTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private fun View.walk(): Sequence<View> = sequence {
        if (visibility == View.VISIBLE) {
            yield(this@walk)
            if (this@walk is ViewGroup) for (i in 0 until childCount) yieldAll(getChildAt(i).walk())
        }
    }

    @Test fun switchDoesNotChangeAudioOrHostAndPersistsAcrossScreens() {
        val host = Locale.getDefault()
        val audio = LanguageSettings.order(app)
        Library(app).apply { auto=false; logos=false }
        val prefs=app.getSharedPreferences("kashi-live-ui",0)
        val controller=Robolectric.buildActivity(MainActivity::class.java).setup()
        fun labels()=controller.get().window.decorView.walk().filterIsInstance<TextView>()
        fun click(label:String) = assertTrue(labels().first { it.text.toString()==label }.performClick())
        try {
            assertFalse(LiveLanguage.english)
            assertEquals("همه",GuideMode.ALL.label)
            click("تنظیمات")
            click("زبان برنامه")
            val picker=ShadowAlertDialog.getLatestAlertDialog() as AlertDialog
            shadowOf(picker).clickOnItem(1)
            assertEquals("en",prefs.getString("language",null))
            shadowOf(Looper.getMainLooper()).idleFor(100,TimeUnit.MILLISECONDS)
            if (!LiveLanguage.english) controller.recreate()
            assertEquals("All",GuideMode.ALL.label)
            assertEquals("Automatic",VideoLimit.AUTO.label)
            assertEquals("TV guide",FileKind.GUIDE.title)
            assertTrue(labels().any { it.text.toString()=="Settings" })
            val field=labels().filterIsInstance<EditText>().single()
            assertEquals(View.LAYOUT_DIRECTION_LTR,field.layoutDirection)
            assertTrue(field.nextFocusRightId!=View.NO_ID)
            val value="جم Fit"
            val args=Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value) }
            assertTrue(field.performAccessibilityAction(AccessibilityNodeInfo.ACTION_SET_TEXT,args))
            assertEquals(value,field.text.toString())
            assertEquals(host,Locale.getDefault())
            assertEquals(audio,LanguageSettings.order(app))
            val recordings=Robolectric.buildActivity(RecordingsActivity::class.java).setup()
            try {
                val root=recordings.get().body
                assertEquals(View.LAYOUT_DIRECTION_LTR,root.layoutDirection)
                assertTrue(root.walk().filterIsInstance<TextView>().any { it.text.toString()=="My recordings" })
            } finally { recordings.pause().stop().destroy() }
            prefs.edit().putString("language","fa").apply()
            controller.recreate()
            assertEquals("همه",GuideMode.ALL.label)
            assertTrue(labels().any { it.text.toString()=="تنظیمات" })
        } finally {
            controller.pause().stop().destroy()
            prefs.edit().clear().apply()
            LiveLanguage.load(app)
        }
    }
}
