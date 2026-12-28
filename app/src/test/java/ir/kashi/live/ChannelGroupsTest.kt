package ir.kashi.live

import android.app.Activity
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w960dp-h540dp-land-mdpi")
class ChannelGroupsTest {
    @Test fun collectionsAndAliasesUseActualCatalogIds() {
        Catalog(RuntimeEnvironment.getApplication()).use { db ->
            for (scope in listOf("gem","persiana","football","iran_movies","iran_series","documentary","aze","eng","tur")) {
                val all = db.search("",scope,256)
                assertTrue(scope,all.size >= 5)
                assertTrue(scope,all.all { ChannelGroups.matches(scope,it) })
                assertEquals(scope,all,db.search("",scope,8)+db.search("",scope,248,8))
                assertTrue(scope,all.map { it.id }.containsAll(ChannelGroups.ids(scope)))
            }
            assertEquals("XezerTV.az",db.search("خزر تی وی","aze").first().id)
            assertEquals("CBCSport.az",db.search("سی بی سی اسپورت","football").first().id)
            assertEquals("TRTSpor.tr",db.search("تی آر تی ورزش","tur").first().id)
            assertEquals("FIFAPlus.uk",db.search("فیفا پلاس","football").first().id)
            assertTrue(db.search("مستند","").size > 10)
            assertEquals("IRIBMostanad.ir",db.search("شبکه مستند","").first().id)
            assertTrue(db.search("فوتبال","").none { it.id=="PersianaFight.fr" })
            assertEquals(db.search("","iran_movies"),db.search("فیلم ایرانی",""))
            assertEquals(db.search("","iran_series"),db.search("سریال ایرانی",""))
        }
    }

    @Test fun remoteCanSwitchPagesAndOpenRecordingsFromEither() {
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        try {
            val activity = controller.get()
            var filter = ""
            var opens = 0
            val home = BrowseScreen(TvUi(activity),{},{filter=it},{},{},{})
            home.recordings = { opens++ }
            activity.setContentView(home.view)
            fun find(node:View, title:String):TextView? {
                if (node.visibility != View.VISIBLE) return null
                if (node is TextView && node.text == title) return node
                if (node is ViewGroup) for (i in 0 until node.childCount)
                    find(node.getChildAt(i),title)?.let { return it }
                return null
            }
            fun click(title:String) {
                val v = requireNotNull(find(home.view,title))
                assertTrue(v.isFocusable && v.performClick())
            }
            click("آذری")
            assertEquals("aze",filter)
            click("ضبط‌های من")
            click("دسته‌های بیشتر")
            click("شبکه‌های جم")
            assertEquals("gem",filter)
            click("پرشیانا")
            assertEquals("persiana",filter)
            click("ورزشی")
            assertEquals("sports",filter)
            click("ضبط‌های من")
            assertEquals(2,opens)
            click("دسته‌های اصلی")
            click("فوتبال")
            assertEquals("football",filter)
            home.focusRecordings()
            assertTrue(requireNotNull(find(home.view,"ضبط‌های من")).hasFocus())
        } finally { controller.pause().stop().destroy() }
    }
}
