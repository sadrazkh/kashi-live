package ir.kashi.live

import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.EditText
import android.widget.TextView
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Five stations, each with three consecutive events. The owner discards obsolete database replies. */
internal class TimelinePanel(
    private val ui: TvUi,
    private val load: (String,Int,Long) -> Unit,
    private val play: (Channel) -> Unit,
    private val remind: (Channel,Programme) -> Unit,
    dismiss: () -> Unit
): Panel {
    var keyboard: ((EditText) -> Unit)? = null
    private var page = 0
    private var hour = 0
    private var rows = emptyList<Pair<Channel,List<Programme>>>()
    private var waiting = false
    private var focusResults = false
    private val reminders = Reminders(ui.activity.applicationContext)
    private var hasMore = false
    private val zone = ZoneId.systemDefault()
    private val stamp = DateTimeFormatter.ofPattern("EEEE HH:mm",Locale("fa")).withZone(zone)
    private val time = DateTimeFormatter.ofPattern("HH:mm",Locale.ROOT).withZone(zone)
    private val status = ui.label("",15,true,GREEN).apply { gravity = Gravity.CENTER }
    private val pageNumber = ui.label("",15,true)
    var refresh: () -> Unit = {}
    private val fetch = ui.action("تازه‌سازی",14) { refresh() }
    fun checking(busy: Boolean) {
        fetch.text = if (busy) "دریافت…" else "تازه‌سازی"
        enable(fetch,!busy)
    }

    private val previous = ui.action("صفحهٔ قبل") { if (page > 0) { page--; reload() } }
    private val next = ui.action("صفحهٔ بعد") { page++; reload() }
    private val maxHour = DeviceProfile.of(ui.activity).guideHours - 1
    var onlyFavorites = false
        private set
    private val savedOnly: TextView = ui.action("علاقه‌ها",14) {
        onlyFavorites = !onlyFavorites
        styleSaved()
        shift(0)
    }
    private fun styleSaved() = ui.style(savedOnly,onlyFavorites)
    private val earlier = ui.action("یک ساعت قبل") { shift(hour-1) }
    private val later = ui.action("یک ساعت بعد") { shift(hour+1) }
    private val now = ui.action("اکنون") { shift(0) }
    private val search = EditText(ui.activity).apply {
        setSingleLine()
        filters = arrayOf(InputFilter.LengthFilter(90))
        typeface = ui.regular
        setTextColor(TEXT)
        setHintTextColor(MUTED)
        setTextSize(TypedValue.COMPLEX_UNIT_PX,ui.d(16).toFloat())
        setPadding(ui.d(16),0,ui.d(16),0)
        hint = "جست‌وجوی برنامه، فیلم یا مسابقه"
        background = ui.shape(CARD)
        setOnFocusChangeListener { _, focused ->
            background = ui.shape(CARD,14,if (focused) GOLD else ACTIVE)
            showSoftInputOnFocus = keyboard == null
        }
        setOnClickListener { keyboard?.invoke(this) }
        setOnKeyListener { _, code, event ->
            if (keyboard != null && code in listOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER)) {
                if (event.action == KeyEvent.ACTION_UP && !event.isCanceled) performClick()
                true
            } else false
        }
        addTextChangedListener(object: TextWatcher {
            override fun beforeTextChanged(s:CharSequence?, a:Int, b:Int, c:Int) = Unit
            override fun onTextChanged(s:CharSequence?, a:Int, b:Int, c:Int) = Unit
            override fun afterTextChanged(s:Editable?) {
                buttons.forEach { row -> row.forEach { it.visibility = View.INVISIBLE } }
                shift(0)
            }
        })
    }

    private val buttons = List(5) { i ->
        List(4) { col -> ui.action("",if (col == 0) 16 else 14) {
            if (waiting) return@action
            val (channel, events) = rows.getOrNull(i) ?: return@action
            val selected = events.getOrNull(col-1)
            val t = System.currentTimeMillis()
            when {
                selected == null -> play(channel)
                selected.start > t -> {
                    remind(channel,selected)
                    render(rows,hasMore)
                }
                selected.end > t -> play(channel)
                else -> reload()
            }
        }.apply {
            setSingleLine(false)
            maxLines = 2
        } }
    }

    override val view = ui.line(true).apply {
        setBackgroundColor(BG)
        setPadding(ui.d(30),ui.d(20),ui.d(30),ui.d(20))
        put(ui.line().apply {
            put(ui.label("جدول پخش",24,true),ui.d(160),FILL)
            put(search,0,FILL,1f)
            put(ui.action("پاک کردن") { search.text.clear(); search.requestFocus() },ui.d(94),FILL,gap=ui.d(9))
            put(ui.action("بازگشت",15,dismiss),ui.d(96),FILL,gap=ui.d(9))
        },FILL,ui.d(46))
        put(ui.line().apply {
            put(earlier,ui.d(122),FILL)
            put(now,ui.d(95),FILL,gap=ui.d(9))
            put(later,ui.d(122),FILL,gap=ui.d(9))
            put(status,0,FILL,1f)
            put(savedOnly,ui.d(100),FILL)
            put(fetch,ui.d(102),FILL,gap=ui.d(9))
        },FILL,ui.d(39),gap=ui.d(13))
        for (row in buttons) put(ui.line().apply {
            row.forEachIndexed { col, button ->
                button.visibility = View.INVISIBLE
                put(button,0,FILL,if(col==0) .83f else 1f,if(col==0) 0 else ui.d(8))
            }
        },FILL,0,1f,ui.d(8))
        put(ui.line().apply {
            put(pageNumber,ui.d(112),FILL)
            put(ui.label("برای پخش، نام شبکه و برای یادآوری، برنامهٔ آینده را انتخاب کنید.",14,color=MUTED),0,FILL,1f)
            put(previous,ui.d(106),FILL)
            put(next,ui.d(106),FILL,gap=ui.d(9))
        },FILL,ui.d(40),gap=ui.d(12))
    }

    override fun focus() { search.requestFocus(); reload() }
    fun resumeFromPlayback(channelId: String?) {
        val row = rows.indexOfFirst { it.first.id == channelId }
        if (row >= 0) buttons[row][0].requestFocus() else search.requestFocus()
        reload()
    }
    fun returnToSearch(results:Boolean) {
        focusResults = results && waiting
        if (!results || waiting || rows.isEmpty()) search.requestFocus() else buttons.first().first().requestFocus()
    }
    private fun shift(to:Int) {
        hour = to.coerceIn(0,maxHour)
        page = 0
        reload()
    }
    private fun enable(key:TextView, active:Boolean) {
        key.isFocusable = active
        key.isEnabled = active
        key.alpha = if(active) 1f else .4f
    }
    private fun start() = System.currentTimeMillis() + hour * 3_600_000L
    fun reload() {
        waiting = true
        status.text = "در حال خواندن جدول…"
        enable(earlier,hour>0)
        enable(later,hour<maxHour)
        enable(previous,false)
        enable(next,false)
        load(search.text.toString().trim(),page,start())
    }

    fun render(items:List<Pair<Channel,List<Programme>>>,more:Boolean) {
        waiting = false
        hasMore = more
        rows = items.take(5)
        val t = System.currentTimeMillis()
        val at = stamp.format(Instant.ofEpochMilli(start())).faDigits()
        status.text = when {
            rows.isEmpty() && onlyFavorites -> "برنامه‌ای در علاقه‌ها پیدا نشد"
            rows.isEmpty() -> if (search.length() == 0) "جدول خالی است. تازه‌سازی یا ورود فایل از تنظیمات" else "برنامه‌ای با این نام پیدا نشد"
            hour == 0 -> "از اکنون   ·   $at"
            else -> "از $at"
        }
        pageNumber.text = "صفحهٔ ${page+1}".faDigits()
        enable(previous,page>0)
        enable(next,more)
        buttons.forEachIndexed { i,row ->
            val entry = rows.getOrNull(i)
            val channel = entry?.first
            val name = channel?.let { it.fa.ifBlank { it.name } }.orEmpty()
            row.forEachIndexed { c,key ->
                val p = entry?.second?.getOrNull(c-1)
                key.visibility = if (channel != null && (c==0 || p!=null)) View.VISIBLE else View.INVISIBLE
                val current = p != null && t in p.start until p.end
                val saved = p != null && channel != null && p.start > t && reminders.active(channel,p)
                ui.style(key,current || saved)
                key.text = if (p == null) name else {
                    val whenText = if (current) {
                        val pct = (t-p.start)*100/(p.end-p.start)
                        "اکنون  $pct٪  ·  ${(p.end-t+59999)/60000} دقیقه مانده"
                    } else stamp.format(Instant.ofEpochMilli(p.start))+" – "+time.format(Instant.ofEpochMilli(p.end))
                    (if (saved) "✓  " else "") + p.title+"\n"+whenText.faDigits()
                }
                key.contentDescription = if (p == null) "پخش $name"
                    else (if(current) "پخش " else if(saved) "لغو یادآوری " else "یادآوری ") + name + "، " + key.text
            }
        }
        if (focusResults) returnToSearch(true)
    }
    override fun back():Boolean {
        if (search.length()>0) { search.text.clear(); search.requestFocus() }
        else if (hour!=0 || page!=0) shift(0) else return false
        return true
    }
}
