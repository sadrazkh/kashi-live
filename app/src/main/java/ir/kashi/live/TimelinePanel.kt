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
    var record: ((Channel,Programme)->Unit)? = null
    private var recording = false
    private val recordMode = ui.action("انتخاب ضبط",14) { toggleRecordMode() }
    private fun toggleRecordMode() {
        recording = !recording
        ui.style(recordMode, recording)
        recordMode.text = if (recording) "لغو حالت ضبط" else "انتخاب ضبط"
        hint.text = if (recording) "برای تنظیم ضبط، یک برنامه را انتخاب کنید." else normalHint
    }
    private val normalHint = "انتخاب شبکه برای پخش و برنامهٔ آینده برای یادآوری"
    private val hint = ui.label(normalHint,14,color=MUTED)
    var keyboard: ((EditText) -> Unit)? = null
    var mode = GuideMode.ALL
        private set
    private val updated = ui.label("",12,color=MUTED).apply { gravity = Gravity.CENTER }
    fun freshness(stamp:Long) {
        val age = (System.currentTimeMillis()-stamp).coerceAtLeast(0)/60_000
        updated.text = when {
            stamp == 0L -> "بدون جدول ذخیره‌شده"
            age < 1 -> "به‌روزرسانی همین حالا"
            age < 60 -> "دریافت  $age دقیقه پیش"
            age < 1440 -> "دریافت  ${age/60} ساعت پیش"
            else -> "دریافت  ${age/1440} روز پیش"
        }.faDigits()
    }
    private val modes: List<TextView> = GuideMode.entries.map { option ->
        ui.action(option.label,13) { select(option) }
    }
    fun select(option:GuideMode) {
        mode = option
        modes.forEachIndexed { i,key -> ui.style(key,i == mode.ordinal) }
        if (mode == GuideMode.SAVED) { onlyFavorites = true; styleSaved() }
        shift(0)
    }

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
        if (mode == GuideMode.SAVED) select(GuideMode.ALL) else shift(0)
    }
    private fun styleSaved() = ui.style(savedOnly,onlyFavorites)
    private val earlier = ui.action("یک ساعت قبل") { shift(hour-1) }
    private val later = ui.action("یک ساعت بعد") { shift(hour+1) }
    private val now = ui.action("اکنون") { select(GuideMode.ALL) }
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
                recording && record != null && selected.end>t -> record?.invoke(channel,selected)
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
        put(ui.line().apply {
            modes.forEachIndexed { i,key ->
                ui.style(key,i == mode.ordinal)
                val width=when(GuideMode.entries[i]) {
                    GuideMode.NOW,GuideMode.LIVE_SPORTS,GuideMode.SPORT_NEXT -> 85
                    GuideMode.FILMS,GuideMode.SPORTS,GuideMode.SAVED -> 100
                    else -> 65
                }
                put(key,ui.d(width),FILL,gap=if (i==0) 0 else ui.d(5))
            }
            put(updated,0,FILL,1f,gap=ui.d(8))
        },FILL,ui.d(33),gap=ui.d(8))
        for (row in buttons) put(ui.line().apply {
            row.forEachIndexed { col, button ->
                button.visibility = View.INVISIBLE
                put(button,0,FILL,if(col==0) .83f else 1f,if(col==0) 0 else ui.d(8))
            }
        },FILL,0,1f,ui.d(8))
        put(ui.line().apply {
            put(pageNumber,ui.d(112),FILL)
            put(recordMode,ui.d(135),FILL)
            put(hint,0,FILL,1f,gap=ui.d(9))
            put(previous,ui.d(106),FILL)
            put(next,ui.d(106),FILL,gap=ui.d(9))
        },FILL,ui.d(40),gap=ui.d(12))
    }

    fun initialQuery(value:String) { search.setText(value);search.setSelection(search.length()) }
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
    private fun hours():Int {
        val now = System.currentTimeMillis()
        return when(mode) {
            GuideMode.TODAY -> ((GuideMode.TODAY.until(now)-now-1)/HOUR_MS).toInt().coerceAtLeast(0)
            GuideMode.TOMORROW -> ((GuideMode.TOMORROW.until(now)-GuideMode.TODAY.until(now))/HOUR_MS).toInt()-1
            GuideMode.ALL -> maxHour
            else -> 0
        }
    }
    private fun shift(to:Int) {
        hour = to.coerceIn(0,hours())
        page = 0
        reload()
    }
    private fun enable(key:TextView, active:Boolean) {
        key.isFocusable = active
        key.isEnabled = active
        key.alpha = if(active) 1f else .4f
    }
    private fun start():Long {
        val now = System.currentTimeMillis()
        return (if (mode == GuideMode.TOMORROW || mode == GuideMode.SPORT_NEXT) GuideMode.TODAY.until(now) else now) + hour * HOUR_MS
    }
    fun reload() {
        waiting = true
        status.text = "در حال خواندن جدول…"
        enable(earlier,hour>0)
        val limit = hours()
        hour = hour.coerceAtMost(limit)
        enable(later,hour<limit)
        enable(previous,false)
        enable(next,false)
        load(search.text.toString().trim(),page,start())
    }

    fun render(items:List<Pair<Channel,List<Programme>>>,more:Boolean) {
        waiting = false
        hasMore = more
        rows = items.take(5)
        val t = System.currentTimeMillis()
        val at = stamp.format(Instant.ofEpochMilli(if(mode==GuideMode.TONIGHT) mode.evening(t) else start())).faDigits()
        status.text = when {
            rows.isEmpty() && onlyFavorites -> "برنامه‌ای در علاقه‌ها پیدا نشد"
            rows.isEmpty() && mode == GuideMode.LIVE_SPORTS -> "در جدول فعلی مسابقه‌ای پیدا نشد"
            rows.isEmpty() -> if (search.length() == 0) "جدول خالی است. تازه‌سازی یا ورود فایل از تنظیمات" else "برنامه‌ای با این نام پیدا نشد"
            mode != GuideMode.ALL -> mode.label + "   ·   " + at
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
        if (recording) toggleRecordMode()
        else if (search.length()>0) { search.text.clear(); search.requestFocus() }
        else if (hour!=0 || page!=0) shift(0)
        else if (mode != GuideMode.ALL || onlyFavorites) { onlyFavorites=false; styleSaved(); select(GuideMode.ALL) }
        else return false
        return true
    }
}
