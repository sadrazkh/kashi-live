package ir.kashi.live

import android.app.AlertDialog
import android.graphics.Color
import android.util.TypedValue
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView

/** A single text layer. The file clock advances with media and stops on pause or buffering. */
internal class CaptionOverlay(
    private val ui:TvUi, private val label:TextView, private val visible:()->Boolean,
    private val engine:()->LiveEngine?
) {
    private val prefs=ui.activity.getSharedPreferences("caption-style",0)
    private var local:LocalCaptions?=null
    private var base:Long?=null
    private var elapsed=0L
    private var delay=0L
    private var embedded=""
    private val queue=ArrayDeque<Pair<Long,String>>()
    private val sizes=intArrayOf(16,20,24,29)
    private val colors=intArrayOf(Color.WHITE,Color.YELLOW,Color.CYAN)
    private val shades=intArrayOf(0x00000000,0xbb000000.toInt(),Color.BLACK)
    private val heights=intArrayOf(34,78,132)
    val external get()=local!=null
    private val tick=object:Runnable {
        override fun run() {
            val live=engine() ?: return
            val file=local
            if (file!=null) {
                if(live.moving) {
                    val now=live.positionMs
                    val origin=base
                    if(origin==null || kotlin.math.abs(now-origin-elapsed)>86_400_000) base=now-elapsed
                    elapsed=now-base!!
                }
                show(file.textAt(elapsed-delay).orEmpty())
            } else if (queue.isNotEmpty() && live.moving) {
                val now=live.positionMs
                while (queue.isNotEmpty() && queue.first().first<=now) show(queue.removeFirst().second)
            }
            if(file!=null || queue.isNotEmpty()) label.postDelayed(this,120)
        }
    }
    private fun show(text:String) {
        if(label.text.toString()!=text) label.text=text
        label.visibility=if(text.isNotBlank() && visible()) View.VISIBLE else View.GONE
    }
    fun cue(text:String) {
        embedded=text
        if(local!=null) return
        if(delay<=0) { show(text); return }
        if(queue.size>=80) queue.removeFirst()
        queue.addLast(((engine()?.positionMs ?: 0L)+delay) to text)
        label.removeCallbacks(tick)
        label.post(tick)
    }
    fun reset(file:LocalCaptions?=null) {
        label.removeCallbacks(tick)
        queue.clear()
        base=null
        local=file
        delay=0L
        elapsed=0L
        embedded=""
        show("")
        if(file!=null) label.post(tick)
    }
    fun rebase() {
        label.removeCallbacks(tick)
        queue.clear()
        base=null
        embedded=""
        show("")
        if (local!=null && engine()!=null) label.post(tick)
    }
    fun style() {
        label.setTextSize(TypedValue.COMPLEX_UNIT_PX,ui.d(sizes[prefs.getInt("size",1)]).toFloat())
        label.setTextColor(colors[prefs.getInt("color",0)])
        label.setShadowLayer(ui.d(2).toFloat(),0f,1f,Color.BLACK)
        label.background=ui.shape(shades[prefs.getInt("shade",1)],6)
        val lp=label.layoutParams as FrameLayout.LayoutParams
        lp.bottomMargin=ui.d(heights[prefs.getInt("height",0)])
        label.layoutParams=lp
    }
    fun settings() {
        val rows=listOf(liveText("اندازه", "Size") to arrayOf(liveText("کوچک", "Small"),liveText("معمولی", "Normal"),liveText("بزرگ", "Large"),liveText("خیلی بزرگ", "Extra large")),
            liveText("رنگ", "Color") to arrayOf(liveText("سفید", "White"),liveText("زرد", "Yellow"),liveText("فیروزه‌ای", "Turquoise")),liveText("پس‌زمینه", "Background") to arrayOf(liveText("شفاف", "Transparent"),liveText("نیمه‌شفاف", "Translucent"),liveText("مشکی", "Black")),
            liveText("موقعیت", "Position") to arrayOf(liveText("پایین", "Bottom"),liveText("بالاتر", "Raised"),liveText("میانه", "Middle")))
        val keys=listOf("size","color","shade","height")
        val ids=keys.mapIndexed { i,k -> prefs.getInt(k,if(i==0 || i==2) 1 else 0) }
        val labels=rows.mapIndexed { i,p -> p.first+"  ·  "+p.second[ids[i]] } +
            listOf((if (LiveLanguage.english) "Timing  ·  $delay ms" else "زمان‌بندی  ·  $delay میلی‌ثانیه").faDigits())
        AlertDialog.Builder(ui.activity).setTitle(liveText("نمایش زیرنویس", "Subtitle style"))
            .setItems(labels.toTypedArray()) { _,i ->
                if(i==4) timing() else AlertDialog.Builder(ui.activity).setTitle(rows[i].first)
                    .setSingleChoiceItems(rows[i].second,ids[i]) { dialog,n ->
                        prefs.edit().putInt(keys[i],n).apply()
                        style()
                        dialog.dismiss()
                    }.show()
            }.show()
    }
    private fun timing() {
        val times=if (external) (-40..40) else (0..20)
        val labels=times.map { if(it==0) liveText("بدون تغییر", "No change") else
            ((if(it<0)liveText("زودتر  ", "Earlier  ") else liveText("دیرتر  ", "Later  "))+kotlin.math.abs(it*250)+liveText(" میلی‌ثانیه", " ms")).faDigits() }
        AlertDialog.Builder(ui.activity).setTitle(if(external)liveText("هماهنگی فایل", "File timing") else liveText("تأخیر زیرنویس پخش زنده", "Live subtitle delay"))
            .setSingleChoiceItems(labels.toTypedArray(),(delay/250).toInt()-times.first) { dialog,i ->
                delay=(i+times.first)*250L
                queue.clear()
                if(!external) cue(embedded)
                dialog.dismiss()
            }.show()
    }
}
