package ir.kashi.live

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.os.SystemClock
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import android.widget.EditText
import org.json.JSONArray
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

private const val PAGE = 8

/** The catalog can be replaced without overwriting viewer data. No account or background service. */
internal class Library(context: Context) {
    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    private fun load(key: String) = runCatching {
        val array = JSONArray(prefs.getString(key, "[]") ?: "[]")
        MutableList(array.length()) { array.getString(it) }
    }.getOrDefault(mutableListOf())
    val favorites = load("favorites")
    val recent = load("recent")
    var remember: Boolean
        get() = prefs.getBoolean("remember", true)
        set(value) { prefs.edit().putBoolean("remember",value).apply() }
    fun clearRecent() {
        recent.clear()
        save("recent", recent)
    }
    private fun save(key: String, items: List<String>) {
        prefs.edit().putString(key, JSONArray(items).toString()).apply()
    }
    fun toggle(channel: Channel): Boolean {
        val added = !favorites.remove(channel.id)
        if (added) favorites.add(0, channel.id)
        save("favorites", favorites)
        return added
    }
    fun watched(channel: Channel) {
        if (!remember || recent.firstOrNull() == channel.id) return
        recent.remove(channel.id)
        recent.add(0, channel.id)
        if (recent.size > 32) recent.removeAt(recent.lastIndex)
        save("recent", recent)
    }
}

class MainActivity : Activity() {
    private lateinit var ui: TvUi
    private lateinit var root: FrameLayout
    private lateinit var home: BrowseScreen
    private lateinit var library: Library
    private val worker = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var database: Catalog? = null // confined to worker
    private var links: Refresh? = null
    private var updating: AtomicBoolean? = null
    private var lastUpdate = 0L
    private var panel: Panel? = null
    private var countryCodes = emptyList<String>()
    private var searchMs: Long? = null
    private var firstFrameMs: Long? = null
    private var selectedAt = 0L
    private var starts = 0
    private var resultPending = false
    private var count = 0
    private var filter = ""
    private var page = 0
    private var pageRows = emptyList<Channel>()
    private var more = false
    private var selected = 0
    private var keyboard: TvKeyboard? = null
    private var player: PlayerScreen? = null
    private var quick: QuickList? = null
    private var selectionIds: List<String>? = null
    @Volatile private var revision = 0
    private var pendingPlay = false
    private var started = false
    private var ready = false
    internal var prepareScreen: (PlayerScreen) -> Unit = {}

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        ui = TvUi(this)
        library = Library(this)
        root = FrameLayout(this).apply {
            setBackgroundColor(BG)
            layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        home = BrowseScreen(ui, onQuery = {
            if (ready) request(0, debounce = true)
        }, onFilter = {
            filter = it
            request(0)
        }, onPage = { direction -> movePage(direction) },
            onPlay = { index -> activate(index) }, onKeyboard = { openKeyboard() },
            onCountries = ::openCountries, onSettings = ::openSettings,
            onSpeak = if (speechIntent().resolveActivity(packageManager) != null) ::speak else null)
        root.addView(home.view, FILL, FILL)
        setContentView(root)
        immersive()
        filter = state?.getString("filter") ?: ""
        home.input.setText(state?.getString("term") ?: "")
        home.input.setSelection(home.input.length())
        home.input.requestFocus()
        ready = true
        request(state?.getInt("page") ?: 0)
    }

    @Suppress("DEPRECATION")
    private fun immersive() {
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) immersive()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("term", home.input.text.toString())
        outState.putString("filter", filter)
        outState.putInt("page", page)
        super.onSaveInstanceState(outState)
    }

    private fun personalIds() = when (filter) {
        "favorites" -> library.favorites.toList()
        "recent" -> library.recent.toList()
        else -> null
    }

    private data class Batch(val rows: List<Channel>, val total: Int, val streams: List<Source>)

    /** One outstanding revision for typing, navigation and playback. Never apply a stale selection. */
    private fun request(targetPage: Int, play: Int? = null, focus: Int? = null, debounce: Boolean = false) {
        val ticket = ++revision
        val began = SystemClock.elapsedRealtime()
        resultPending = play == null
        if (play != null) selectedAt = began
        val query = home.input.text.toString().trim()
        val scope = filter
        val ids = if (play != null) selectionIds else personalIds()
        pendingPlay = play != null
        val job = Runnable {
            if (revision != ticket) return@Runnable
            worker.execute {
                if (ticket != revision) return@execute
                val result = runCatching {
                    val catalog = database ?: Catalog(applicationContext).also {
                        database = it
                        count = it.count()
                        val codes = it.countries()
                        links = Refresh(applicationContext)
                        val time = links!!.updatedAt()
                        main.post {
                            countryCodes = codes
                            lastUpdate = time
                        }
                    }
                    val offset = targetPage * PAGE
                    val rows = if (ids == null) catalog.search(query, scope, PAGE + 1, offset)
                        else catalog.personal(ids, query, PAGE + 1, offset)
                    val chosen = play?.let { rows.take(PAGE).getOrNull(it) }
                    val sources = if (chosen == null) emptyList() else {
                        val lang = if (scope in listOf("eng", "fas", "tur", "ara")) scope
                            else catalog.preferredLanguage(query)
                        val original = catalog.sources(chosen.id)
                        (links?.sources(chosen.id, original) ?: original).sortedByDescending { it.lang == lang }
                    }
                    Batch(rows, count, sources)
                }
                main.post {
                    if (ticket != revision || isDestroyed) return@post
                    pendingPlay = false
                    resultPending = false
                    val batch = result.getOrNull()
                    if (batch == null) {
                        if (player != null) leavePlayer()
                        home.showError("فهرست باز نشد. فضای خالی دستگاه را بررسی کنید و دوباره تلاش کنید.")
                        return@post
                    }
                    if (targetPage > 0 && batch.rows.isEmpty() && play == null) {
                        request(targetPage - 1, focus = 0)
                        return@post
                    }
                    page = targetPage
                    pageRows = batch.rows.take(PAGE)
                    more = batch.rows.size > PAGE
                    home.render(pageRows, filter, page, more, batch.total, library.favorites.toSet())
                    if (debounce && panel == null) searchMs = SystemClock.elapsedRealtime() - began
                    if (play != null && started && panel == null && keyboard == null) {
                        val channel = pageRows.getOrNull(play) ?: return@post
                        selected = play
                        val live = player ?: newPlayer()
                        live.show(channel, batch.streams)
                    } else if (focus != null && keyboard == null && panel == null && pageRows.isNotEmpty()) {
                        home.focusCard(focus.coerceIn(0, pageRows.lastIndex))
                    }
                }
            }
        }
        if (debounce) main.postDelayed(job, 55) else job.run()
    }

    private fun movePage(step: Int) {
        if (resultPending || panel != null) return
        if ((step > 0 && more) || (step < 0 && page > 0)) request(page + step, focus = 0)
    }

    private fun activate(index: Int) {
        if (keyboard != null || panel != null || resultPending || !started || index !in pageRows.indices) return
        selectionIds = personalIds()
        request(page, play = index)
    }

    private fun changeChannel(step: Int) {
        val next = selected + step
        when {
            next in pageRows.indices -> request(page, play = next)
            next < 0 && page > 0 -> request(page - 1, play = PAGE - 1)
            next >= pageRows.size && more -> request(page + 1, play = 0)
            else -> Toast.makeText(this, "به انتهای فهرست رسیدید", Toast.LENGTH_SHORT).show()
        }
    }

    private fun newPlayer(): PlayerScreen {
        home.view.visibility = View.GONE
        return PlayerScreen(ui, ::leavePlayer, ::changeChannel, { it.id in library.favorites },
            library::toggle, {
                firstFrameMs = SystemClock.elapsedRealtime() - selectedAt
                starts++
                library.watched(it)
            }).also {
            player = it
            it.browseWhilePlaying = ::openQuickList
            prepareScreen(it)
            root.addView(it.view, FILL, FILL)
        }
    }

    private fun leavePlayer() {
        closeQuickList()
        revision++
        pendingPlay = false
        val screen = player ?: return
        player = null
        screen.close()
        root.removeView(screen.view)
        home.view.visibility = View.VISIBLE
        selectionIds = null
        if (filter == "recent" || filter == "favorites") {
            request(if (filter == "recent") 0 else page, focus = if (filter == "recent") 0 else selected)
        } else {
            home.render(pageRows, filter, page, more, count, library.favorites.toSet())
            home.focusCard(selected)
        }
    }

    private fun openQuickList() {
        val screen = player ?: return
        if (quick != null || pendingPlay) return
        val channel = pageRows.getOrNull(selected) ?: return
        val list = QuickList(ui,channel.id,::closeQuickList,
            { pos,index -> request(pos,play=index) },::quickPage)
        screen.browsing(true)
        quick = list
        root.addView(list.view,FILL,FILL)
        list.render(page,pageRows,more)
    }

    private fun quickPage(to: Int) {
        val list = quick ?: return
        val query = home.input.text.toString().trim()
        val ids = selectionIds
        val scope = filter
        worker.execute {
            val db = database ?: return@execute
            val rows = runCatching {
                if (ids != null) db.personal(ids,query,PAGE+1,to*PAGE)
                else db.search(query,scope,PAGE+1,to*PAGE)
            }.getOrDefault(emptyList())
            main.post {
                if (quick === list && !isDestroyed) list.render(to,rows.take(PAGE),rows.size>PAGE)
            }
        }
    }

    private fun closeQuickList() {
        val list = quick ?: return
        quick = null
        root.removeView(list.view)
        player?.browsing(false)
    }

    private fun openPanel(next: Panel) {
        if (pendingPlay) leavePlayer()
        panel = next
        home.view.visibility = View.GONE
        root.addView(next.view, FILL, FILL)
        next.focus()
    }

    private fun closePanel() {
        val old = panel ?: return
        updating?.set(true)
        panel = null
        root.removeView(old.view)
        home.view.visibility = View.VISIBLE
        home.focusFooter(old is CountryPanel)
        if (filter == "recent") request(page)
    }

    private fun openCountries() {
        if (countryCodes.isEmpty()) {
            Toast.makeText(this,"فهرست هنوز آماده نیست",Toast.LENGTH_SHORT).show()
            return
        }
        openPanel(CountryPanel(ui, countryCodes, filter.removePrefix("country:"), { code ->
            closePanel()
            filter = if (code.isEmpty()) "" else "country:$code"
            home.input.text.clear()
            home.input.requestFocus()
            request(0, focus = 0)
        }, ::openKeyboard, ::closePanel))
    }

    private fun openSettings() {
        fun ms(t: Long?) = t?.let { "$it میلی‌ثانیه" } ?: "—"
        val stats = "آخرین جست‌وجو  ${ms(searchMs)}     ·     اولین تصویر  ${ms(firstFrameMs)}     ·     $starts پخش موفق"
        val next = SettingsPanel(ui, library, stats.faDigits(), ::refresh, ::closePanel)
        next.showState(updating != null, lastUpdate)
        openPanel(next)
    }

    private fun refresh(reset: Boolean) {
        val settings = panel as? SettingsPanel ?: return
        updating?.let {
            it.set(true)
            settings.showState(true,lastUpdate,"در حال لغو…")
            return
        }
        val stop = AtomicBoolean(false)
        updating = stop
        settings.showState(true,lastUpdate)
        val app = applicationContext
        // Network work never blocks a search or a transition back to the channel list.
        kotlin.concurrent.thread(name = "catalog-update", isDaemon = true) {
            val result = runCatching {
                Refresh(app).use {
                    if (reset) { it.reset(); 0 } else it.update(stop::get)
                }
            }
            main.post {
                if (isDestroyed || worker.isShutdown) return@post
                worker.execute {
                    links?.close()
                    links = Refresh(app)
                    val time = links!!.updatedAt()
                    main.post completed@{
                        if (isDestroyed) return@completed
                        updating = null
                        lastUpdate = time
                        val message = when {
                            result.isSuccess && reset -> "نسخهٔ اولیه بازگردانده شد"
                            result.isSuccess -> "بررسی انجام شد. ${result.getOrNull()} شبکه با نسخهٔ اولیه تفاوت دارد.".faDigits()
                            stop.get() -> "لغو شد. فهرست قبلی حفظ شد."
                            else -> "دریافت کامل نشد. فهرست قبلی حفظ شد."
                        }
                        (panel as? SettingsPanel)?.showState(false,time,message)
                    }
                }
            }
        }
    }

    private fun speechIntent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"fa-IR")
        .putExtra(RecognizerIntent.EXTRA_PROMPT,"نام شبکه را بگویید")
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1)

    @Suppress("DEPRECATION")
    private fun speak() {
        if (pendingPlay) leavePlayer()
        try {
            startActivityForResult(speechIntent(),72)
        } catch (_: RuntimeException) {
            Toast.makeText(this,"ورودی گفتاری در دسترس نیست",Toast.LENGTH_SHORT).show()
            home.input.requestFocus()
        }
    }

    @Deprecated("Standard activity result callback on TV")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode != 72 || resultCode != RESULT_OK) return
        val text = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() } ?: return
        home.input.setText(text)
        home.input.setSelection(home.input.length())
        request(0,focus = 0)
    }

    private fun openKeyboard(target: EditText = home.input) {
        if (keyboard != null || player != null) return
        if (pendingPlay) leavePlayer()
        val keys = TvKeyboard(ui, target, ::closeKeyboard)
        keyboard = keys
        (panel?.view ?: home.view).visibility = View.INVISIBLE
        root.addView(keys.view, FILL, FILL)
        keys.focusFirst()
    }

    private fun closeKeyboard(results: Boolean) {
        val keys = keyboard ?: return
        keyboard = null
        root.removeView(keys.view)
        (panel as? CountryPanel)?.let {
            it.view.visibility = View.VISIBLE
            if (results) it.focusResults() else it.focus()
            return
        }
        home.view.visibility = View.VISIBLE
        home.input.requestFocus()
        if (results) request(0, focus = 0)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (quick != null) {
            if (event.keyCode == KeyEvent.KEYCODE_GUIDE || event.keyCode == KeyEvent.KEYCODE_MENU) {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) closeQuickList()
                return true
            }
            return super.dispatchKeyEvent(event)
        }
        if (event.keyCode != KeyEvent.KEYCODE_BACK) {
            if (player?.key(event) == true || keyboard?.key(event) == true) return true
            if (player == null && keyboard == null && panel == null && event.action == KeyEvent.ACTION_DOWN) {
                when (event.keyCode) {
                    KeyEvent.KEYCODE_PAGE_DOWN -> { movePage(1); return true }
                    KeyEvent.KEYCODE_PAGE_UP -> { movePage(-1); return true }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    @Deprecated("Back handling on legacy TV boxes")
    override fun onBackPressed() {
        val screen = player
        when {
            keyboard != null -> closeKeyboard(false)
            quick != null -> closeQuickList()
            panel != null -> if (panel?.back() != true) closePanel()
            screen != null -> if (!screen.back()) leavePlayer()
            pendingPlay -> leavePlayer()
            home.input.length() > 0 -> { home.input.text.clear(); home.input.requestFocus() }
            filter.isNotEmpty() || page != 0 -> {
                filter = ""
                home.input.requestFocus()
                request(0)
            }
            else -> finish()
        }
    }

    override fun onStart() { super.onStart(); started = true }

    override fun onStop() {
        started = false
        updating?.set(true)
        if (player != null || pendingPlay) leavePlayer()
        super.onStop()
    }

    override fun onDestroy() {
        revision++
        main.removeCallbacksAndMessages(null)
        player?.close()
        worker.execute { database?.close(); links?.close() }
        worker.shutdown()
        super.onDestroy()
    }
}

