package ir.kashi.live

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.KeyEvent
import android.view.SurfaceView
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import java.util.Locale

/** Full-screen player with separate focus scopes for the picture, actions and source list. */
internal class PlayerScreen(
    private val ui: TvUi,
    private val exit: () -> Unit,
    private val change: (Int) -> Unit,
    private val favorite: (Channel) -> Boolean,
    private val toggleFavorite: (Channel) -> Boolean,
    private val watched: (Channel) -> Unit
) {
    internal var engineFactory: (SurfaceView, (String) -> Unit, (Boolean) -> Unit) -> LiveEngine =
        { surface, status, playing -> Playback(ui.activity, surface, status, playing) }

    private var engine: LiveEngine? = null
    private var closed = false
    private var channel: Channel? = null
    private var sources = emptyList<Source>()
    private var playing = false
    private var hasPicture = false
    private var noted = false
    private var selectedPage = 0

    val view = FrameLayout(ui.activity).apply {
        setBackgroundColor(Color.BLACK)
        layoutDirection = View.LAYOUT_DIRECTION_RTL
    }
    private val surface = SurfaceView(ui.activity).apply {
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val picture = View(ui.activity).apply {
        contentDescription = "نمایش کنترل پخش"
        isFocusable = true
        isFocusableInTouchMode = true
        setOnClickListener { if (panel.isShown) hidePanel() else openPanel() }
    }
    private val status = ui.label("", 18, true).apply {
        gravity = Gravity.CENTER
        background = ui.shape(0xe6251c35.toInt(), 18)
        setPadding(ui.d(26), ui.d(12), ui.d(26), ui.d(12))
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        visibility = View.GONE
    }
    private val panel = ui.line(true).apply {
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.TRANSPARENT, 0xe1191126.toInt(), 0xfc191126.toInt()))
        setPadding(ui.d(32), ui.d(44), ui.d(32), ui.d(24))
        visibility = View.GONE
    }
    private val title = ui.label("", 25, true)
    private val detail = ui.label("", 15, false, MUTED).apply {
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
    }
    private val badge = ui.label("زنده", 14, true, TEXT).apply {
        gravity = Gravity.CENTER
        background = ui.shape(0xffb8324f.toInt(), 9)
    }
    private val peek = ui.label("", 17, true).apply {
        gravity = Gravity.CENTER
        setPadding(ui.d(18), ui.d(6), ui.d(18), ui.d(6))
        background = ui.shape(0xd9251c35.toInt())
        visibility = View.GONE
    }
    private val actions = ui.line()
    private val versions = ui.line().apply { visibility = View.GONE }
    private val play = button("مکث") { engine?.toggle() }
    private val choose = button("منبع پخش") { chooseSource() }
    private val save = button("علاقه‌مندی") { channel?.let { markFavorite(toggleFavorite(it)) } }
    private val dismiss = Runnable { hidePanel() }
    private val dismissPeek = Runnable { peek.visibility = View.GONE }

    init {
        view.addView(surface, FrameLayout.LayoutParams(FILL, FILL, Gravity.CENTER))
        view.addView(picture, FILL, FILL)
        view.addView(status, FrameLayout.LayoutParams(FIT, FIT, Gravity.CENTER))
        view.addView(peek, FrameLayout.LayoutParams(FIT, ui.d(45), Gravity.TOP or Gravity.START).apply {
            topMargin = ui.d(24)
            marginStart = ui.d(32)
        })
        val header = ui.line().apply {
            put(badge, ui.d(58), ui.d(30))
            put(title, 0, FILL, 3f, ui.d(12))
            put(detail, 0, FILL, 2f, ui.d(12))
        }
        panel.put(header, FILL, ui.d(48))
        panel.put(actions, FILL, ui.d(50), gap = ui.d(10))
        panel.put(versions, FILL, ui.d(58), gap = ui.d(10))
        view.addView(panel, FrameLayout.LayoutParams(FILL, FIT, Gravity.BOTTOM))
        with(actions) {
            put(button("فهرست") { exit() }, 0, FILL, 0.9f)
            put(button("شبکهٔ قبلی") { change(-1) }, 0, FILL, 1.1f, ui.d(8))
            put(play, 0, FILL, 1f, ui.d(8))
            put(button("شبکهٔ بعدی") { change(1) }, 0, FILL, 1.1f, ui.d(8))
            put(save, 0, FILL, 1.55f, ui.d(8))
            put(choose, 0, FILL, 1.15f, ui.d(8))
            put(button("تلاش دوباره") { engine?.retry() }, 0, FILL, 1.15f, ui.d(8))
        }
    }

    // Focus changes from Kashi's accessibility remote should keep the menu open just like D-pad input.
    private fun button(text: String, run: () -> Unit) = ui.action(text) {
        if (!closed) {
            resetTimer()
            run()
        }
    }.apply {
        onFocusChangeListener = View.OnFocusChangeListener { _, focused ->
            ui.style(this)
            if (focused) resetTimer()
        }
    }

    fun show(channel: Channel, sources: List<Source>) {
        if (closed) return
        this.channel = channel
        this.sources = sources.distinctBy { it.url }
        title.text = channel.fa.ifBlank { channel.name }
        noted = false
        markFavorite(favorite(channel))
        choose.visibility = if (this.sources.size > 1) View.VISIBLE else View.GONE
        hidePanel()
        peek.text = title.text
        peek.visibility = View.VISIBLE
        view.removeCallbacks(dismissPeek)
        view.postDelayed(dismissPeek, 3_000)
        tune(0)
    }

    private fun markFavorite(marked: Boolean) {
        save.text = if (marked) "★  حذف از علاقه‌ها" else "☆  افزودن به علاقه‌ها"
        ui.style(save, marked)
    }

    private fun tune(index: Int) {
        val preferred = sources.getOrNull(index)
        val ordered = if (preferred == null || index == 0) sources else listOf(preferred) + (sources - preferred)
        val current = engine ?: engineFactory(surface, ::onStatus) { playing = it }.also { engine = it }
        current.start(title.text.toString(), ordered)
    }

    private fun onStatus(message: String) {
        if (closed) return
        hasPicture = message.isEmpty()
        status.text = message
        status.visibility = if (hasPicture) View.GONE else View.VISIBLE
        play.text = if (playing) "مکث" else "پخش"
        badge.text = when {
            hasPicture -> "زنده"
            playing -> "اتصال"
            else -> "توقف"
        }
        detail.text = engine?.activeSource?.let { source ->
            val index = sources.indexOf(source) + 1
            val number = if (index > 0 && sources.size > 1) "منبع " + index.toString().faDigits() else ""
            listOf(number, sourceInfo(source)).filter { it.isNotBlank() }.joinToString("    •    ")
        }.orEmpty()
        if (hasPicture && !noted) {
            noted = true
            channel?.let(watched)
        }
        if (!playing && panel.visibility != View.VISIBLE) openPanel()
        resetTimer()
    }

    private fun resetTimer() {
        view.removeCallbacks(dismiss)
        if (!closed && hasPicture && actions.isShown) view.postDelayed(dismiss, 6_000)
    }

    private fun openPanel() {
        if (closed) return
        peek.visibility = View.GONE
        picture.isFocusable = false
        panel.visibility = View.VISIBLE
        versions.visibility = View.GONE
        actions.visibility = View.VISIBLE
        play.requestFocus()
        resetTimer()
    }

    private fun hidePanel() {
        view.removeCallbacks(dismiss)
        panel.visibility = View.GONE
        versions.visibility = View.GONE
        actions.visibility = View.VISIBLE
        picture.isFocusable = true
        picture.isFocusableInTouchMode = true
        picture.requestFocus()
    }

    private fun sourceInfo(source: Source): String {
        val language = when (source.lang) {
            "fas" -> "فارسی"
            "eng" -> "انگلیسی"
            "ara" -> "عربی"
            "tur" -> "ترکی"
            "fra" -> "فرانسوی"
            "spa" -> "اسپانیایی"
            "deu" -> "آلمانی"
            "rus" -> "روسی"
            "kur" -> "کردی"
            else -> source.lang.uppercase(Locale.ROOT)
        }
        val edition = source.feed.takeUnless { it in setOf("SD", "HD", "FHD", "UHD", "Main") }
        return listOfNotNull(language, source.quality, edition)
            .filter { it.isNotBlank() }.distinct().joinToString("  ·  ")
    }

    private fun chooseSource() {
        val current = sources.indexOf(engine?.activeSource).coerceAtLeast(0)
        versions.visibility = View.VISIBLE
        actions.visibility = View.GONE
        showSources(current / PAGE, current)
    }

    private fun showSources(page: Int, focusIndex: Int) {
        selectedPage = page
        versions.removeAllViews()
        val first = page * PAGE
        versions.put(button("بازگشت") { back() }, ui.d(88), FILL)
        if (page > 0) versions.put(button("قبلی") {
            showSources(selectedPage - 1, first - 1)
        }, ui.d(76), FILL, gap = ui.d(8))
        for (i in first until minOf(first + PAGE, sources.size)) {
            val source = sources[i]
            val name = "منبع " + (i + 1).toString().faDigits()
            val option = button(name + "\n" + sourceInfo(source)) {
                openPanel()
                tune(i)
            }.apply {
                setSingleLine(false)
                maxLines = 2
                ui.style(this, source == engine?.activeSource)
            }
            versions.put(option, 0, FILL, 1f, ui.d(8))
            if (i == focusIndex) option.requestFocus()
        }
        if (first + PAGE < sources.size) versions.put(button("بعدی") {
            showSources(selectedPage + 1, first + PAGE)
        }, ui.d(76), FILL, gap = ui.d(8))
    }

    fun back(): Boolean {
        if (closed || panel.visibility != View.VISIBLE) return false
        if (versions.visibility == View.VISIBLE) {
            openPanel()
            choose.requestFocus()
        } else hidePanel()
        return true
    }

    fun key(event: KeyEvent): Boolean {
        if (closed || event.keyCode == KeyEvent.KEYCODE_BACK) return false
        val hidden = panel.visibility != View.VISIBLE
        if (event.action == KeyEvent.ACTION_DOWN) resetTimer()
        val action: () -> Unit = when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_SPACE -> ({ engine?.toggle() })
            KeyEvent.KEYCODE_MEDIA_PLAY -> ({ if (!playing) engine?.toggle() })
            KeyEvent.KEYCODE_MEDIA_PAUSE, KeyEvent.KEYCODE_MEDIA_STOP -> ({ if (playing) engine?.toggle() })
            KeyEvent.KEYCODE_CHANNEL_UP, KeyEvent.KEYCODE_MEDIA_NEXT -> ({ change(1) })
            KeyEvent.KEYCODE_CHANNEL_DOWN, KeyEvent.KEYCODE_MEDIA_PREVIOUS -> ({ change(-1) })
            KeyEvent.KEYCODE_DPAD_UP -> if (hidden) ({ change(1) }) else return false
            KeyEvent.KEYCODE_DPAD_DOWN -> if (hidden) ({ change(-1) }) else return false
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_LEFT ->
                if (hidden) ({ openPanel() }) else return false
            else -> return false
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) action()
        return true
    }

    fun close() {
        if (closed) return
        closed = true
        view.removeCallbacks(dismissPeek)
        view.removeCallbacks(dismiss)
        engine?.close()
        engine = null
    }

    private companion object {
        const val PAGE = 4
    }
}
