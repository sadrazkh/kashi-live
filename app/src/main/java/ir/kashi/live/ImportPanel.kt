package ir.kashi.live

import android.view.View
import android.widget.TextView

internal enum class FileKind(val code: Int, val title: String) {
    PLAYLIST(74, "فهرست من"), GUIDE(75, "جدول پخش")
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
    private val choose = FileKind.entries.associateWith { kind ->
        ui.action(if (kind == FileKind.GUIDE) "انتخاب فایل XMLTV" else "انتخاب فایل M3U",16) {
            if (!busy) { reset(); pick(kind) }
        }
    }
    private val erase = FileKind.entries.associateWith { kind ->
        ui.action("حذف",15) {
            if (busy) return@action
            if (confirming == kind) {
                reset()
                remove(kind)
            } else confirm(kind)
        }
    }
    private val state = FileKind.entries.associateWith { ui.label("",15,color=GREEN) }
    private val back = ui.action("بازگشت",16,dismiss)
    override val view = ui.line(true).apply {
        setBackgroundColor(BG)
        setPadding(ui.d(70),ui.d(24),ui.d(70),ui.d(24))
        put(ui.line().apply {
            put(ui.label("فهرست و جدول پخش",25,true),0,FILL,1f)
            put(back,ui.d(116),FILL)
        },FILL,ui.d(46))
        for (kind in FileKind.entries) {
            put(ui.label(kind.title,19,true,GOLD),FILL,ui.d(39),gap=ui.d(16))
            val detail = if (kind == FileKind.GUIDE)
                "فایل XML یا GZ را انتخاب کنید. هنگام تماشا «جدول پخش» را بزنید."
            else "فایل شخصی با لینک‌های HTTPS را از دستگاه یا حافظهٔ USB انتخاب کنید."
            put(ui.label(detail,16,color=MUTED),FILL,ui.d(32))
            put(ui.line().apply {
                put(choose.getValue(kind),ui.d(202),FILL)
                put(erase.getValue(kind),ui.d(140),FILL,gap=ui.d(10))
                put(state.getValue(kind),0,FILL,1f,ui.d(20))
            },FILL,ui.d(54),gap=ui.d(9))
        }
        put(ui.line().apply {
            put(status,0,FILL,1f)
            put(stop,ui.d(135),FILL,gap=ui.d(12))
        },FILL,ui.d(56),gap=ui.d(17))
        put(ui.label("فایل معتبر جایگزین داده‌های قبلی همان بخش می‌شود. فقط از منابع مجاز استفاده کنید.",14,color=MUTED),FILL,ui.d(38))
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
        status.text = note
        stop.visibility = if (loading) View.VISIBLE else View.GONE
        for (kind in FileKind.entries) {
            val installed = if (kind == FileKind.GUIDE) guide else playlist
            state.getValue(kind).text = if (installed) "روی دستگاه ذخیره شده" else "فایلی وارد نشده"
            enable(choose.getValue(kind), !loading)
            enable(erase.getValue(kind), installed && !loading)
        }
        if (loading) stop.requestFocus() else if (wasBusy) focus()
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
