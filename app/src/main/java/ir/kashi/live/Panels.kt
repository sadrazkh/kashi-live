package ir.kashi.live

import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import java.text.Collator
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private val faLocale get() = LiveLanguage.locale
internal fun countryName(code: String): String = when (code) {
    "UK", "GB" -> liveText("بریتانیا", "United Kingdom")
    "US" -> liveText("آمریکا", "United States")
    "AE" -> liveText("امارات", "UAE")
    else -> Locale("", code).getDisplayCountry(faLocale)
}

internal interface Panel {
    val view: View
    fun focus()
    fun back(): Boolean = false
}

/** A bounded grid stays navigable through both focusSearch and physical keys. */
internal class CountryPanel(
    private val ui: TvUi, codes: List<String>, private val current: String,
    private val choose: (String) -> Unit, private val keyboard: (EditText) -> Unit,
    private val dismiss: () -> Unit
) : Panel {
    private val all = run {
        val collator = Collator.getInstance(faLocale)
        val common = listOf("IR","UK","US","TR","AE","DE","FR","CA","IT","ES","IQ","AF")
        codes.map { code ->
            val iso = if (code == "UK") "GB" else code
            val names = listOf(countryName(code), Locale("", iso).getDisplayCountry(Locale.ENGLISH),
                Locale("", iso).getDisplayCountry(Locale("fa")), code, iso)
            Country(code, names.first(), names.map(SearchKey::normalize))
        }.sortedWith(compareBy<Country> { common.indexOf(it.code).takeIf { n -> n >= 0 } ?: Int.MAX_VALUE }
            .thenComparator { a,b -> collator.compare(a.name,b.name) })
    }
    private data class Country(val code: String, val name: String, val names: List<String>)
    private val pageSize = 20
    private var rows = all
    private var page = all.indexOfFirst { it.code == current }.coerceAtLeast(0) / pageSize
    private val counter = ui.label("",16,color = MUTED).apply { gravity = Gravity.CENTER }
    private val before = ui.action(liveText("صفحهٔ قبل", "Previous")) { turn(-1) }
    private val after = ui.action(liveText("صفحهٔ بعد", "Next")) { turn(1) }
    private val box = EditText(ui.activity).apply {
        id = View.generateViewId()
        setSingleLine()
        filters = arrayOf(android.text.InputFilter.LengthFilter(64))
        showSoftInputOnFocus = false
        hint = liveText("نام کشور یا کد دوحرفی", "Country or two-letter code")
        typeface = ui.regular
        setTextColor(TEXT)
        setHintTextColor(MUTED)
        setTextSize(TypedValue.COMPLEX_UNIT_PX,ui.d(17).toFloat())
        setPadding(ui.d(18),0,ui.d(18),0)
        background = ui.shape(CARD)
        setOnFocusChangeListener { _, focused -> background = ui.shape(CARD,14,if(focused) GOLD else ACTIVE) }
        setOnClickListener { keyboard(this) }
        setOnKeyListener { _, code, event ->
            when(code) {
                android.view.KeyEvent.KEYCODE_DPAD_CENTER, android.view.KeyEvent.KEYCODE_ENTER -> {
                    if(event.action == android.view.KeyEvent.ACTION_UP) performClick()
                    true
                }
                else -> false
            }
        }
        addTextChangedListener(object:TextWatcher {
            override fun beforeTextChanged(s:CharSequence?,a:Int,b:Int,c:Int) = Unit
            override fun onTextChanged(s:CharSequence?,a:Int,b:Int,c:Int) = Unit
            override fun afterTextChanged(s:Editable?) {
                val q = SearchKey.normalize(s.toString())
                rows = if(q.isEmpty()) all else all.filter { item -> item.names.any { it.contains(q) } }
                page = 0
                render()
            }
        })
    }
    private val cells = List(pageSize) { i ->
        ui.action("",17) { rows.getOrNull(page * pageSize + i)?.let { choose(it.code) } }
    }
    override val view = ui.line(true).apply {
        setBackgroundColor(BG)
        setPadding(ui.d(36),ui.d(24),ui.d(36),ui.d(25))
        put(ui.line().apply {
            put(ui.label(liveText("کشور شبکه", "Country"),24,true),ui.d(185),FILL)
            put(box,0,FILL,1f)
            put(ui.action(liveText("پاک کردن", "Clear")) { box.text.clear(); box.requestFocus() },ui.d(100),FILL,gap=ui.d(10))
            put(ui.action(liveText("بازگشت", "Back"),16,dismiss),ui.d(100),FILL,gap=ui.d(10))
        },FILL,ui.d(52))
        put(ui.label(liveText("کشور محل ثبت شبکه است. برای انتخاب زبان پخش از فهرست اصلی استفاده کنید.", "Country of registration. Select broadcast language from the main list."),15,color=MUTED),FILL,ui.d(50))
        repeat(5) { r ->
            put(ui.line().apply {
                repeat(4) { c -> put(cells[r*4+c],0,FILL,1f,if(c>0) ui.d(10) else 0) }
            },FILL,0,1f,if(r>0) ui.d(9) else 0)
        }
        put(ui.line().apply {
            put(ui.action(liveText("همهٔ کشورها", "All countries")) { choose("") },ui.d(148),FILL)
            put(counter,0,FILL,1f)
            put(before,ui.d(120),FILL)
            put(after,ui.d(120),FILL,gap=ui.d(10))
        },FILL,ui.d(46),gap=ui.d(18))
    }
    init { render() }

    private fun render() {
        cells.forEachIndexed { i, cell ->
            val item = rows.getOrNull(page*pageSize+i)
            cell.visibility = if (item == null) View.INVISIBLE else View.VISIBLE
            cell.text = item?.name.orEmpty()
            ui.style(cell, item?.code == current)
        }
        for ((button, available) in listOf(before to (page>0),after to ((page+1)*pageSize<rows.size))) {
            button.isEnabled = available
            button.isFocusable = available
            button.alpha = if (available) 1f else .35f
        }
        counter.text = if (rows.isEmpty()) liveText("کشوری پیدا نشد", "No country found") else
            (if (LiveLanguage.english) "Countries: ${rows.size}     ·     Page ${page+1} of ${(rows.size+pageSize-1)/pageSize}" else "${rows.size} کشور     ·     صفحهٔ ${page+1} از ${(rows.size+pageSize-1)/pageSize}").faDigits()
    }
    private fun turn(delta:Int) {
        if ((page + delta) * pageSize !in rows.indices) return
        page += delta
        render()
        cells[0].requestFocus()
    }
    override fun focus() { box.requestFocus() }
    fun focusResults() { if (rows.isEmpty()) focus() else cells.first().requestFocus() }
    override fun back():Boolean {
        if (box.length() == 0) return false
        box.text.clear()
        focus()
        return true
    }
}

internal class SettingsPanel(
    private val ui: TvUi, private val library: Library, stats: String,
    private val refresh: (Boolean) -> Unit, dismiss: () -> Unit,
    private val extras: () -> Unit = {}
): Panel {
    var inspect: () -> Unit = {}
    private val files = ui.action(liveText("فهرست و جدول پخش", "Lists and guide"),16,extras)
    fun focusFiles() { files.requestFocus() }
    private val status = ui.label(liveText("در حال خواندن وضعیت…", "Reading status…"),15,color=MUTED).apply {
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        setSingleLine(false)
        maxLines = 2
    }
    private val coverage = ui.label(liveText("در حال شمارش شبکه‌های فارسی…", "Counting Persian channels…"),14,color=MUTED)
    fun showCoverage(text: String) { coverage.text = text.faDigits() }
    private val packs = ui.action(liveText("بسته‌های شبکه", "Channel packs"),15) {
        ChannelPacks.choose(ui.activity) { refresh(false) }
    }
    private val update = ui.action(liveText("تازه‌سازی لینک‌ها", "Refresh links"),16) { refresh(false) }
    private val reset = ui.action(liveText("بازگشت به نسخهٔ اولیه", "Restore original list"),15) { refresh(true) }
    private val remember = ui.action("",16) {
        library.remember = !library.remember
        updateHistory()
    }
    private var confirming = false
    private val clear = ui.action(liveText("پاک کردن سابقه", "Clear history"),16) {
        if (confirming) {
            library.clearRecent()
            confirming = false
            updateHistory()
        } else {
            confirming = true
            updateHistory()
        }
    }
    private val history = ui.label("",15,color=MUTED)
    override val view = ui.line(true).apply {
        setBackgroundColor(BG)
        setPadding(ui.d(70),ui.d(20),ui.d(70),ui.d(20))
        put(ui.line().apply {
            put(ui.label(liveText("تنظیمات کاشی لایو", "Kashi Live settings"),25,true),0,FILL,1f)
            put(ui.action(liveText("زبان برنامه", "App language"),15) { LiveLanguage.choose(ui.activity) },ui.d(155),FILL,gap=ui.d(8))
            put(ui.label((if (LiveLanguage.english) "Version ${ui.activity.getString(R.string.live_version)}" else "نسخهٔ \u2066${ui.activity.getString(R.string.live_version)}\u2069"),15,color=MUTED).apply { gravity=Gravity.CENTER },ui.d(120),FILL)
            put(files,ui.d(195),FILL)
            put(ui.action(liveText("بازگشت", "Back"),16,dismiss),ui.d(108),FILL,gap=ui.d(10))
        },FILL,ui.d(45))
        put(ui.line().apply {
            put(ui.label(liveText("منابع پخش", "Sources"),19,true,GOLD),0,FILL,1f)
            val startup = ui.action("",15) {}
            fun startupTitle() {
                startup.text = when (library.startup) {
                    "favorites" -> liveText("شروع با اولین محبوب", "Start with first favorite")
                    "recent" -> liveText("شروع با آخرین شبکه", "Resume last channel")
                    else -> liveText("شروع با فهرست", "Start with channel list")
                }
            }
            startupTitle()
            startup.setOnClickListener {
                val modes=listOf("","recent","favorites")
                val titles=arrayOf(liveText("فهرست شبکه‌ها", "Channel list"),
                    liveText("آخرین شبکه با تاریخچهٔ روشن", "Last channel when history is on"),
                    liveText("اولین شبکهٔ محبوب", "First favorite"))
                android.app.AlertDialog.Builder(ui.activity)
                    .setTitle(liveText("هنگام باز کردن کاشی لایو", "When opening Kashi Live"))
                    .setSingleChoiceItems(titles,modes.indexOf(library.startup)) { dialog,index ->
                        library.startup=modes[index]
                        startupTitle()
                        dialog.dismiss()
                    }.show()
            }
            put(ui.action(liveText("وضعیت این صفحه", "Channel status"),15) { inspect() },ui.d(175),FILL)
            put(startup,ui.d(220),FILL,gap=ui.d(8))
            put(ui.action(liveText("زبان‌ها و هماهنگی صدا", "Languages & audio sync"),15) { LanguageSettings.show(ui.activity) },ui.d(235),FILL,gap=ui.d(8))
        },FILL,ui.d(42),gap=ui.d(8))
        put(coverage,FILL,ui.d(32))
        put(ui.line().apply {
            put(update,ui.d(196),FILL)
            put(reset,ui.d(202),FILL,gap=ui.d(10))
            put(status,0,FILL,1f,ui.d(18))
        },FILL,ui.d(54),gap=ui.d(8))
        put(ui.label(liveText("تاریخچهٔ تماشا", "Watch history"),19,true,GOLD),FILL,ui.d(43),gap=ui.d(13))
        put(ui.line().apply {
            put(remember,ui.d(196),FILL)
            put(clear,ui.d(202),FILL,gap=ui.d(10))
            put(history,0,FILL,1f,ui.d(18))
        },FILL,ui.d(54),gap=ui.d(6))
        put(ui.label(liveText("عملکرد در این نوبت", "This session"),19,true,GOLD),FILL,ui.d(45),gap=ui.d(14))
        put(ui.label(stats,16,color=TEXT).apply {
            setPadding(ui.d(16),0,ui.d(16),0)
            background = ui.shape(CARD)
        },FILL,ui.d(50))
        put(ui.line().apply {
            val switch = ui.action("", 15) {}
            fun label() { switch.text = if (library.logos) liveText("لوگوها روشن‌اند", "Logos on") else liveText("لوگوها خاموش‌اند", "Logos off") }
            label()
            switch.setOnClickListener {
                library.logos = !library.logos
                label()
            }
            put(switch,ui.d(196),FILL)
            put(ui.label(liveText("لوگوی شبکه‌های روی صفحه از اینترنت دریافت و روی دستگاه ذخیره می‌شود.", "Visible channel logos are downloaded and cached on this device."),14,color=MUTED),0,FILL,1f,ui.d(16))
        },FILL,ui.d(44),gap=ui.d(10))
        put(ui.line().apply {
            val auto = ui.action("",14) {}
            fun label() { auto.text = if(library.auto) liveText("دریافت خودکار روشن است", "Auto refresh on") else liveText("دریافت خودکار خاموش است", "Auto refresh off") }
            label()
            auto.setOnClickListener { library.auto = !library.auto; label() }
            put(auto,ui.d(196),FILL)
            if (!ui.activity.getString(R.string.mirror_url).startsWith("https://"))
                put(packs,ui.d(170),FILL,gap=ui.d(10))
            put(ui.label((if (LiveLanguage.english) "${DeviceProfile.of(ui.activity).label} profile  ·  Refresh guide and lists during use" else "حالت ${DeviceProfile.of(ui.activity).label}  ·  دریافت جدول و فهرست حین استفاده"),14,color=MUTED),0,FILL,1f,ui.d(16))
        },FILL,ui.d(38),gap=ui.d(6))
    }
    init {
        updateHistory()
        clear.setOnFocusChangeListener { _, focused ->
            if (!focused) { confirming = false; updateHistory() }
            ui.style(clear)
        }
    }
    private fun updateHistory() {
        remember.text = if (library.remember) liveText("ثبت سابقه روشن است", "History on") else liveText("ثبت سابقه خاموش است", "History off")
        clear.text = if(confirming) liveText("تأیید حذف سابقه", "Confirm clear") else liveText("پاک کردن سابقه", "Clear history")
        history.text = if(confirming) liveText("برای حذف دوباره تأیید کنید", "Press again to clear") else
            if(library.recent.isEmpty()) liveText("سابقه خالی است", "History empty") else (if (LiveLanguage.english) "Local channels: ${library.recent.size}" else "${library.recent.size} شبکه در حافظهٔ محلی").faDigits()
    }
    fun showState(loading:Boolean, last:Long, note:String = "") {
        update.text = if (loading) liveText("لغو تازه‌سازی", "Cancel refresh") else liveText("تازه‌سازی لینک‌ها", "Refresh links")
        packs.isEnabled = !loading
        packs.alpha = if (loading) .4f else 1f
        reset.isEnabled = !loading && (last > 0 || SatelliteList(ui.activity).selected().isNotEmpty())
        reset.isFocusable = reset.isEnabled
        reset.alpha = if (reset.isEnabled) 1f else .4f
        status.text = when {
            note.isNotEmpty() -> note
            loading -> liveText("در حال بررسی لینک‌ها…", "Checking links…")
            last <= 0 -> liveText("فهرست همراه برنامه", "Built-in list")
            else -> liveText("آخرین بررسی ", "Last check ") + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, faLocale).format(Date(last))
        }
    }
    override fun focus() { update.requestFocus() }
    override fun back():Boolean {
        if (!confirming) return false
        confirming = false
        updateHistory()
        return true
    }
}
