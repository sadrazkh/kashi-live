package ir.kashi.live

internal class SportsPanel(private val ui:TvUi, private val browse:(String,String)->Unit,
                           private val guide:(GuideMode,String)->Unit, dismiss:()->Unit):Panel {
    private val prefs=ui.activity.getSharedPreferences("sports",0)
    private val live=ui.action("ورزش اکنون") { guide(GuideMode.LIVE_SPORTS,"") }
    private val teams=listOf("استقلال","پرسپولیس","رئال مادرید","بارسلونا","لیورپول","منچستر سیتی")
    private val saved=prefs.getStringSet("teams",emptySet()).orEmpty().toMutableSet()
    override val view = ui.line(true).apply {
        setBackgroundColor(BG)
        setPadding(ui.d(28),ui.d(16),ui.d(28),ui.d(16))
        put(ui.line().apply {
            put(ui.label("دسته‌بندی شبکه‌ها",22,true),0,FILL,1f)
            put(live,ui.d(126),FILL)
            put(ui.action("مسابقات امروز") { guide(GuideMode.SPORTS,"") },ui.d(140),FILL,gap=ui.d(8))
            put(ui.action("مسابقات فردا") { guide(GuideMode.SPORT_NEXT,"") },ui.d(140),FILL,gap=ui.d(8))
            put(ui.action("بازگشت",15,dismiss),ui.d(100),FILL,gap=ui.d(8))
        },FILL,ui.d(42))
        fun title(text:String) = put(ui.label(text,16,true,GREEN),FILL,ui.d(32),gap=ui.d(5))
        fun choices(group:Map<String,String>) {
            put(ui.line().apply {
                group.entries.forEachIndexed { i,(code,label) ->
                    put(ui.action(label,14) { browse(code,"") },0,FILL,1f,if(i==0) 0 else ui.d(7))
                }
            },FILL,0,1f,gap=ui.d(5))
        }
        title("ورزش")
        choices(ChannelGroups.sportLabels)
        choices(ChannelGroups.moreSports)
        title("تیم‌ها  ·  انتخاب برای جست‌وجوی جدول، نگه‌داشتن برای افزودن به علاقه‌ها")
        put(ui.line().apply {
            teams.sortedByDescending { it in saved }.forEachIndexed { i,team ->
                val key=ui.action(team,14) { guide(GuideMode.ALL,team) }
                fun render() {
                    key.text=if(team in saved) "★ $team" else team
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
        },FILL,0,1f,gap=ui.d(5))
        title("کارتون و کودک")
        choices(ChannelGroups.cartoons)
        title("مستند")
        choices(ChannelGroups.docs)
    }
    override fun focus() { live.requestFocus() }
}
