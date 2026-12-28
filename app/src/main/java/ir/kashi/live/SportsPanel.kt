package ir.kashi.live

import android.content.Intent
import android.net.Uri
import android.widget.Toast

/** Provider destinations are deliberately separate from playable sources and recordings. */
internal class SportsPanel(private val ui:TvUi, private val query:String, private val browse:(String,String)->Unit,
                           private val guide:(GuideMode)->Unit, dismiss:()->Unit):Panel {
    companion object {
        private val destinations = linkedMapOf(
            "Main Event" to "main-event", "Premier League" to "premier-league",
            "Football" to "football", "News" to "news", "Tennis" to "tennis",
            "Cricket" to "cricket", "Golf" to "golf", "Mix" to "mix")
    }
    private val live=ui.action("ورزش اکنون") { guide(GuideMode.LIVE_SPORTS) }
    private val personal=ui.action("جست‌وجو در فهرست من") {
        browse("mine","Sky Sport")
    }
    private fun launch(intent:Intent):Boolean = try {
        ui.activity.startActivity(intent)
        true
    } catch (_:android.content.ActivityNotFoundException) { false }
      catch (_:SecurityException) { false }

    private fun openNow() {
        for (category in listOf(Intent.CATEGORY_LEANBACK_LAUNCHER,Intent.CATEGORY_LAUNCHER)) {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(category).setPackage("com.bskyb.nowtv.beta")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (launch(intent)) return
        }
        Toast.makeText(ui.activity,"برنامهٔ سازگار NOW روی این دستگاه پیدا نشد",Toast.LENGTH_LONG).show()
    }

    override val view = ui.line(true).apply {
        setBackgroundColor(BG)
        setPadding(ui.d(32),ui.d(18),ui.d(32),ui.d(18))
        put(ui.line().apply {
            put(ui.label("ورزش",25,true),0,FILL,1f)
            put(live,ui.d(135),FILL)
            put(ui.action("مسابقات امروز") { guide(GuideMode.SPORTS) },ui.d(138),FILL,gap=ui.d(8))
            put(ui.action("بازگشت",15,dismiss),ui.d(100),FILL,gap=ui.d(8))
        },FILL,ui.d(42))
        put(ui.label("شبکه‌ها در کاشی لایو",17,true,GREEN),FILL,ui.d(39))
        ChannelGroups.sportLabels.entries.chunked(3).forEach { group ->
            put(ui.line().apply {
                group.forEachIndexed { i,(code,label) ->
                    put(ui.action(label) { browse(code,"") },0,FILL,1f,if(i==0) 0 else ui.d(8))
                }
            },FILL,0,1f,ui.d(6))
        }
        put(ui.line().apply {
            put(ui.label("اسکای اسپورت بریتانیا",19,true,GOLD),0,FILL,1f)
            put(personal,ui.d(204),FILL)
            put(ui.action("باز کردن برنامهٔ NOW",15,::openNow),ui.d(192),FILL,gap=ui.d(8))
        },FILL,ui.d(43),gap=ui.d(20))
        put(ui.label("تماشای آنلاین به اشتراک، منطقه و دستگاه سازگار نیاز دارد. ورود در سرویس رسمی انجام می‌شود.",15,color=MUTED),FILL,ui.d(38))
        put(ui.label("صفحه‌های رسمی اسکای اسپورت  ·  باز شدن خارج از کاشی لایو",15,true),FILL,ui.d(32))
        destinations.entries.chunked(4).forEach { links ->
            put(ui.line().apply {
                links.forEachIndexed { i,(name,slug) ->
                    val button=ui.action(name) {
                        val address = Uri.parse("https://www.skysports.com/watch/sky-sports-"+slug)
                        if(!launch(Intent(Intent.ACTION_VIEW,address).addCategory(Intent.CATEGORY_BROWSABLE)))
                            Toast.makeText(ui.activity,"برنامه‌ای برای باز کردن این صفحه پیدا نشد",Toast.LENGTH_LONG).show()
                    }
                    button.contentDescription = "Sky Sports $name"
                    put(button,0,FILL,1f,if(i==0) 0 else ui.d(8))
                }
            },FILL,0,1f,ui.d(7))
        }
    }
    override fun focus() { (if(QueryParser.skyQuery(query)) personal else live).requestFocus() }
}
