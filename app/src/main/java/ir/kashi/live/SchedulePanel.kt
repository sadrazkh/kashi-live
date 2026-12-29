package ir.kashi.live

import android.view.Gravity
import android.view.View
import android.widget.FrameLayout

/** A side sheet above the existing video surface. It never owns a player. */
internal class SchedulePanel(private val ui: TvUi, channel: Channel, close: () -> Unit) {
    private val exit = ui.action(liveText("بستن", "Close"), 15, close)
    private val receipt = ui.label("",13,color=MUTED).apply { visibility=View.GONE }
    private val message = ui.label(liveText("در حال خواندن جدول…", "Loading guide…"), 16, color = MUTED).apply {
        setSingleLine(false)
        maxLines = 4
    }
    private val cells = List(6) {
        ui.label("", 16, true).apply {
            setPadding(ui.d(14), 0, ui.d(14), 0)
            setSingleLine(false)
            maxLines = 2
            visibility = View.INVISIBLE
        }
    }
    private val prev = ui.action(liveText("قبلی", "Previous")) { showPage(0) }
    private val next = ui.action(liveText("بعدی", "Next")) { showPage(1) }
    private val footer = ui.line().apply {
        visibility = View.INVISIBLE
        put(ui.label(liveText("به وقت دستگاه", "Device time"),14,color=MUTED), 0,FILL,1f)
        put(prev,ui.d(90),FILL)
        put(next,ui.d(90),FILL,gap=ui.d(10))
    }
    private var rows = emptyList<Programme>()
    val view = FrameLayout(ui.activity).apply {
        layoutDirection = LiveLanguage.direction
        setOnClickListener { close() }
        isFocusable = false
        val strip = ui.line(true).apply {
            setPadding(ui.d(24),ui.d(22),ui.d(24),ui.d(22))
            setBackgroundColor(0xf9251c35.toInt())
            put(ui.line().apply {
                put(ui.label(liveText("جدول پخش", "TV guide"),22,true,GOLD),0,FILL,1f)
                put(exit,ui.d(88),FILL)
            },FILL,ui.d(44))
            put(ui.label(channel.displayName,19,true),FILL,ui.d(42))
            put(receipt,FILL,ui.d(24))
            put(message,FILL,ui.d(110))
            for (cell in cells) put(cell,FILL,0,1f,ui.d(7))
            put(footer,FILL,ui.d(41),gap=ui.d(10))
        }
        addView(strip,FrameLayout.LayoutParams(ui.d(440),FILL,Gravity.START))
    }
    fun focus() { exit.requestFocus() }

    fun render(entries: List<Programme>, installed: Boolean, now: Long = System.currentTimeMillis(), received:Long=0) {
        receipt.visibility=if(received>0) View.VISIBLE else View.GONE
        if(received>0) {
            val age=((now-received)/60_000).coerceAtLeast(0)
            val elapsed=when {
                age<1 -> liveText("همین حالا", "Just now")
                age<60 -> age.toString()+liveText(" دقیقه پیش", " min ago")
                age<1440 -> (age/60).toString()+liveText(" ساعت پیش", " hr ago")
                else -> (age/1440).toString()+liveText(" روز پیش", " d ago")
            }
            receipt.text=(liveText("دریافت جدول این شبکه  ·  ", "Channel guide updated  ·  ")+elapsed).faDigits()
        }
        rows = entries
        message.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE
        message.text = if (installed) liveText("برای این شبکه برنامهٔ تازه‌ای پیدا نشد. جدول را از تنظیمات به‌روز کنید.", "No current listings. Refresh the guide in Settings.")
            else liveText("از تنظیمات صفحهٔ اصلی، «فهرست و جدول پخش» را باز و جدول XMLTV را وارد کنید.", "Open Lists and guide in Settings and import XMLTV.")
        footer.visibility = if (entries.isEmpty()) View.INVISIBLE else View.VISIBLE
        showPage(0,now)
    }

    private fun showPage(page: Int, now: Long = System.currentTimeMillis()) {
        val hadFocus = next.hasFocus() || prev.hasFocus()
        cells.forEachIndexed { i, cell ->
            val item = rows.getOrNull(page * cells.size + i)
            cell.visibility = if (item == null) View.INVISIBLE else View.VISIBLE
            if (item != null) {
                val current = now in item.start until item.end
                cell.text = item.label(now).faDigits()
                cell.background = ui.shape(if (current) ACTIVE else CARD)
                cell.setTextColor(if (current) GREEN else TEXT)
            }
        }
        for ((button, active) in listOf(prev to (page > 0), next to (page == 0 && rows.size > cells.size))) {
            button.isEnabled = active
            button.isFocusable = active
            button.alpha = if (active) 1f else .35f
        }
        if (hadFocus) (if (page == 0) next else prev).requestFocus()
    }
}
