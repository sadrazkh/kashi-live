package ir.kashi.live

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Render the actual views at a TV aspect ratio. No network, device, or production user data. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@org.robolectric.annotation.TextLayoutMode(org.robolectric.annotation.TextLayoutMode.Mode.REALISTIC)
class RenderingTest {
    @Test fun renderLibrary() {
        val activity = org.robolectric.RuntimeEnvironment.getApplication()
        val book = RecordBook(activity)
        val start = System.currentTimeMillis()
        val items = listOf(
            Capture("a","شبکه سه","فوتبال",start+HOUR_MS,start+3*HOUR_MS),
            Capture("b","شبکه مستند","حیات وحش",start+5*HOUR_MS,start+6*HOUR_MS,7),
            Capture("c","شبکه یک","سریال شبانه",start-HOUR_MS,start,state=Capture.DONE,uri="file:///sample",bytes=300_000_000),
            Capture("d","شبکه خبر","اخبار",start-4*HOUR_MS,start-3*HOUR_MS,state=Capture.PARTIAL,note="قطع دریافت")
        )
        items.forEach(book::put)
        val controller = Robolectric.buildActivity(RecordingsActivity::class.java).setup()
        try { render(controller.get().body,"recordings") }
        finally {
            controller.pause().stop().destroy()
            items.forEach(book::forget)
        }
    }

    @Test fun renderLiveLanguages() {
        val app=org.robolectric.RuntimeEnvironment.getApplication()
        val prefs=app.getSharedPreferences("kashi-live-ui",0)
        for (lang in listOf("en","fa")) {
            prefs.edit().putString("language",lang).apply()
            LiveLanguage.load(app)
            val controller=Robolectric.buildActivity(Activity::class.java).setup()
            try {
                val activity=controller.get()
                val ui=TvUi(activity)
                val browse=BrowseScreen(ui,{},{},{},{},{})
                activity.setContentView(browse.view)
                Catalog(activity).use {
                    browse.render(it.search("", "", 8),"",0,true,it.count(),emptySet())
                    browse.input.requestFocus()
                    render(browse.view,"home-$lang")
                    browse.showFilms(true)
                    render(browse.view,"home-films-$lang")
                }
                val groups=SportsPanel(ui,{_,_->},{_,_->},{})
                activity.setContentView(groups.view)
                groups.focus()
                render(groups.view,"groups-$lang")
                val settings=SettingsPanel(ui,Library(activity),"",{}, {})
                activity.setContentView(settings.view)
                settings.focus()
                render(settings.view,"settings-$lang")
            } finally {
                controller.pause().stop().destroy()
                prefs.edit().clear().apply()
                LiveLanguage.load(app)
            }
        }
    }

    @Test fun renderTvViews() {
        val controller = Robolectric.buildActivity(Activity::class.java).setup()
        val activity = controller.get()
        try {
            val ui = TvUi(activity)
            val browse = BrowseScreen(ui, {}, {}, {}, {}, {})
            val frame = FrameLayout(activity)
            activity.setContentView(frame)
            frame.addView(browse.view, FILL, FILL)
            Catalog(activity).use {
                browse.render(it.search("", "", 8), "", 0, true, it.count(), emptySet())
                browse.input.requestFocus()
                render(frame, "home")
                val channels = it.search("","",8)
                val at = System.currentTimeMillis()
                val shows = listOf("گزارش روز","مستند حیات وحش","فوتبال زنده","سریال امشب","مسابقهٔ والیبال","فیلم سینمایی","برنامهٔ خانواده","سفرنامه")
                val list = channels.mapIndexed { i,c ->
                    val start = at - (8+i*3)*60_000L
                    c to listOf(shows[i],shows[(i+1)%8],shows[(i+2)%8]).mapIndexed { j, name ->
                        Programme(name,start+j*3600000L,start+(j+1)*3600000L)
                    }
                }
                browse.programmes(list.associate { (c,p) -> c.id to p },at)
                browse.availability(channels.associate { c -> c.id to (it.sources(c.id).size to if (c == channels[2]) at else 0L) })
                browse.focusCard(2)
                render(frame,"now")
                val grid = TimelinePanel(ui,{_,_,_->},{},{_,_->},{})
                frame.addView(grid.view,FILL,FILL)
                grid.focus()
                grid.freshness(at)
                grid.render(list,true)
                grid.returnToSearch(true)
                render(frame,"timeline")
                frame.removeView(grid.view)
                browse.input.setText("ایران")
                val matches = it.search("ایران", "", 9)
                browse.render(matches.take(8), "", 0, matches.size > 8, it.count(), emptySet())
                browse.focusCard(0)
                render(frame, "search")
            }
            val keyboard = TvKeyboard(ui, browse.input, {}) {}
            Catalog(activity).use { keyboard.suggest(it.search("ایران", "", 3)) }
            frame.addView(keyboard.view, FILL, FILL)
            keyboard.focusFirst()
            render(frame, "keyboard")
            frame.removeAllViews()
            val countries = Catalog(activity).use { CountryPanel(ui,it.countries(),"IR",{},{},{}) }
            frame.addView(countries.view, FILL, FILL)
            countries.focus()
            render(frame, "countries")
            frame.removeAllViews()
            val settings = SettingsPanel(ui,Library(activity),"آخرین جست‌وجو  —     ·     اولین تصویر  —     ·     ۰ پخش موفق",{}, {})
            frame.addView(settings.view, FILL, FILL)
            settings.showState(false,0)
            settings.focus()
            render(frame,"settings")
            frame.removeAllViews()
            val files = ImportPanel(ui, {}, {}, {}, {})
            frame.addView(files.view, FILL, FILL)
            files.display(false, true, false, "")
            files.focus()
            render(frame, "imports")
            frame.removeAllViews()
            val rows = Catalog(activity).use { it.search("","",8) }
            val overlay = QuickList(ui,rows.first().id,{},{_,_->},{})
            frame.setBackgroundColor(0xff15101e.toInt())
            frame.addView(overlay.view,FILL,FILL)
            overlay.render(0,rows,true)
            render(frame,"quick-list")
            frame.removeAllViews()
            val saved = Library(activity)
            rows.take(4).forEach { saved.toggle(it) }
            saved.group(rows.first().id,2)
            val arrangement = FavoritePanel(ui,saved,rows.first(),0) {}
            frame.addView(arrangement.view,FILL,FILL)
            arrangement.focus()
            render(frame,"favorites")
            frame.removeAllViews()
            val guide = SchedulePanel(ui,rows.first()) {}
            frame.addView(guide.view,FILL,FILL)
            val now = java.time.LocalDateTime.of(2026,6,7,18,10).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            val start = now - 600000L
            guide.render(listOf("خبر عصرگاهی", "گفت‌وگوی ویژه", "ورزش", "جهان امروز", "مستند", "مرور مطبوعات", "خبر شبانگاهی")
                .mapIndexed { i, title -> Programme(title, start+i*1800000L, start+(i+1)*1800000L) },true,now)
            guide.focus()
            render(frame,"schedule")
            frame.removeAllViews()
            val player = PlayerScreen(ui,{},{},{false},{false},{})
            player.engineFactory = { _,status,playing ->
                object:LiveEngine {
                    override var activeSource:Source? = null
                    override val resolution = "1280 × 720"
                    override fun start(name:String,sources:List<Source>) {
                        activeSource = sources.first()
                        playing(true)
                        status("")
                    }
                    override fun toggle() {}
                    override fun retry() {}
                    override fun close() {}
                }
            }
            frame.addView(player.view,FILL,FILL)
            Catalog(activity).use { db ->
                val station = requireNotNull(db.channel("IRIB3.ir"))
                player.show(station,db.sources(station.id),3)
                val at = System.currentTimeMillis()
                player.details(station.id,listOf(Programme("فوتبال زنده",at-600000,at+1200000),Programme("اخبار ورزشی",at+1200000,at+3000000)))
            }
            player.key(android.view.KeyEvent(0,android.view.KeyEvent.KEYCODE_DPAD_LEFT))
            fun action(root: View): View? {
                if (root is android.widget.TextView && root.text=="منبع پخش") return root
                if (root is android.view.ViewGroup) for (i in 0 until root.childCount)
                    action(root.getChildAt(i))?.let { return it }
                return null
            }
            requireNotNull(action(player.view)).performClick()
            render(frame,"sources")
            player.close()
        } finally {
            controller.pause().stop().destroy()
        }
    }

    private fun render(view: View, name: String) {
        fun exact(n: Int) = View.MeasureSpec.makeMeasureSpec(n, View.MeasureSpec.EXACTLY)
        view.measure(exact(960),exact(540))
        view.layout(0,0,960,540)
        // RTL single-line editors and labels adjust their horizontal scroll before first draw.
        view.viewTreeObserver.dispatchOnPreDraw()
        val bitmap = Bitmap.createBitmap(960,540,Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val file = File("build/screenshots/$name.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
        assertTrue("Missing rendered labels on $name", file.length() > if(name=="quick-list" || name=="sources") 12000 else 25000)
        bitmap.recycle()
    }
}
