package ir.kashi.live

internal class SportsPanel(private val ui:TvUi, private val browse:(String,String)->Unit,
                           private val guide:(GuideMode,String)->Unit, dismiss:()->Unit):Panel {
    private val prefs=ui.activity.getSharedPreferences("sports",0)
    private val live=ui.action(liveText("ورزش اکنون", "Live sports")) { guide(GuideMode.LIVE_SPORTS,"") }
    private val teams=listOf("استقلال","پرسپولیس","رئال مادرید","بارسلونا","لیورپول","منچستر سیتی")
    private val names=listOf("Esteghlal","Persepolis","Real Madrid","Barcelona","Liverpool","Manchester City")
    private val saved=prefs.getStringSet("teams",emptySet()).orEmpty().toMutableSet()
    override val view = ui.line(true).apply {
        setBackgroundColor(BG)
        setPadding(ui.d(28),ui.d(12),ui.d(28),ui.d(12))
        put(ui.line().apply {
            put(ui.label(liveText("دسته‌بندی شبکه‌ها", "Channel categories"),22,true),0,FILL,1f)
            put(live,ui.d(126),FILL)
            put(ui.action(liveText("مسابقات امروز", "Sports today")) { guide(GuideMode.SPORTS,"") },ui.d(140),FILL,gap=ui.d(8))
            put(ui.action(liveText("مسابقات فردا", "Sports tomorrow")) { guide(GuideMode.SPORT_NEXT,"") },ui.d(140),FILL,gap=ui.d(8))
            put(ui.action(liveText("بازگشت", "Back"),15,dismiss),ui.d(100),FILL,gap=ui.d(8))
        },FILL,ui.d(42))
        fun title(text:String) = put(ui.label(text,16,true,GREEN),FILL,ui.d(25),gap=ui.d(2))
        fun choices(group:Map<String,String>) {
            put(ui.line().apply {
                group.entries.forEachIndexed { i,(code,label) ->
                    put(ui.action(label,14) { browse(code,"") },0,FILL,1f,if(i==0) 0 else ui.d(7))
                }
            },FILL,0,1f,gap=ui.d(4))
        }
        title(liveText("ورزش", "Sports"))
        choices(ChannelGroups.sportLabels)
        choices(ChannelGroups.moreSports)
        choices(ChannelGroups.specialties)
        choices(ChannelGroups.regions)
        title(liveText("تیم‌ها  ·  انتخاب برای جست‌وجوی جدول، نگه‌داشتن برای افزودن به علاقه‌ها", "Teams  ·  Select to search the guide, hold to add to favorites"))
        put(ui.line().apply {
            teams.sortedByDescending { it in saved }.forEachIndexed { i,team ->
                val label=liveText(team,names[teams.indexOf(team)])
                val key=ui.action(label,14) { guide(GuideMode.ALL,label) }
                fun render() {
                    key.text=if(team in saved) "★ $label" else label
                    ui.style(key,team in saved)
                }
                key.setOnLongClickListener {
                    if(!saved.add(team)) saved.remove(team)
                    prefs.edit().putStringSet("teams",saved.toSet()).apply()
                    render()
                    true
                }
                render()
                put(key,0,FILL,1f,if(i==0) 0 else ui.d(7))
            }
        },FILL,0,1f,gap=ui.d(4))
        title(liveText("کارتون و کودک", "Kids & cartoons"))
        choices(ChannelGroups.cartoons)
        title(liveText("مستند", "Documentary"))
        choices(ChannelGroups.docs)
        title(liveText("زبان، جدول پخش و وضعیت منابع","Languages, guide and sources"))
        choices(ChannelGroups.availability)
        choices(ChannelGroups.sourceFilters)
    }
    override fun focus() { live.requestFocus() }
}
