package ir.kashi.live

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import java.util.Locale

/** Keep the focusable views alive across pages, including when the remote replaces the query. */
internal class BrowseScreen(
    val ui: TvUi,
    val onQuery: (String) -> Unit,
    val onFilter: (String) -> Unit,
    val onPage: (Int) -> Unit,
    val onPlay: (Int) -> Unit,
    val onKeyboard: () -> Unit,
    val onCountries: () -> Unit = {},
    val onSettings: () -> Unit = {},
    val onSpeak: (() -> Unit)? = null,
    private val logos: LogoLoader? = null,
    private val onGroup: () -> Unit = {},
    private val onTimeline: () -> Unit = {}
) {
    private fun d(n: Int) = ui.d(n)
    private val context = ui.activity
    private val recentQuality=SourceHealth(context.applicationContext)
    var openSports: () -> Unit = {}
    private val sports = ui.action(liveText("دسته‌بندی", "Categories"),15) { openSports() }
    fun focusSports() { sports.requestFocus() }
    var openFilms: () -> Unit = {}
    private val films = ui.action(liveText("فیلم و سریال", "Films and series"),14) { openFilms() }
    var recordings: (() -> Unit)? = null
    private val libraryButton = ui.action(liveText("ضبط‌های من", "My recordings"),14) { recordings?.invoke() }
    fun recording(active: Boolean) {
        libraryButton.text = if (active) liveText("● در حال ضبط", "● Recording") else liveText("ضبط‌های من", "My recordings")
    }
    fun focusRecordings() { libraryButton.requestFocus() }
    private val filters = listOf(
        "" to liveText("همهٔ شبکه‌ها", "All channels"), "favorites" to liveText("علاقه‌مندی‌ها", "Favorites"), "mine" to liveText("فهرست من", "My list"), "recent" to liveText("تازه دیده‌اید", "Recently watched"),
        "fas" to liveText("فارسی", "Persian"), "eng" to liveText("انگلیسی", "English"), "tur" to liveText("ترکی", "Turkish"), "aze" to liveText("آذری", "Azerbaijani"),
        "documentary" to liveText("مستند", "Documentary"), "football" to liveText("فوتبال", "Football"),
        "iran_movies" to liveText("فیلم ایرانی", "Iranian films"), "iran_series" to liveText("سریال ایرانی", "Iranian series"),
        "ara" to liveText("عربی", "Arabic"), "news" to liveText("خبری", "News"), "sports" to liveText("ورزشی", "Sports"), "movies" to liveText("فیلم", "Movies"),
        "series" to liveText("سریال", "Series"), "music" to liveText("موسیقی", "Music"), "kids" to liveText("کودک", "Kids"), "education" to liveText("آموزشی", "Education"),
        "gem" to liveText("شبکه‌های جم", "GEM TV"), "persiana" to liveText("پرشیانا", "Persiana")
    )
    private var secondPage = false
    private val switchPage = ui.action(liveText("دسته‌های بیشتر", "More categories"),14) { showCategories(!secondPage,true) }
    private fun showCategories(second:Boolean,focus:Boolean) {
        secondPage = second
        switchPage.text = if (second) liveText("دسته‌های اصلی", "Main categories") else liveText("دسته‌های بیشتر", "More categories")
        tabs.values.forEachIndexed { index,tab ->
            tab.visibility = if (index < 4 || (index >= 12) == second) View.VISIBLE else View.GONE
        }
        val first = tabs.values.elementAt(if (second) 12 else 4)
        if (focus) first.requestFocus()
        libraryButton.nextFocusDownId = first.id
        first.nextFocusUpId = libraryButton.id
        switchPage.nextFocusUpId = tabs.values.elementAt(if(second) tabs.size-1 else 11).id
    }
    private val tabs = linkedMapOf<String, TextView>()
    private val cards = List(8) { ChannelCard(it) }
    private val heading = ui.label(liveText("همهٔ شبکه‌ها", "All channels"), 18, true)
    private var normalTitle: CharSequence = liveText("همهٔ شبکه‌ها", "All channels")
    private val pageName = ui.label("", 14, color = MUTED)
    var editing = false
        private set
    private val groupButton = ui.action(folders[0],14,onGroup)
    private val edit: TextView = ui.action(liveText("چیدمان", "Organize"),14) {
        if (editing) doneEditing()
        else {
            editing = true
            updateEditButton()
            focusCard(0)
        }
    }

    private fun updateEditButton() {
        heading.text = if (editing) liveText("شبکه‌ای برای چیدمان انتخاب کنید", "Choose a channel to move") else normalTitle
        edit.text = if (editing) liveText("پایان ویرایش", "Done") else liveText("چیدمان", "Organize")
        ui.style(edit, editing)
    }

    fun doneEditing() {
        editing = false
        updateEditButton()
    }

    private val suggestions = listOf(liveText("ورزش", "Sports") to liveText("ورزش الان", "sports now"), liveText("فیلم", "Movies") to liveText("فیلم الان", "movies now"), liveText("خبر", "News") to liveText("اخبار الان", "news now")).map { (label,query) ->
        ui.action((if (LiveLanguage.english) "$label now" else "$label الان"),13) {
            input.setText(query)
            input.setSelection(input.length())
            input.requestFocus()
        }
    }
    private val counter = ui.label("", 14, color = MUTED)
    private val previous = ui.action(liveText("صفحهٔ قبل", "Previous"), 14) { onPage(-1) }
    private val next = ui.action(liveText("صفحهٔ بعد", "Next"), 14) { onPage(1) }
    private val countries = ui.action(liveText("کشورها", "Countries"), 15, onCountries)
    private val timeline = ui.action(liveText("الان چی پخش می‌شه؟", "What's on now?"), 14, onTimeline)
    private val settings = ui.action(liveText("تنظیمات", "Settings"), 15, onSettings)
    private val message = ui.label(liveText("در حال آماده‌سازی فهرست…", "Loading channels…"), 18, color = MUTED).apply {
        gravity = Gravity.CENTER
        setSingleLine(false)
        maxLines = 4
        setPadding(d(30), 0, d(30), 0)
    }
    private val searchBox = ui.line()
    val input = EditText(context).apply {
        id = View.generateViewId()
        hint = liveText("نام شبکه یا عبارتی مثل «اخبار فارسی»", "Channel name or search, e.g. Persian news")
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        setSingleLine()
        filters = arrayOf(InputFilter.LengthFilter(96))
        imeOptions = EditorInfo.IME_ACTION_SEARCH
        showSoftInputOnFocus = false
        setBackgroundColor(Color.TRANSPARENT)
        setPadding(d(6), 0, d(10), 0)
        typeface = ui.regular
        gravity = Gravity.CENTER_VERTICAL or Gravity.START
        textDirection = LiveLanguage.textDirection
        setTextSize(TypedValue.COMPLEX_UNIT_PX, d(17).toFloat())
        setTextColor(TEXT)
        setHintTextColor(MUTED)
        onFocusChangeListener = View.OnFocusChangeListener { _, _ -> styleSearch() }
        setOnClickListener { onKeyboard() }
        setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEARCH) {
                focusCard(0)
                true
            } else false
        }
        // A single-line editor on some AOSP boxes consumes DPAD_CENTER to launch the IME.
        setOnKeyListener { _, key, e ->
            when (key) {
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                    if (e.action == KeyEvent.ACTION_UP && !e.isCanceled) performClick()
                    true
                }
                KeyEvent.KEYCODE_DPAD_DOWN -> {
                    if (e.action == KeyEvent.ACTION_DOWN) {
                        if (hasResults()) focusCard(0)
                        else if (groupButton.isShown) groupButton.requestFocus()
                        else tabs[""]?.requestFocus()
                    }
                    true
                }
                else -> false
            }
        }
    }
    private val clear = ui.action(liveText("پاک کردن", "Clear"), 14) {
        input.text.clear()
        input.requestFocus()
    }
    private val keyboard = ui.action(liveText("صفحه‌کلید", "Keyboard"), 15, onKeyboard)
    private val voice = onSpeak?.let { ui.action(liveText("گفتاری", "Voice"), 15, it) }
    val view: View = ui.line(true).apply {
        setBackgroundColor(BG)
        clipChildren = false
        setPadding(d(28), d(19), d(28), d(19))
        put(header(), FILL, d(49))
        val body = ui.line().apply {
            clipChildren = false
            put(sidebar(), d(164), FILL)
            put(results(), 0, FILL, 1f, d(20))
        }
        put(body, FILL, 0, 1f, d(16))
    }

    init {
        styleSearch()
        styleClear()
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                styleClear()
                onQuery(s?.toString().orEmpty())
            }
        })
    }

    private fun styleClear() {
        val enabled = input.text.isNotEmpty()
        clear.isEnabled = enabled
        clear.isFocusable = enabled
        clear.alpha = if (enabled) 1f else .45f
        input.focusEnd = voice?.id ?: if (enabled) clear.id else keyboard.id
        voice?.focusEnd = if (enabled) clear.id else keyboard.id
        voice?.focusStart = input.id
        clear.focusStart = voice?.id ?: input.id
        keyboard.focusStart = if (enabled) clear.id else voice?.id ?: input.id
    }

    private fun styleSearch() {
        searchBox.background = ui.shape(CARD, 14, if (input.hasFocus()) GOLD else ACTIVE)
    }

    private fun header() = ui.line().apply {
        val mark = ui.line().apply {
            put(ImageView(context).apply {
                setImageResource(R.drawable.icon)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, d(47), d(47))
            put(ui.label(liveText("کاشی لایو", "Kashi Live"), 22, true), 0, FILL, 1f, d(6))
        }
        put(mark, d(164), FILL)
        searchBox.apply {
            setPadding(d(14), 0, d(7), 0)
            put(SearchIcon(), d(21), d(21))
            put(input, 0, FILL, 1f, d(3))
            setOnClickListener { input.requestFocus(); onKeyboard() }
            isFocusable = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        put(searchBox, 0, FILL, 1f, d(20))
        voice?.let { put(it, d(82), FILL, gap = d(8)) }
        put(clear, d(85), FILL, gap = d(8))
        put(keyboard, d(105), FILL, gap = d(8))
    }

    private fun sidebar() = ui.line(true).apply {
        background = ui.shape(0xff302541.toInt(), 18)
        setPadding(d(7), d(7), d(7), d(7))
        filters.forEachIndexed { i, (key, title) ->
            if (i == 4) put(libraryButton,FILL,0,1f,gap=d(2))
            val tab = ui.action(title, 14) { onFilter(key) }.apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                setPadding(d(15), 0, d(10), 0)
                onFocusChangeListener = View.OnFocusChangeListener { _, _ -> styleTab(this) }
                styleTab(this)
            }
            tabs[key] = tab
            put(tab, FILL, 0, 1f, d(when (i) {
                0 -> 0
                4, 8, 12, 16 -> 5
                else -> 1
            }))
        }
        put(switchPage,FILL,0,1f,gap=d(4))
        showCategories(false,false)
        tabs.values.first().nextFocusUpId = input.id
    }

    private fun styleTab(tab: TextView) {
        ui.style(tab)
        if (!tab.hasFocus() && !tab.isSelected) tab.setBackgroundColor(Color.TRANSPARENT)
    }

    private fun results() = ui.line(true).apply {
        clipChildren = false
        put(ui.line().apply {
            put(heading, 0, FILL, 1f)
            suggestions.forEach { put(it,d(98),FILL,gap=d(6)) }
            put(counter, FIT, FILL,gap=d(10))
            put(edit.apply { visibility = View.GONE }, d(118), FILL,gap=d(8))
            put(groupButton.apply { visibility = View.GONE }, d(142), FILL,gap=d(8))
        }, FILL, d(31))
        val grid = ui.line(true).apply {
            clipChildren = false
            repeat(4) { row ->
                val line = ui.line().apply {
                    clipChildren = false
                    repeat(2) { col ->
                        put(cards[row * 2 + col].tile, 0, FILL, 1f, if (col == 0) 0 else d(12))
                    }
                }
                put(line, FILL, 0, 1f, if (row == 0) 0 else d(10))
            }
        }
        put(FrameLayout(context).apply {
            clipChildren = false
            addView(grid, FILL, FILL)
            addView(message, FILL, FILL)
        }, FILL, 0, 1f, d(8))
        put(ui.line().apply {
            put(countries, d(105), FILL)
            put(settings, d(105), FILL, gap = d(9))
            put(timeline,d(164),FILL,gap=d(8))
            put(sports,d(100),FILL,gap=d(8))
            pageName.gravity = Gravity.CENTER
            put(pageName, 0, FILL, 1f)
            put(previous, d(106), FILL)
            put(next, d(106), FILL, gap = d(9))
            put(films.apply { visibility = View.GONE }, d(120), FILL, gap = d(8))
        }, FILL, d(38), gap = d(12))
        enablePager(next, false)
        enablePager(previous, false)
    }

    /** The row is full. The other buttons make room for this one while it is shown, and are as they were without it. */
    fun showFilms(there: Boolean) {
        if (there == (films.visibility == View.VISIBLE)) return
        if (films.hasFocus()) settings.requestFocus()
        films.visibility = if (there) View.VISIBLE else View.GONE
        for ((button, wide, narrow) in listOf(Triple(countries,105,82), Triple(settings,105,82), Triple(timeline,164,140),
            Triple(sports,100,90), Triple(previous,106,82), Triple(next,106,82)))
            button.layoutParams = button.layoutParams.apply { width = d(if (there) narrow else wide) }
    }

    private fun enablePager(button: TextView, enable: Boolean) {
        button.isEnabled = enable
        button.isFocusable = enable
        button.alpha = if (enable) 1f else .4f
    }

    fun render(channels: List<Channel>, filter: String, page: Int, more: Boolean, count: Int, favorites: Set<String>, group: Int = 0) {
        val oldCard = cards.indexOfFirst { it.tile.hasFocus() }
        val hadPager = previous.hasFocus() || next.hasFocus()
        val searching = input.text.isNotBlank()
        suggestions.forEach { it.visibility = if (!searching && filter.isEmpty()) View.VISIBLE else View.GONE }
        val country = filter.startsWith("country:")
        val title = if (country) countryName(filter.substringAfter(':')) else tabs[filter]?.text ?: ChannelGroups.label(filter) ?: liveText("همهٔ شبکه‌ها", "All channels")
        ui.style(countries, country)
        normalTitle = when {
            !searching -> title
            filter.isEmpty() -> liveText("نتایج جست‌وجو", "Search results")
            else -> (if (LiveLanguage.english) "Search in $title" else "جست‌وجو در $title")
        }
        heading.text = if (editing) liveText("شبکه‌ای برای چیدمان انتخاب کنید", "Choose a channel to move") else normalTitle
        val saved = filter == "favorites"
        groupButton.visibility = if (saved) View.VISIBLE else View.GONE
        groupButton.text = folders[group]
        groupButton.contentDescription = liveText("تغییر گروه، ", "Change group, ") + folders[group]
        edit.visibility = if (saved && channels.isNotEmpty()) View.VISIBLE else View.GONE
        if (!saved || channels.isEmpty()) doneEditing()
        counter.visibility = if (saved) View.GONE else View.VISIBLE
        counter.text = if (count > 0) (if (LiveLanguage.english) "Total channels  ·  ${String.format(Locale.US, "%,d", count)}" else "کل فهرست  ·  ${String.format(Locale.US, "%,d", count).replace(',', '٬').faDigits()} شبکه") else ""
        tabs.forEach { (key, tab) ->
            tab.isSelected = key == filter
            styleTab(tab)
        }
        cards.forEachIndexed { i, card ->
            val channel = channels.getOrNull(i)
            card.tile.visibility = if (channel == null) View.INVISIBLE else View.VISIBLE
            card.number.text = (page*8+i+1).toString().faDigits()
            if (channel != null) card.bind(channel, channel.id in favorites) else card.clear()
        }
        val empty = channels.isEmpty()
        message.visibility = if (empty) View.VISIBLE else View.GONE
        if (empty) message.text = when {
            searching && ProgrammeQuery.parse(input.text.toString()).liveOnly ->
                liveText("در جدول‌های موجود برنامهٔ زندهٔ مطابقی پیدا نشد. جدول پخش را تازه‌سازی کنید.", "No live matches. Try refreshing the guide.")
            searching && filter.isNotEmpty() -> liveText("در این بخش چیزی پیدا نشد. «همهٔ شبکه‌ها» را انتخاب کنید.", "No matches here. Try All channels.")
            searching -> liveText("شبکه‌ای پیدا نشد. بخش کوتاه‌تری از نام را بنویسید.", "No matches. Try a shorter channel name.")
            filter == "mine" -> liveText("در تنظیمات، «فهرست و جدول پخش» را باز کنید و فایل M3U خود را انتخاب کنید.", "In Settings, open Lists and guide and select your M3U file.")
            saved && group > 0 -> liveText("این گروه خالی است. در «همهٔ علاقه‌ها» از دکمهٔ چیدمان استفاده کنید.", "Empty group. Choose Organize under All favorites.")
            filter == "favorites" -> liveText("برای افزودن شبکه، هنگام پخش دکمهٔ علاقه‌مندی را بزنید.", "Select Add favorite while watching to save a channel.")
            filter == "played" -> liveText("پخش موفقی ثبت نشده است. ثبت سابقه را در تنظیمات بررسی کنید.","No recent successes. Check watch history in Settings.")
            qualitySearch(input.text.toString())!=null -> liveText("کیفیت ۷۲۰ یا بالاتر ثبت نشده است.","No advertised or recently observed HD quality.")
            filter == "sampled" -> liveText("برای بررسی منبع، هنگام پخش «ضبط» و سپس «آزمایش ضبط» را بزنید.", "While watching, select Record and then Test recording.")
            filter == "guide24" -> liveText("جدول تازه‌ای موجود نیست. جدول پخش را تازه کنید.", "No listings in the next 24 hours. Refresh the guide.")
            filter == "recent" -> liveText("شبکه‌هایی که تماشا می‌کنید اینجا می‌آیند.", "Channels you watch will appear here.")
            else -> liveText("در این بخش شبکه‌ای پیدا نشد.", "No channels here.")
        }
        pageName.text = if (empty) "" else (if (LiveLanguage.english) "Page ${page + 1}" else "صفحهٔ ${(page + 1).toString().faDigits()}")
        enablePager(previous, page > 0)
        enablePager(next, more)
        val first = cards.first().tile
        val fallback = tabs[filter]?.takeIf { it.visibility == View.VISIBLE } ?: tabs.values.first()
        val firstId = if (empty) fallback.id else first.id
        input.focusStart = fallback.id
        input.nextFocusDownId = if (saved && empty) groupButton.id else firstId
        sports.nextFocusUpId = if(empty) input.id else cards.lastOrNull { it.tile.visibility==View.VISIBLE }?.tile?.id ?: input.id
        films.nextFocusUpId = sports.nextFocusUpId
        clear.nextFocusDownId = if (channels.size >= 2) cards[1].tile.id else firstId
        keyboard.nextFocusDownId = clear.nextFocusDownId
        cards.forEachIndexed { i, card ->
            val tile = card.tile
            tile.nextFocusUpId = when {
                i >= 2 -> cards[i-2].tile.id
                saved -> if (i == 0) edit.id else groupButton.id
                else -> input.id
            }
            tile.nextFocusDownId = when {
                i + 2 < minOf(8, channels.size) -> cards[i + 2].tile.id
                i % 2 == 1 && i + 1 < minOf(8, channels.size) -> cards[i + 1].tile.id
                i % 2 == 0 -> countries.id
                !more && page == 0 -> sports.id
                more -> next.id
                page > 0 -> previous.id
                else -> settings.id
            }
            tile.focusStart = if (i % 2 == 1) cards[i - 1].tile.id else fallback.id
            tile.focusEnd = if (i % 2 == 0 && i + 1 < channels.size) cards[i + 1].tile.id else tile.id
        }
        tabs.values.forEach { it.focusEnd = if (saved && empty) groupButton.id else if (empty) input.id else firstId }
        groupButton.nextFocusDownId = if (empty) settings.id else firstId
        edit.nextFocusDownId = firstId
        switchPage.nextFocusDownId = countries.id
        switchPage.focusEnd = firstId
        libraryButton.focusEnd = firstId
        countries.focusStart = fallback.id
        countries.nextFocusUpId = if (empty) input.id else cards[(channels.lastIndex / 2) * 2].tile.id
        when {
            oldCard >= 0 && oldCard >= channels.size -> focusCard(channels.lastIndex)
            hadPager && !previous.hasFocus() && !next.hasFocus() -> focusCard(0)
        }
    }

    private fun hasResults() = cards.first().tile.visibility == View.VISIBLE

    fun focusTimeline() { timeline.requestFocus() }

    fun programmes(rows: Map<String,List<Programme>>, now: Long = System.currentTimeMillis()) {
        cards.forEach { it.display(rows,now) }
    }

    fun availability(data:Map<String,Pair<Int,Long>>) { cards.forEach { it.availability(data) } }

    fun focusFooter(country: Boolean) {
        (if (country) countries else settings).requestFocus()
    }

    fun focusCard(index: Int) {
        val card = cards.getOrNull(index)?.tile
        if (card != null && card.visibility == View.VISIBLE) card.requestFocus()
        else if (hasResults()) cards.first().tile.requestFocus()
        else input.requestFocus()
    }

    fun showError(message: String) {
        cards.forEach { it.tile.visibility = View.INVISIBLE }
        this.message.text = message
        this.message.visibility = View.VISIBLE
        pageName.text = ""
        enablePager(previous, false)
        enablePager(next, false)
        input.requestFocus()
    }

    private inner class ChannelCard(index: Int) {
        private val title = ui.label("", 18, true)
        private val info = ui.label("", 13, color = MUTED)
        private val upcoming = ui.label("",12,color=GREEN).apply { visibility = View.GONE }
        private val progress = android.widget.ProgressBar(context,null,android.R.attr.progressBarStyleHorizontal).apply {
            visibility = View.GONE
            max = 1000
        }
        private var idOnCard = ""
        private var metadata = ""
        private var description = ""
        private val badge = ui.label("", 17, true, DARK).apply { gravity = Gravity.CENTER }
        private val image = ImageView(context).apply {
            visibility = View.GONE
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = ui.shape(0xfffaf7ff.toInt(), 13)
            setPadding(d(4), d(4), d(4), d(4))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val number = ui.label("",13,true,MUTED).apply { gravity = Gravity.CENTER }
        private val paths = ui.label("",11,true,GREEN).apply { gravity = Gravity.CENTER; visibility = View.GONE }
        private val mark = ui.label("★", 17, color = GOLD).apply { gravity = Gravity.CENTER }
        val tile = ui.line().apply {
            id = View.generateViewId()
            setPadding(d(13), 0, d(13), 0)
            visibility = View.INVISIBLE
            remoteTarget()
            setOnClickListener { onPlay(index) }
            put(FrameLayout(context).apply {
                addView(badge, FILL, FILL)
                addView(image, FILL, FILL)
            }, d(49), d(49))
            put(ui.line(true).apply {
                put(title, FILL, d(26))
                put(info, FILL, d(20))
                put(progress,FILL,d(5))
                put(upcoming,FILL,d(18))
            }, 0, FILL, 1f, d(13))
            put(ui.line(true).apply {
                gravity = Gravity.CENTER
                put(number,FILL,d(22))
                put(paths,FILL,d(18))
                put(mark,FILL,d(22))
            },d(38),FILL,gap=d(3))
            onFocusChangeListener = View.OnFocusChangeListener { v, focused ->
                style(v, focused)
                ui.floatFocus(v, focused)
            }
            style(this, false)
        }

        private fun style(v: View, focused: Boolean) {
            v.background = ui.shape(if (focused) GOLD else CARD, 16)
            title.setTextColor(if (focused) DARK else TEXT)
            info.setTextColor(if (focused) DARK else MUTED)
            upcoming.setTextColor(if (focused) DARK else GREEN)
            progress.progressTintList = android.content.res.ColorStateList.valueOf(if(focused) DARK else GOLD)
            paths.setTextColor(if (focused) DARK else GREEN)
            number.setTextColor(if (focused) DARK else MUTED)
            mark.setTextColor(if (focused) DARK else GOLD)
        }

        fun clear() { logos?.unbind(image) }

        fun availability(data:Map<String,Pair<Int,Long>>) {
            if (tile.visibility != View.VISIBLE) return
            val (count,success) = data[idOnCard] ?: (0 to 0L)
            number.text = (if (success > 0) "✓" else "") + number.text.toString().removePrefix("✓")
            paths.text = (if (LiveLanguage.english) "Sources: $count" else "$count منبع").faDigits()
            paths.visibility = if (count > 1) View.VISIBLE else View.GONE
            val detail = listOfNotNull(paths.text.takeIf { count > 1 },
                if (success > 0) liveText("پخش موفق اخیر", "Played recently") else null).joinToString(liveText("، ", ", "))
            if (detail.isNotEmpty()) tile.contentDescription = tile.contentDescription.toString()+liveText("، ", ", ")+detail
        }

        fun display(rows: Map<String,List<Programme>>, now: Long) {
            if (tile.visibility != View.VISIBLE) return
            val data = rows[idOnCard].orEmpty()
            val live = data.firstOrNull { now in it.start until it.end }
            val next = data.firstOrNull { it.start > now }
            info.text = live?.let { (if (LiveLanguage.english) "${(it.end-now+59999)/60000} min  ·  ${it.title}" else "${(it.end-now+59999)/60000} دقیقه  ·  ${it.title}").faDigits() } ?: metadata
            upcoming.visibility = if (next == null) View.GONE else View.VISIBLE
            upcoming.text = next?.let { liveText("بعدی  ·  ", "Next  ·  ") + it.label(now).faDigits() }.orEmpty()
            progress.visibility = if (live == null) View.GONE else View.VISIBLE
            if (live != null) progress.progress = ((now-live.start)*1000/(live.end-live.start)).toInt()
            tile.contentDescription = listOfNotNull(description,live?.title,next?.title).joinToString(liveText("، ", ", "))
        }

        fun bind(c: Channel, favorite: Boolean) {
            idOnCard = c.id
            paths.visibility = View.GONE
            progress.visibility = View.GONE
            upcoming.visibility = View.GONE
            title.text = c.displayName
            val lang = c.langs.substringBefore(',')
            val language = languageNames[lang] ?: lang.uppercase(Locale.ROOT)
            val country = when (c.country) {
                "UK", "GB" -> liveText("بریتانیا", "United Kingdom")
                "US" -> liveText("آمریکا", "United States")
                "AE" -> liveText("امارات", "UAE")
                else -> Locale("", c.country).getDisplayCountry(persian)
            }
            info.text = listOfNotNull(language, country, categories[c.cats.substringBefore(',')])
                .filter { it.isNotBlank() }.joinToString("  ·  ")
            if (c.id.startsWith("m3u:")) info.text = c.cats.ifBlank { liveText("فهرست من", "My list") }
            val words = c.name.split(' ').filter { it.isNotBlank() }
            val initials = if (words.size > 1) words.take(3).joinToString("") { it.take(1) } else c.name.take(2)
            badge.text = when {
                c.name.startsWith("IRIB ") -> c.name.removePrefix("IRIB ").take(2).faDigits()
                words.firstOrNull()?.length == 3 -> words.first().uppercase(Locale.ROOT)
                else -> initials.uppercase(Locale.ROOT)
            }
            badge.background = ui.shape(tints[Math.floorMod(c.id.hashCode(), tints.size)], 13)
            logos?.bind(c.id, image, badge)
            val seen=LanguageSettings.observed(tile.context,c.id)
            if(seen.isNotEmpty()) info.text=seen
            val quality=recentQuality.pictureLabel(c.id)
            if(quality.isNotEmpty()) info.text=quality+"  ·  "+info.text
            metadata = info.text.toString()
            mark.visibility = if (favorite) View.VISIBLE else View.GONE
            tile.contentDescription = listOfNotNull(title.text, info.text, if (favorite) liveText("علاقه‌مندی", "Favorite") else null)
                .joinToString(liveText("، ", ", "))
            description = tile.contentDescription.toString()
        }
    }

    private inner class SearchIcon : View(this@BrowseScreen.context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = GOLD
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = d(2).toFloat()
        }
        override fun onDraw(canvas: Canvas) {
            val unit = width / 20f
            canvas.drawCircle(8 * unit, 8 * unit, 6 * unit, paint)
            canvas.drawLine(13 * unit, 13 * unit, 18 * unit, 18 * unit, paint)
        }
    }

    private val persian get() = LiveLanguage.locale
    private val tints = intArrayOf(GREEN, 0xffffd39b.toInt(), 0xffc6bcff.toInt(), 0xfff0b6d6.toInt(),
        0xffacdafe.toInt(), 0xffccdba5.toInt())
    private val languageNames = mapOf("prd" to liveText("دری","Dari"), "tgk" to liveText("تاجیکی","Tajik"), "fas" to liveText("فارسی", "Persian"), "eng" to liveText("انگلیسی", "English"), "ara" to liveText("عربی", "Arabic"),
        "tur" to liveText("ترکی", "Turkish"), "spa" to liveText("اسپانیایی", "Spanish"), "hin" to liveText("هندی", "Hindi"), "rus" to liveText("روسی", "Russian"),
        "fra" to liveText("فرانسوی", "French"), "ita" to liveText("ایتالیایی", "Italian"), "por" to liveText("پرتغالی", "Portuguese"), "deu" to liveText("آلمانی", "German"),
        "zho" to liveText("چینی", "Chinese"), "kur" to liveText("کردی", "Kurdish"), "aze" to liveText("آذری", "Azerbaijani"), "urd" to liveText("اردو", "Urdu"))
    private val categories = mapOf("news" to liveText("خبری", "News"), "sports" to liveText("ورزشی", "Sports"), "movies" to liveText("فیلم", "Movies"),
        "kids" to liveText("کودک", "Kids"), "music" to liveText("موسیقی", "Music"), "general" to liveText("عمومی", "General"),
        "entertainment" to liveText("سرگرمی", "Entertainment"), "culture" to liveText("فرهنگی", "Culture"), "documentary" to liveText("مستند", "Documentary"))
}
