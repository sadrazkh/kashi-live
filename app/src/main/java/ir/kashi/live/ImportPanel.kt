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
    private val personal = Playlist(ui.activity)
    private val alternatives = ui.action("",15) {
        if (!busy) {
            reset()
            personal.alternativesEnabled = !personal.alternativesEnabled
            showAlternatives()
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
        for (kind in rows) {
            put(ui.label(kind.title,19,true,GOLD),FILL,ui.d(36),gap=ui.d(10))
            val detail = if (kind == FileKind.GUIDE)
                "فایل XML یا GZ را انتخاب کنید. هنگام تماشا «جدول پخش» را بزنید."
            else "فایل‌های M3U با لینک‌های مجاز HTTPS را یکی‌یکی اضافه کنید. لینک‌های تکراری نادیده گرفته می‌شوند."
            put(ui.label(detail,16,color=MUTED),FILL,ui.d(32))
            put(ui.line().apply {
                put(choose.getValue(kind),ui.d(202),FILL)
                if (kind == FileKind.PLAYLIST) put(replace,ui.d(162),FILL,gap=ui.d(10))
                put(erase.getValue(kind),ui.d(140),FILL,gap=ui.d(10))
                put(state.getValue(kind),0,FILL,1f,ui.d(20))
            },FILL,ui.d(54),gap=ui.d(9))
            if (kind == FileKind.PLAYLIST) put(ui.line().apply {
                put(alternatives,ui.d(260),FILL)
                put(ui.label("فقط برای شبکه‌هایی که شناسهٔ برنامه و tvg-id یکسان دارند.",15,color=MUTED),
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
        status.text = note
        stop.visibility = if (loading) View.VISIBLE else View.GONE
        choose.getValue(FileKind.PLAYLIST).text = if (playlist) "افزودن فایل M3U" else "انتخاب فایل M3U"
        replace.visibility = if (playlist) View.VISIBLE else View.GONE
        enable(replace, playlist && !loading)
        showAlternatives()
        enable(alternatives, !loading)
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
