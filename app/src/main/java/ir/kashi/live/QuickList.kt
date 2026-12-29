package ir.kashi.live

import android.view.Gravity
import android.view.View
import android.widget.FrameLayout

/** One page of the current search, above the existing video surface. */
internal class QuickList(
    private val ui: TvUi,
    private val playingId: String,
    val close: () -> Unit,
    private val select: (Int,Int) -> Unit,
    private val navigate: (Int) -> Unit
) {
    private var page = 0
    private var rows = emptyList<Channel>()
    private val heading = ui.label(liveText("مرور شبکه‌ها", "Browse channels"),19,true)
    private val closeButton = ui.action(liveText("بستن", "Close"),14,close)
    private val before = ui.action(liveText("قبل", "Previous")) { if (page>0) navigate(page-1) }
    private val after = ui.action(liveText("بعد", "Next")) { navigate(page+1) }
    private val number = ui.label("",14,false,MUTED).apply { gravity = Gravity.CENTER }
    private val cells = List(8) { i ->
        ui.action("",16) {
            val channel = rows.getOrNull(i)
            if (channel != null) {
                close()
                if (channel.id != playingId) select(page,i)
            }
        }.apply {
            gravity = Gravity.CENTER_VERTICAL or Gravity.START
            setPadding(ui.d(14),0,ui.d(12),0)
        }
    }
    val view = FrameLayout(ui.activity).apply {
        layoutDirection = LiveLanguage.direction
        setOnClickListener { close() }
        isFocusable = false
        val strip = ui.line(true).apply {
            setPadding(ui.d(22),ui.d(20),ui.d(20),ui.d(20))
            setBackgroundColor(0xf2251c35.toInt())
            put(ui.line().apply {
                put(heading,0,FILL,1f)
                put(closeButton,ui.d(76),FILL)
            },FILL,ui.d(40))
            for (cell in cells) put(cell,FILL,0,1f,ui.d(7))
            put(ui.line().apply {
                put(number,0,FILL,1f)
                put(before,ui.d(74),FILL)
                put(after,ui.d(74),FILL,gap=ui.d(8))
            }, FILL,ui.d(40),gap=ui.d(10))
        }
        addView(strip,FrameLayout.LayoutParams(ui.d(335),FILL,Gravity.START))
    }

    fun render(position:Int, items:List<Channel>, more:Boolean) {
        if (items.isEmpty()) return
        page = position
        rows = items
        cells.forEachIndexed { i, cell ->
            val channel = items.getOrNull(i)
            cell.visibility = if (channel == null) View.INVISIBLE else View.VISIBLE
            if (channel != null) {
                val current = channel.id == playingId
                val name = channel.displayName
                cell.text = (if(current) "●  " else "") + name
                cell.contentDescription = if(current) (if (LiveLanguage.english) "Playing, $name" else "در حال پخش، $name") else name
                ui.style(cell,current)
            }
        }
        number.text = (if (LiveLanguage.english) "Page ${position+1}" else "صفحهٔ ${position+1}").faDigits()
        for ((button, enabled) in listOf(before to (position > 0),after to more)) {
            button.isEnabled = enabled
            button.isFocusable = enabled
            button.alpha = if(enabled) 1f else .4f
        }
        cells[items.indexOfFirst { it.id == playingId }.coerceAtLeast(0)].requestFocus()
    }
}
