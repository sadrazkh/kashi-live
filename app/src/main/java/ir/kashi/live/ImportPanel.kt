package ir.kashi.live

import android.view.View
import android.widget.TextView

internal enum class FileKind(val code: Int, private val faLabel: String, private val enLabel: String) {
    PLAYLIST(74, "فهرست من", "My list"), GUIDE(75, "جدول پخش", "TV guide"), REPLACE_PLAYLIST(76, "فهرست من", "My list");

    val title get() = liveText(faLabel, enLabel)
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
    private val stop = ui.action(liveText("لغو عملیات", "Cancel"),15,cancel).apply { visibility = View.GONE }
    private val rows = listOf(FileKind.PLAYLIST, FileKind.GUIDE)
    private val choose = rows.associateWith { kind ->
        ui.action(if (kind == FileKind.GUIDE) liveText("انتخاب فایل XMLTV", "Choose XMLTV") else liveText("انتخاب فایل M3U", "Choose M3U"),16) {
            if (!busy) { reset(); pick(kind) }
        }
    }
    private val replace = ui.action(liveText("جایگزینی فهرست", "Replace list"),15) {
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
    private val download=ui.action(liveText("دریافت و ذخیره", "Download and save"),14) {
        if(!busy && address.text.isNotBlank()) refreshAddress(address.text.toString())
        else if(!busy) status.text=liveText("نشانی مستقیم و عمومی فهرست را وارد کنید.", "Enter a direct public playlist URL.")
    }
    private val disconnect=ui.action(liveText("قطع اتصال", "Disconnect"),14) {
        if(!busy) android.app.AlertDialog.Builder(ui.activity).setMessage(liveText("نشانی و شبکه‌های فهرست آنلاین حذف شوند؟", "Remove the online URL and its channels?"))
            .setPositiveButton(liveText("حذف", "Delete")) { _,_ -> refreshAddress("") }.setNegativeButton(liveText("لغو", "Cancel"),null).show()
    }
    private val personal = Playlist(ui.activity)
    private val alternatives = ui.action("",15) {
        if (!busy) {
            reset()
            personal.alternativesEnabled = !personal.alternativesEnabled
            showAlternatives()
        }
    }
    private val match = ui.action(liveText("تطبیق نام‌ها", "Match names"),15) { if(!busy) review() }
    private fun review() {
        val activity=ui.activity
        enable(match,false)
        status.text=liveText("در حال تطبیق نام شبکه‌ها…", "Matching channels…")
        kotlin.concurrent.thread(name="match-stations",isDaemon=true) {
            val rows=runCatching {
                Catalog(activity.applicationContext).use { personal.suggestions(it.search("","fas",2048)) }
            }.getOrNull()
            activity.runOnUiThread {
                if(activity.isDestroyed || activity.isFinishing || !view.isAttachedToWindow) return@runOnUiThread
                enable(match,!busy)
                if(busy) return@runOnUiThread
                if(rows.isNullOrEmpty()) {
                    status.text=if(rows==null) liveText("خواندن فهرست ممکن نشد", "Could not read the list") else liveText("نام مشابه تازه‌ای در فهرست پیدا نشد.", "No new matches found.")
                    return@runOnUiThread
                }
                status.text=liveText("هر لینک را فقط به یک شبکه وصل کنید.", "Link each stream to one channel only.")
                val existing=personal.approved()
                val selected=BooleanArray(rows.size) { rows[it].key in existing }
                val labels=rows.map { it.title+"  ←  "+it.channel.displayName+"  ("+it.channel.id+")\n"+it.host }
                android.app.AlertDialog.Builder(activity)
                    .setTitle(liveText("تأیید لینک‌های پشتیبان شخصی", "Confirm personal backups"))
                    .setMultiChoiceItems(labels.toTypedArray(),selected) { dialog,i,checked ->
                        selected[i]=checked
                        if(checked) rows.indices.filter { it!=i && rows[it].item==rows[i].item }.forEach {
                            selected[it]=false
                            (dialog as android.app.AlertDialog).listView.setItemChecked(it,false)
                        }
                    }.setNegativeButton(liveText("لغو", "Cancel"),null)
                    .setPositiveButton(liveText("ذخیره", "Save")) { _,_ ->
                        val links=rows.filterIndexed { i,_ -> selected[i] }
                        personal.approve(links)
                        if(links.isNotEmpty()) personal.alternativesEnabled=true
                        showAlternatives()
                        status.text=(links.size.toString()+liveText(" تطبیق ذخیره شد. منابع هم‌زبان و هم‌نسخه قابل استفاده‌اند.", " matches saved. Sources with the same language and edition can be used.")).faDigits()
                    }.show()
            }
        }
    }
    private val erase = rows.associateWith { kind ->
        ui.action(liveText("حذف", "Delete"),15) {
            if (busy) return@action
            if (confirming == kind) {
                reset()
                remove(kind)
            } else confirm(kind)
        }
    }
    private val state = rows.associateWith { ui.label("",15,color=GREEN) }
    private val back = ui.action(liveText("بازگشت", "Back"),16,dismiss)
    override val view = ui.line(true).apply {
        setBackgroundColor(BG)
        setPadding(ui.d(70),ui.d(16),ui.d(70),ui.d(16))
        put(ui.line().apply {
            put(ui.label(liveText("فهرست و جدول پخش", "Lists and guide"),25,true),0,FILL,1f)
            put(back,ui.d(116),FILL)
        },FILL,ui.d(46))
        put(ui.line().apply {
            put(ui.label(liveText("فهرست آنلاین", "Online list"),15,true,GOLD),ui.d(116),FILL)
            put(address,0,FILL,1f)
            put(download,ui.d(136),FILL,gap=ui.d(8))
            put(disconnect,ui.d(113),FILL,gap=ui.d(8))
        },FILL,ui.d(42),gap=ui.d(4))
        put(ui.label(liveText("فقط نشانی عمومی و معتبر M3U بدون رمز. هر ۶ ساعت هنگام استفاده با اینترنت غیرحجمی.", "Use a public M3U URL without credentials. Refreshes every 6 hours in use on unmetered networks."),14,color=MUTED),FILL,ui.d(25))
        for (kind in rows) {
            put(ui.label(kind.title,19,true,GOLD),FILL,ui.d(30),gap=ui.d(4))
            val detail = if (kind == FileKind.GUIDE)
                liveText("فایل XML یا GZ را انتخاب کنید. هنگام تماشا «جدول پخش» را بزنید.", "Choose XML or GZ, then open TV guide while watching.")
            else liveText("فایل‌های M3U با لینک‌های مجاز HTTPS را یکی‌یکی اضافه کنید. لینک‌های تکراری نادیده گرفته می‌شوند.", "Add M3U files with authorized HTTPS links one at a time. Duplicates are skipped.")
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
                put(ui.label(liveText("شناسهٔ یکسان یا تطبیق تأییدشده", "Same ID or confirmed match"),14,color=MUTED),
                    0,FILL,1f,ui.d(16))
            },FILL,ui.d(48),gap=ui.d(10))
        }
        put(ui.line().apply {
            put(status,0,FILL,1f)
            put(stop,ui.d(135),FILL,gap=ui.d(12))
        },FILL,ui.d(56),gap=ui.d(10))
        put(ui.label(liveText("«جایگزینی فهرست» همهٔ شبکه‌های شخصی قبلی را حذف می‌کند. جدول پخش جدید جایگزین قبلی می‌شود.", "Replace list removes all personal channels. New guide data replaces the old guide."),14,color=MUTED),FILL,ui.d(38))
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
        choose.getValue(FileKind.PLAYLIST).text = if (playlist) liveText("افزودن فایل M3U", "Add M3U file") else liveText("انتخاب فایل M3U", "Choose M3U")
        replace.visibility = if (playlist) View.VISIBLE else View.GONE
        enable(replace, playlist && !loading)
        showAlternatives()
        enable(alternatives, !loading)
        enable(match, playlist && !loading)
        for (kind in rows) {
            val installed = if (kind == FileKind.GUIDE) guide else playlist
            state.getValue(kind).text = if (installed) liveText("روی دستگاه ذخیره شده", "Saved locally") else liveText("فایلی وارد نشده", "No file imported")
            enable(choose.getValue(kind), !loading)
            enable(erase.getValue(kind), installed && !loading)
        }
        if (loading) stop.requestFocus() else if (wasBusy) focus()
    }

    private fun showAlternatives() {
        val enabled = personal.alternativesEnabled
        alternatives.text = if (enabled) liveText("منبع جایگزین از فهرست من · روشن", "Backups from My list · On") else liveText("منبع جایگزین از فهرست من · خاموش", "Backups from My list · Off")
        ui.style(alternatives, enabled)
    }

    private fun enable(button: TextView, enabled: Boolean) {
        button.isFocusable = enabled
        button.isEnabled = enabled
        button.alpha = if (enabled) 1f else .35f
    }

    private fun reset() {
        confirming?.let { erase.getValue(it).text = liveText("حذف", "Delete") }
        confirming = null
    }

    private fun confirm(kind: FileKind) {
        reset()
        confirming = kind
        erase.getValue(kind).text = liveText("تأیید حذف", "Confirm deletion")
    }

    override fun focus() { (if (busy) stop else choose.getValue(FileKind.PLAYLIST)).requestFocus() }
    override fun back(): Boolean {
        if (confirming == null) return false
        reset()
        return true
    }
}
