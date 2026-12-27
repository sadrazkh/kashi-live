package ir.kashi.live

import android.app.Activity
import android.widget.EditText
import android.widget.TextView
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class TimelinePanelTest {
    @Test fun clickLiveAndRemindFuture() {
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        try {
            val activity = controller.get()
            var plays = 0
            var alerts = 0
            var query = ""
            val panel = TimelinePanel(TvUi(activity),{ q,_,_ -> query=q },{plays++},{_,_->alerts++},{})
            activity.setContentView(panel.view)
            panel.focus()
            val ch = Channel("A","A","","","","")
            val t = System.currentTimeMillis()
            val live = Programme("Live",t-60000,t+60000)
            val later = Programme("Next",live.end,live.end+60000)
            panel.render(listOf(ch to listOf(live,later)),false)
            val row = panel.view.getChildAt(3) as android.widget.LinearLayout
            (row.getChildAt(1) as TextView).performClick()
            row.getChildAt(2).performClick()
            assertEquals(1,plays)
            assertEquals(1,alerts)
            val header = panel.view.getChildAt(0) as android.widget.LinearLayout
            (header.getChildAt(1) as EditText).setText("Next")
            assertEquals("Next",query)
            assertTrue(panel.back())
            assertEquals("",query)
            val filters = panel.view.getChildAt(2) as android.widget.LinearLayout
            filters.getChildAt(GuideMode.TOMORROW.ordinal).performClick()
            assertEquals(GuideMode.TOMORROW,panel.mode)
            filters.getChildAt(GuideMode.SAVED.ordinal).performClick()
            assertTrue(panel.onlyFavorites)
            assertTrue(panel.back())
            assertFalse(panel.onlyFavorites)
            assertEquals(GuideMode.ALL,panel.mode)
        } finally {
            controller.pause().stop().destroy()
        }
    }
}
