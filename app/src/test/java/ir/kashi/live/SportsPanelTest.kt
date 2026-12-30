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
            key(4,1).performClick()
            assertEquals("volleyball",route)
            key(5,2).performClick()
            assertEquals("trsport",route)
            key(9,4).performClick()
            assertEquals("toons",route)
            key(11,1).performClick()
            assertEquals("wild",route)
            key(13,0).performClick()
            assertEquals("guide24",route)
            key(13,1).performClick()
            assertEquals("sampled",route)
            key(13,2).performClick()
            assertEquals("persianFamily",route)
            key(14,0).performClick()
            assertEquals("multiple",route)
            key(14,1).performClick()
            assertEquals("arrivals",route)
            key(14,2).performClick()
            assertEquals("played",route)
            key(7,1).performLongClick()
            key(7,1).performClick()
            assertEquals("پرسپولیس",term)
            assertNull(shadowOf(activity).nextStartedActivity)
        } finally { controller.pause().stop().destroy() }
    }

    @Test fun sourceAndQualityFilters() {
        val app=org.robolectric.RuntimeEnvironment.getApplication()
        var now=System.currentTimeMillis()
        val health=SourceHealth(app) { now }
        health.rememberPicture("GEMFit.tr",720)
        assertTrue("GEMFit.tr" in health.observedHd())
        now+=24*HOUR_MS
        assertTrue(health.observedHd().isEmpty())
        health.clear()
        assertEquals("جم",qualitySearch("جم با کیفیت بالا"))
        assertEquals("GEM",qualitySearch("GEM high quality"))
        assertNull(qualitySearch("GEM HD"))
        Catalog(app).use { db ->
            val ids=db.multiple(emptySet(),db::sources)
            assertTrue(ids.isNotEmpty())
            assertTrue(ids.take(10).all { id -> db.sources(id).groupBy { it.lang to it.feed }.values.any { it.size>1 } })
            assertTrue(db.highDefinition().isNotEmpty())
            assertEquals(db.search("wildlife",""),db.search("مستند حیات وحش",""))
            assertTrue(db.search("مستند حیات وحش","").isNotEmpty())
        }
    }

    @Test fun combinedLanguagesAreAUnionAndNatureIncludesOceanVibes() {
        Catalog(org.robolectric.RuntimeEnvironment.getApplication()).use { db ->
            fun keys(scope:String)=db.search("",scope,400).map { it.id }
            val union=keys("fas")+keys("prd")+keys("tgk")
            val combined=keys("persianFamily")
            assertEquals(union.toSet(),combined.toSet())
            assertEquals(union.toSet().size,combined.size)
            assertTrue(keys("nature").contains("OceanVibes.us"))
        }
    }

    @Test fun reviewedStationsAndBilingualSportsSearch() {
        Catalog(org.robolectric.RuntimeEnvironment.getApplication()).use { db ->
            val ids = db.arrivals
            assertEquals("RTANews.af",ids.first())
            assertEquals(41,ids.size)
            assertEquals(ids.distinct(),ids.toList())
            assertTrue(ids.all { db.channel(it)!=null })
            assertTrue("RealCrime.uk" in ids)
            assertEquals("RealCrime.uk",db.search("پرونده‌های جنایی واقعی","").first().id)
            assertEquals("Stadium.us",db.search("استادیوم آمریکا","sports").first().id)
            assertTrue(db.search("","cricket").any { it.id=="ASports.pk" })
            for (id in listOf("GEMSeries.tr","GEMTV.tr","GEMDrama.tr","GEMRubix.tr","GEMRiver.tr")) {
                val paths = db.sources(id)
                assertEquals(listOf("cp12.adabmedia.com","cp13.adabmedia.com"),
                    paths.map { java.net.URI(it.url).host })
                assertEquals(1,paths.map { it.feed to it.lang }.distinct().size)
            }
            assertEquals("TunnelZamanTV.live",db.search("تونل زمان","fas").first().id)
            assertTrue(ids.all { db.sources(it).isNotEmpty() })
            for (id in listOf("GEMFit.tr","GEMFood.tr","GEMFood2.tr")) {
                val paths = db.sources(id)
                val expected=listOf("ib.abntv.live","cp12.adabmedia.com","cp13.adabmedia.com")
                assertEquals(expected.take(if(id=="GEMFood2.tr") 2 else 3),paths.map { java.net.URI(it.url).host })
                assertEquals(1,paths.map { it.feed to it.lang }.distinct().size)
            }
            assertEquals("FutbolNetwork.mx",db.search("Futbol Network","football").first().id)
            assertEquals("AyMSports.mx",db.search("AyM Sports","sports").first().id)
            for (id in listOf("IRIB3.ir","VarzeshTV.ir")) {
                assertTrue(db.sources(id).any { it.url.endsWith("/108050p/index.m3u8") })
            }
            assertTrue(db.search("تلوبیون ورزشی","sports").any { it.id=="TelewebionSport1.ir" })
            assertEquals(2,db.sources("MSGSportsZone.us").size)
            assertEquals(2,db.sources("ShootingSportsLife.us").size)
            val sport = db.search("persiana sports","persiana")
            assertEquals(4,sport.size)
            assertEquals(sport,db.search("پرشیانا ورزش","football"))
            assertEquals("PersianaSports2.fr",db.search("پرشیانا اسپورت ۲","fas").first().id)
            assertEquals("PersianaSports.fr",db.search("persiana sport 1","sports").first().id)
            assertTrue(db.search("دری","").any { it.id=="MozhdaTV.af" })
            assertEquals(ids,db.personal(ids,"",128,0).map { it.id })
            assertFalse("IranPress.ir" in ids)
            assertEquals("KaroonTV.ir",db.broadcastKeys()["karoon"])
            assertEquals("IRIB1Plus.ir",db.broadcastKeys()["tv1plus"])
            assertEquals("MotoriTV.it",db.personal(listOf("MotoriTV.it"),"Motori TV",10,0).first().id)
            for ((scope,label) in ChannelGroups.specialties) {
                val results = db.search("",scope)
                assertEquals(ChannelGroups.ids(scope),results.map { it.id }.toSet())
                assertEquals(results,db.search(label,""))
            }
            for ((query,id) in mapOf("esports" to "TeamLiquid.us", "راگبی" to "RugbyPassFAST.uk",
                "basketball" to "HoopTV.us","موتوری" to "MotoGPChannel.uk","football clubs" to "Inter247.it")) {
                assertTrue(query,db.search(query,"").any { it.id == id })
            }
        }
    }

    @Test fun compositeFiltersAndLocalTies() {
        Catalog(org.robolectric.RuntimeEnvironment.getApplication()).use { db ->
            val football = db.search("فوتبال ترکیه","")
            assertTrue(football.any { it.id == "TRTSpor.tr" })
            assertTrue(football.all { it.country=="TR" && it.id in ChannelGroups.ids("football") })
            assertEquals(football,db.search("football turkey",""))
            assertEquals("ورزش عربی",backupSearch("ورزش عربی دارای پشتیبان"))
            assertEquals("arabic sports",backupSearch("arabic sports with backups"))
            assertNull(backupSearch("Backup TV"))
            db.prefer(listOf("GEMFood.tr"))
            assertEquals("GEMFood.tr",db.search("gem","").first().id)
            assertEquals("GEMFit.tr",db.search("جم فیت","").first().id)
            assertEquals(db.search("gem",""),db.search("gem","",4)+db.search("gem","",56,4))
            assertTrue(db.search("ورزش فارسی","").any { it.id == "VarzeshTV.ir" })
        }
    }

    @Test fun groupsContainRealChannels() {
        Catalog(org.robolectric.RuntimeEnvironment.getApplication()).use { db ->
            for(group in listOf(ChannelGroups.sportLabels,ChannelGroups.moreSports,ChannelGroups.specialties,ChannelGroups.regions,ChannelGroups.cartoons,ChannelGroups.docs)) {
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
