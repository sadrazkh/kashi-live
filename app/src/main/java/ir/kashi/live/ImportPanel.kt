package ir.kashi.live

import android.view.View
import android.widget.TextView

internal enum class FileKind(val code: Int, val title: String) {
    PLAYLIST(74, "فهرست من"), GUIDE(75, "جدول پخش"), REPLACE_PLAYLIST(76, "فهرست من")
}

internal class ImportPanel(
    private val ui: TvUi, private val pick: (FileKind) -> Unit,
    private val remove: (FileKind) -> Unit, private val cancel: () -> Unit,
    private val dismiss: () -> Unit
) : Panel {
    private var busy = false
    private var confirming: FileKind? = null
    private val status = ui.label("", 15, color=MUTED).apply {
        setSingleLine(false)
        maxLines = 2
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }
    private val stop = ui.action("لغو عملیات",15,cancel).apply { visibility = View.GONE }
    private val rows = listOf(FileKind.PLAYLIST, FileKind.GUIDE)
    private val choose = rows.associateWith { kind ->
        ui.action(if (kind == FileKind.GUIDE) "انتخاب فایل XMLTV" else "انتخاب فایل M3U",16) {
            if (!busy) { reset(); pick(kind) }
        }
    }
    private val replace = ui.action("جایگزینی فهرست",15) {
        if (!busy) { reset(); pick(FileKind.REPLACE_PLAYLIST) }
    }
    var editAddress: (android.widget.EditText)->Unit = {}
    var refreshAddress:(String)->Unit = {}
    val address = android.widget.EditText(ui.activity).apply {
        setSingleLine()
        inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
        showSoftInputOnFocus=false
        hint="https://example.org/list.m3u"
        textDirection=View.TEXT_DIRECTION_LTR
        setTextColor(TEXT)
        setHintTextColor(MUTED)
        setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,ui.d(14).toFloat())
        filters=arrayOf(android.text.InputFilter.LengthFilter(768))
        setOnClickListener { editAddress(this) }
    }
    private var initialized=false
    fun savedAddress(value:String) {
        if(!initialized && address.length()==0) address.setText(value)
        initialized=true
    }
    private val download=ui.action("دریافت و ذخیره",14) {
        if(!busy && address.text.isNotBlank()) refreshAddress(address.text.toString())
        else if(!busy) status.text="نشانی مستقیم و عمومی فهرست را وارد کنید."
    }
    private val disconnect=ui.action("قطع اتصال",14) {
        if(!busy) android.app.AlertDialog.Builder(ui.activity).setMessage("نشانی و شبکه‌های فهرست آنلاین حذف شوند؟")
            .setPositiveButton("حذف") { _,_ -> refreshAddress("") }.setNegativeButton("لغو",null).show()
    }
    private val personal = Playlist(ui.activity)
    private val alternatives = ui.action("",15) {
        if (!busy) {
            reset()
            personal.alternativesEnabled = !personal.alternativesEnabled
            showAlternatives()
        }
    }
    private val match = ui.action("تطبیق نام‌ها",15) { if(!busy) review() }
    private fun review() {
        val activity=ui.activity
        enable(match,false)
        status.text="در حال تطبیق نام شبکه‌ها…"
        kotlin.concurrent.thread(name="match-stations",isDaemon=true) {
            val rows=runCatching {
                Catalog(activity.applicationContext).use { personal.suggestions(it.search("","fas",2048)) }
            }.getOrNull()
            activity.runOnUiThread {
                if(activity.isDestroyed || activity.isFinishing || !view.isAttachedToWindow) return@runOnUiThread
                enable(match,!busy)
                if(busy) return@runOnUiThread
                if(rows.isNullOrEmpty()) {
                    status.text=if(rows==null) "خواندن فهرست ممکن نشد" else "نام مشابه تازه‌ای در فهرست پیدا نشد."
                    return@runOnUiThread
                }
                status.text="هر لینک را فقط به یک شبکه وصل کنید."
                val existing=personal.approved()
                val selected=BooleanArray(rows.size) { rows[it].key in existing }
                val labels=rows.map { it.title+"  ←  "+it.channel.fa.ifBlank { it.channel.name }+"  ("+it.channel.id+")\n"+it.host }
                android.app.AlertDialog.Builder(activity)
                    .setTitle("تأیید لینک‌های پشتیبان شخصی")
                    .setMultiChoiceItems(labels.toTypedArray(),selected) { dialog,i,checked ->
                        selected[i]=checked
                        if(checked) rows.indices.filter { it!=i && rows[it].item==rows[i].item }.forEach {
                            selected[it]=false
                            (dialog as android.app.AlertDialog).listView.setItemChecked(it,false)
                        }
                    }.setNegativeButton("لغو",null)
                    .setPositiveButton("ذخیره") { _,_ ->
                        val links=rows.filterIndexed { i,_ -> selected[i] }
                        personal.approve(links)
                        if(links.isNotEmpty()) personal.alternativesEnabled=true
                        showAlternatives()
                        status.text=(links.size.toString()+" تطبیق ذخیره شد. منابع هم‌زبان و هم‌نسخه قابل استفاده‌اند.").faDigits()
                    }.show()
            }
        }
    }
    private val erase = rows.associateWith { kind ->
        ui.action("حذف",15) {
            if (busy) return@action
            if (confirming == kind) {
                reset()
                remove(kind)
            } else confirm(kind)
        }
    }
    private val state = rows.associateWith { ui.label("",15,color=GREEN) }
    private val back = ui.action("بازگشت",16,dismiss)
    override val view = ui.line(true).apply {
        setBackgroundColor(BG)
        setPadding(ui.d(70),ui.d(16),ui.d(70),ui.d(16))
        put(ui.line().apply {
            put(ui.label("فهرست و جدول پخش",25,true),0,FILL,1f)
            put(back,ui.d(116),FILL)
        },FILL,ui.d(46))
        put(ui.line().apply {
            put(ui.label("فهرست آنلاین",15,true,GOLD),ui.d(116),FILL)
            put(address,0,FILL,1f)
            put(download,ui.d(136),FILL,gap=ui.d(8))
            put(disconnect,ui.d(113),FILL,gap=ui.d(8))
        },FILL,ui.d(42),gap=ui.d(4))
        put(ui.label("فقط نشانی عمومی و معتبر M3U بدون رمز. هر ۶ ساعت هنگام استفاده با اینترنت غیرحجمی.",14,color=MUTED),FILL,ui.d(25))
        for (kind in rows) {
            put(ui.label(kind.title,19,true,GOLD),FILL,ui.d(30),gap=ui.d(4))
            val detail = if (kind == FileKind.GUIDE)
                "فایل XML یا GZ را انتخاب کنید. هنگام تماشا «جدول پخش» را بزنید."
            else "فایل‌های M3U با لینک‌های مجاز HTTPS را یکی‌یکی اضافه کنید. لینک‌های تکراری نادیده گرفته می‌شوند."
            put(ui.label(detail,16,color=MUTED),FILL,ui.d(32))
            put(ui.line().apply {
                put(choose.getValue(kind),ui.d(202),FILL)
                if (kind == FileKind.PLAYLIST) put(replace,ui.d(162),FILL,gap=ui.d(10))
                put(erase.getValue(kind),ui.d(140),FILL,gap=ui.d(10))
                put(state.getValue(kind),0,FILL,1f,ui.d(20))
            },FILL,ui.d(44),gap=ui.d(4))
            if (kind == FileKind.PLAYLIST) put(ui.line().apply {
                put(alternatives,ui.d(260),FILL)
                put(match,ui.d(138),FILL,gap=ui.d(10))
                put(ui.label("شناسهٔ یکسان یا تطبیق تأییدشده",14,color=MUTED),
                    0,FILL,1f,ui.d(16))
            },FILL,ui.d(48),gap=ui.d(10))
        }
        put(ui.line().apply {
            put(status,0,FILL,1f)
            put(stop,ui.d(135),FILL,gap=ui.d(12))
        },FILL,ui.d(56),gap=ui.d(10))
        put(ui.label("«جایگزینی فهرست» همهٔ شبکه‌های شخصی قبلی را حذف می‌کند. جدول پخش جدید جایگزین قبلی می‌شود.",14,color=MUTED),FILL,ui.d(38))
    }

    init {
        erase.forEach { (kind, key) ->
            key.setOnFocusChangeListener { _, focused ->
                if (!focused && confirming == kind) reset()
                ui.style(key)
            }
        }
        display(false, false, false, "")
    }

    fun display(playlist: Boolean, guide: Boolean, loading: Boolean, note: String) {
        val wasBusy = busy
        busy = loading
        enable(download,!busy)
        enable(disconnect,!busy && playlist)
        address.isEnabled=!busy
        status.text = note
        stop.visibility = if (loading) View.VISIBLE else View.GONE
        choose.getValue(FileKind.PLAYLIST).text = if (playlist) "افزودن فایل M3U" else "انتخاب فایل M3U"
        replace.visibility = if (playlist) View.VISIBLE else View.GONE
        enable(replace, playlist && !loading)
        showAlternatives()
        enable(alternatives, !loading)
        enable(match, playlist && !loading)
        for (kind in rows) {
            val installed = if (kind == FileKind.GUIDE) guide else playlist
            state.getValue(kind).text = if (installed) "روی دستگاه ذخیره شده" else "فایلی وارد نشده"
            enable(choose.getValue(kind), !loading)
            enable(erase.getValue(kind), installed && !loading)
        }
        if (loading) stop.requestFocus() else if (wasBusy) focus()
    }

    private fun showAlternatives() {
        val enabled = personal.alternativesEnabled
        alternatives.text = if (enabled) "منبع جایگزین از فهرست من · روشن" else "منبع جایگزین از فهرست من · خاموش"
        ui.style(alternatives, enabled)
    }

    private fun enable(button: TextView, enabled: Boolean) {
        button.isFocusable = enabled
        button.isEnabled = enabled
        button.alpha = if (enabled) 1f else .35f
    }

    private fun reset() {
        confirming?.let { erase.getValue(it).text = "حذف" }
        confirming = null
    }

    private fun confirm(kind: FileKind) {
        reset()
        confirming = kind
        erase.getValue(kind).text = "تأیید حذف"
    }

    override fun focus() { (if (busy) stop else choose.getValue(FileKind.PLAYLIST)).requestFocus() }
    override fun back(): Boolean {
        if (confirming == null) return false
        reset()
        return true
    }
}
