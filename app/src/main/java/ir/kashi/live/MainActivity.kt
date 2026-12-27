package ir.kashi.live

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import org.json.JSONArray
import java.util.concurrent.Executors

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
        if (recent.firstOrNull() == channel.id) return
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
    private var count = 0
    private var filter = ""
    private var page = 0
    private var pageRows = emptyList<Channel>()
    private var more = false
    private var selected = 0
    private var keyboard: TvKeyboard? = null
    private var player: PlayerScreen? = null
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
            onPlay = { index -> activate(index) }, onKeyboard = { openKeyboard() })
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
                    }
                    val offset = targetPage * PAGE
                    val rows = when {
                        ids == null -> catalog.search(query, scope, PAGE + 1, offset)
                        query.isEmpty() -> ids.asSequence().mapNotNull(catalog::channel)
                            .drop(offset).take(PAGE + 1).toList()
                        else -> {
                            val order = ids.withIndex().associate { it.value to it.index }
                            catalog.search(query, "", count).filter { it.id in order }
                                .sortedBy { order[it.id] }.drop(offset).take(PAGE + 1)
                        }
                    }
                    val chosen = play?.let { rows.take(PAGE).getOrNull(it) }
                    val sources = if (chosen == null) emptyList() else catalog.sources(chosen.id)
                        .sortedByDescending { it.lang == scope }
                    Batch(rows, count, sources)
                }
                main.post {
                    if (ticket != revision || isDestroyed) return@post
                    pendingPlay = false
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
                    if (play != null && started) {
                        val channel = pageRows.getOrNull(play) ?: return@post
                        selected = play
                        val live = player ?: newPlayer()
                        live.show(channel, batch.streams)
                    } else if (focus != null && keyboard == null && pageRows.isNotEmpty()) {
                        home.focusCard(focus.coerceIn(0, pageRows.lastIndex))
                    }
                }
            }
        }
        if (debounce) main.postDelayed(job, 55) else job.run()
    }

    private fun movePage(step: Int) {
        if ((step > 0 && more) || (step < 0 && page > 0)) request(page + step, focus = 0)
    }

    private fun activate(index: Int) {
        if (keyboard != null || !started || index !in pageRows.indices) return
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
            library::toggle, library::watched).also {
            player = it
            prepareScreen(it)
            root.addView(it.view, FILL, FILL)
        }
    }

    private fun leavePlayer() {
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

    private fun openKeyboard() {
        if (keyboard != null || player != null) return
        val panel = TvKeyboard(ui, home.input, ::closeKeyboard)
        keyboard = panel
        home.view.visibility = View.INVISIBLE
        root.addView(panel.view, FILL, FILL)
        panel.focusFirst()
    }

    private fun closeKeyboard(results: Boolean) {
        val panel = keyboard ?: return
        keyboard = null
        root.removeView(panel.view)
        home.view.visibility = View.VISIBLE
        home.input.requestFocus()
        if (results) request(0, focus = 0)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_BACK) {
            if (player?.key(event) == true || keyboard?.key(event) == true) return true
            if (player == null && keyboard == null && event.action == KeyEvent.ACTION_DOWN) {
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
        if (player != null || pendingPlay) leavePlayer()
        super.onStop()
    }

    override fun onDestroy() {
        revision++
        main.removeCallbacksAndMessages(null)
        player?.close()
        worker.execute { database?.close() }
        worker.shutdown()
        super.onDestroy()
    }
}

