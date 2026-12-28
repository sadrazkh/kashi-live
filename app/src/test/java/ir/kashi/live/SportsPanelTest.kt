package ir.kashi.live

import android.app.Activity
import android.view.ViewGroup
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class SportsPanelTest {
    @Test fun sportLinksRequireExplicitChoice() {
        val controller=Robolectric.buildActivity(Activity::class.java).setup()
        try {
            val activity=controller.get()
            var route=""
            var mode=GuideMode.ALL
            val sports=SportsPanel(TvUi(activity),"اسکای اسپورت",{ scope,q -> route="$scope/$q" },{mode=it},{})
            activity.setContentView(sports.view)
            sports.focus()
            fun click(row:Int,col:Int)=(sports.view.getChildAt(row) as ViewGroup).getChildAt(col).performClick()
            click(0,1)
            assertEquals(GuideMode.LIVE_SPORTS,mode)
            click(2,2)
            assertEquals("motors/",route)
            click(4,1)
            assertEquals("mine/Sky Sport",route)
            assertNull(shadowOf(activity).nextStartedActivity)
            click(7,1)
            assertEquals("https://www.skysports.com/watch/sky-sports-premier-league",
                shadowOf(activity).nextStartedActivity.dataString)
            assertFalse(QueryParser.skyQuery("Sky Racing"))
            assertEquals("skysports",QueryParser(emptyList()).parse("Sky Sports").name)
            assertTrue(QueryParser.skyQuery("Sky Sports F1"))
        } finally { controller.pause().stop().destroy() }
    }

    @Test fun skySearchMovesTheRemoteToTheProviderButton() {
        val controller=Robolectric.buildActivity(Activity::class.java).setup()
        try {
            val activity=controller.get()
            val screen=BrowseScreen(TvUi(activity),{},{},{},{},{})
            var opened=false
            screen.openSports={ opened=true }
            activity.setContentView(screen.view)
            screen.input.setText("Sky Sports")
            screen.render(emptyList(),"",0,false,0,emptySet())
            val root=activity.window.decorView
            fun exact(n:Int)=android.view.View.MeasureSpec.makeMeasureSpec(n,android.view.View.MeasureSpec.EXACTLY)
            root.measure(exact(1920),exact(1080))
            root.layout(0,0,1920,1080)
            assertTrue(screen.input.requestFocus())
            screen.input.dispatchKeyEvent(android.view.KeyEvent(0,android.view.KeyEvent.KEYCODE_DPAD_DOWN))
            val target = root.findViewById<android.view.View>(screen.input.nextFocusDownId)
            assertSame(target,root.findFocus())
            target.performClick()
            assertTrue(opened)
        } finally { controller.pause().stop().destroy() }
    }

    @Test fun teamLeagueAndClock() {
        assertTrue(ProgrammeQuery.parse("بارسلونا رئال مادرید").matches("Real Madrid v Barcelona"))
        assertTrue(ProgrammeQuery.parse("premier league").matches("لیگ برتر انگلیس"))
        assertTrue(ProgrammeQuery.parse("فرمول یک").matches("Formula 1"))
        val fixture=Programme("UEFA Champions League",100L,200L)
        assertTrue(GuideMode.LIVE_SPORTS.accept(fixture,100))
        assertFalse(GuideMode.LIVE_SPORTS.accept(fixture,200))
        assertFalse(GuideMode.LIVE_SPORTS.accept(Programme("Drama",1,30),20))
        assertFalse(GuideMode.LIVE_SPORTS.accept(Programme("مسابقه آشپزی",1,30),20))
        assertTrue(GuideMode.LIVE_SPORTS.accept(Programme("F1 Qualifying",1,30),20))
    }

    @Test fun conditionalCheckIsBounded() {
        assertEquals(HOUR_MS,guideInterval(40,10))
        assertEquals(2*HOUR_MS,guideInterval(40,1))
        assertEquals(4*HOUR_MS,guideInterval(40,0))
    }
}
