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
    @Test fun categoriesAndTeamsStayInTheApp() {
        val controller=Robolectric.buildActivity(Activity::class.java).setup()
        try {
            val activity=controller.get()
            var route=""
            var mode=GuideMode.ALL
            var term=""
            val sports=SportsPanel(TvUi(activity),{ scope,_ -> route=scope },{ choice,q -> mode=choice; term=q },{})
            activity.setContentView(sports.view)
            sports.focus()
            fun key(row:Int,col:Int)=(sports.view.getChildAt(row) as ViewGroup).getChildAt(col)
            key(0,3).performClick()
            assertEquals(GuideMode.SPORT_NEXT,mode)
            key(2,2).performClick()
            assertEquals("motors",route)
            key(7,4).performClick()
            assertEquals("toons",route)
            key(9,1).performClick()
            assertEquals("wild",route)
            key(10,0).performClick()
            assertEquals("guide24",route)
            key(10,1).performClick()
            assertEquals("sampled",route)
            key(5,1).performLongClick()
            key(5,1).performClick()
            assertEquals("پرسپولیس",term)
            assertNull(shadowOf(activity).nextStartedActivity)
        } finally { controller.pause().stop().destroy() }
    }

    @Test fun groupsContainRealChannels() {
        Catalog(org.robolectric.RuntimeEnvironment.getApplication()).use { db ->
            for(group in listOf(ChannelGroups.sportLabels,ChannelGroups.moreSports,ChannelGroups.cartoons,ChannelGroups.docs)) {
                for(scope in group.keys) assertTrue(scope,db.search("",scope,10).isNotEmpty())
            }
        }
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
