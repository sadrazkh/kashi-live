package ir.kashi.live

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.content.Context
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

    var jump: ((Int) -> Unit)? = null
    var recall: (() -> Unit)? = null
    private var digits = ""
    private val submit = Runnable {
        val number = digits.toIntOrNull() ?: 0
        digits = ""
        peek.visibility = View.GONE
        if (!closed && number > 0) jump?.invoke(number)
    }
    private val broadcast = ui.label("",15,true,GREEN).apply { visibility = View.GONE }
    private val format = ui.label("",14,true,GOLD).apply {
        gravity = Gravity.CENTER
        textDirection = View.TEXT_DIRECTION_LTR
    }
    private var position = 0
    private var currentProgramme:Programme? = null
    var schedule: ((Channel) -> Unit)? = null
    private var engine: LiveEngine? = null
    private var closed = false
    private var channel: Channel? = null
    private var sources = emptyList<Source>()
    private var playing = false
    private var hasPicture = false
    private var noted = false
    private val health = SourceHealth(ui.activity.applicationContext)
    private var selectedPage = 0
    private val sourceActions = ui.line().apply { visibility = View.GONE }
    var browseWhilePlaying: (() -> Unit)? = null
    private var browsing = false
    private val prefs = ui.activity.getSharedPreferences("video", Context.MODE_PRIVATE)
    private val qualityChoices=QualityChoices(prefs)
    private var limit=VideoLimit.AUTO
    private var localChoice=false
    private var displayedHeights=emptyList<Int>()
    private var shortcut=false
    private val qualityKey=button(liveText("کیفیت","Quality")) {
        shortcut=true
        view.removeCallbacks(dismiss)
        sourceActions.visibility=View.GONE
        actions.visibility=View.GONE
        versions.visibility=View.VISIBLE
        openOptions(Layer.LIMIT)
    }
    private enum class Layer { NORMAL, SOURCES, SETTINGS, LIMIT, AUDIO, SUBTITLES }
    private var layer = Layer.NORMAL

    val view = FrameLayout(ui.activity).apply {
        setBackgroundColor(Color.BLACK)
        layoutDirection = LiveLanguage.direction
    }
    private val surface = SurfaceView(ui.activity).apply {
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
    }
    private val picture = View(ui.activity).apply {
        contentDescription = liveText("نمایش کنترل پخش", "Show controls")
        isFocusable = true
        isFocusableInTouchMode = true
        setOnClickListener { if (checking) endChecks(false) else if (panel.isShown) hidePanel() else openPanel() }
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
    private val progress=android.widget.ProgressBar(ui.activity,null,android.R.attr.progressBarStyleHorizontal).apply {
        max=1000
        progressTintList=android.content.res.ColorStateList.valueOf(GREEN)
        visibility=View.GONE
    }
    private val streamLine=ui.label("",14,color=MUTED)
    private fun refreshDetails() {
        val now=System.currentTimeMillis()
        val event=currentProgramme?.takeIf { now in it.start until it.end }
        progress.visibility=if(event==null) View.GONE else View.VISIBLE
        if(event!=null) progress.progress=((now-event.start)*1000L/(event.end-event.start)).toInt()
        val rate=engine?.downloadRate.orEmpty()
        val video=engine?.videoInfo.orEmpty()
        val height=engine?.resolution?.substringAfter('×',"")?.toIntOrNull()
        val actual=height?.let { (it.toString()+"p "+qualityBadge(it)).trim() }
        qualityKey.text=liveText("کیفیت","Quality") + if (actual==null) "" else "  ·  $actual"
        val policy=if (height==null) null else {
            val requested=liveText("انتخاب","Mode")+"  "+limit.label
            if (layer==Layer.NORMAL) requested else "$requested  ·  $actual"
        }
        streamLine.text=listOfNotNull(
            policy,
            video.takeIf { it.isNotBlank() },
            if(video.isEmpty() && rate.isNotEmpty()) liveText("آخرین دریافت  ","Last download  ")+rate else null,
            engine?.selectedLanguages?.takeIf { it.isNotBlank() }
        ).joinToString("  ·  ")
        streamLine.visibility=if(streamLine.text.isBlank()) View.GONE else View.VISIBLE
    }
    private val detail = ui.label("", 15, false, MUTED).apply {
        gravity = Gravity.END or Gravity.CENTER_VERTICAL
    }
    private val badge = ui.label(liveText("زنده", "Live"), 14, true, TEXT).apply {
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
    private val recordKey = button(liveText("ضبط", "Record")) { record() }
    fun recording(active: Boolean) {
        recordKey.text = if (active) liveText("● ضبط", "● REC") else liveText("ضبط", "Record")
        recordKey.contentDescription = if (active) liveText("ضبط فعال است", "Recording in progress") else recordKey.text
    }
    private val settings = button(liveText("تنظیمات", "Settings")) { openSettings() }
    private val help = ui.label("", 15, false, TEXT).apply {
        gravity = Gravity.CENTER
        visibility = View.GONE
    }
    private val caption = ui.label("", 20, true, Color.WHITE).apply {
        gravity = Gravity.CENTER
        setSingleLine(false)
        maxLines = 3
        background = ui.shape(0xbb000000.toInt(), 6)
        setPadding(ui.d(12), ui.d(2), ui.d(12), ui.d(2))
        visibility = View.GONE
    }
    var pickCaption:(()->Unit)?=null
    private var resumeSource=0
    private var picker=false
    private val captions=CaptionOverlay(ui,caption,{ !closed && panel.visibility!=View.VISIBLE && !browsing },{engine})
    private val versions = ui.line().apply { visibility = View.GONE }
    private val play = button(liveText("مکث", "Pause")) { engine?.toggle() }
    private val choose = button(liveText("منبع پخش", "Source")) { chooseSource() }
    private val save = button(liveText("علاقه‌مندی", "Favorite")) { channel?.let { markFavorite(toggleFavorite(it)) } }
    private val dismiss = Runnable { hidePanel() }
    private val dismissPeek = Runnable { peek.visibility = View.GONE }

    init {
        view.addView(surface, FrameLayout.LayoutParams(FILL, FILL, Gravity.CENTER))
        view.addView(caption, FrameLayout.LayoutParams(FIT, FIT, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = ui.d(34)
            leftMargin = ui.d(42)
            rightMargin = ui.d(42)
        })
        captions.style()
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
            put(button(liveText("جدول پخش", "TV guide")) { channel?.let { schedule?.invoke(it) } }, ui.d(112),ui.d(40),gap=ui.d(8))
            put(button(liveText("مرور شبکه‌ها", "Browse channels")) { browseWhilePlaying?.invoke() }, ui.d(140),ui.d(40),gap=ui.d(12))
        }
        panel.put(header, FILL, ui.d(48))
        panel.put(ui.line().apply {
            put(qualityKey,ui.d(161),FILL)
            put(format,ui.d(135),FILL)
            put(recordKey.also { recording(RecordService.running != null) },ui.d(88),FILL,gap=ui.d(6))
            put(button(liveText("بازپخش", "Timeshift")) { replay() },ui.d(100),FILL,gap=ui.d(6))
            put(broadcast,0,FILL,1f,ui.d(8))
            put(button(liveText("آخرین شبکه", "Last channel")) { recall?.invoke() },ui.d(136),FILL,gap=ui.d(10))
        },FILL,ui.d(36))
        panel.put(progress,FILL,ui.d(6))
        panel.put(streamLine,FILL,ui.d(24))
        panel.put(help, FILL, ui.d(34))
        panel.put(actions, FILL, ui.d(50), gap = ui.d(10))
        panel.put(sourceActions,FILL,ui.d(40),gap=ui.d(8))
        panel.put(versions, FILL, ui.d(73), gap = ui.d(10))
        view.addView(panel, FrameLayout.LayoutParams(FILL, FIT, Gravity.BOTTOM))
        with(actions) {
            put(button(liveText("فهرست", "List")) { exit() }, 0, FILL, 0.9f)
            put(button(liveText("شبکهٔ قبلی", "Previous channel")) { change(-1) }, 0, FILL, 1.1f, ui.d(8))
            put(play, 0, FILL, 1f, ui.d(8))
            put(button(liveText("شبکهٔ بعدی", "Next channel")) { change(1) }, 0, FILL, 1.1f, ui.d(8))
            put(save, 0, FILL, 1.55f, ui.d(8))
            put(choose, 0, FILL, 1.15f, ui.d(8))
            put(button(liveText("تلاش دوباره", "Retry")) { engine?.retry() }, 0, FILL, 1.15f, ui.d(8))
            put(settings, 0, FILL, 1f, ui.d(8))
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

    private fun replay() {
        val live=engine ?: return
        val capture=live.shift
        val dialog=android.app.AlertDialog.Builder(ui.activity)
        if(capture==null) {
            dialog.setTitle(liveText("بازپخش موقت روی حافظهٔ داخلی", "Temporary timeshift on internal storage"))
                .setItems(arrayOf(liveText("۵ دقیقه", "5 min"),liveText("۱۵ دقیقه", "15 min"),liveText("۳۰ دقیقه", "30 min"),liveText("۶۰ دقیقه", "60 min"))) { _,index ->
                    if(!closed) live.timeShift(listOf(5,15,30,60)[index])
                }
                .setNegativeButton(liveText("بازگشت", "Back"),null).show()
        } else {
            val seconds=(capture.window?.length ?: 0L)/1000
            val size=(capture.window?.bytes ?: 0L)/MIB
            dialog.setTitle((if (LiveLanguage.english) "Timeshift  ·  ${seconds/60} min ${seconds%60} sec  ·  $size MB" else "بازپخش  ·  ${seconds/60} دقیقه و ${seconds%60} ثانیه  ·  $size مگابایت").faDigits())
                .setItems(arrayOf(liveText("۳۰ ثانیه عقب", "Back 30 sec"),liveText("۳۰ ثانیه جلو", "Forward 30 sec"),liveText("بازگشت به زنده", "Go live"),liveText("ذخیرهٔ بازپخش", "Save timeshift"),liveText("خاموش و پاک کردن بازپخش", "Stop and clear timeshift"))) { _,i ->
                    if(!closed && live.shift===capture) when(i) {
                        0 -> live.rewind(-30000)
                        1 -> live.rewind(30000)
                        2 -> live.rewind(0)
                        3 -> channel?.let { capture.save(it) }
                        4 -> live.timeShift(0)
                    }
                }.setNegativeButton(liveText("بازگشت", "Back"),null).show()
        }
    }

    private fun record() {
        val c = channel ?: return
        RecordPrompt.show(ui.activity,c,currentProgramme,engine?.activeSource)
    }

    fun details(id: String, events: List<Programme>) {
        if (closed || channel?.id != id) return
        val now = System.currentTimeMillis()
        val live = events.firstOrNull { now in it.start until it.end }
        currentProgramme = live
        refreshDetails()
        val next = events.firstOrNull { it.start > now }
        broadcast.text = listOfNotNull(live?.let { (if (LiveLanguage.english) "${it.title}  ·  ${(it.end-now+59999)/60000} min left" else "${it.title}  ·  ${(it.end-now+59999)/60000} دقیقه مانده") },
            next?.let { (if (LiveLanguage.english) "Next  ·  ${it.title}" else "بعدی  ·  ${it.title}") }).joinToString("       ").faDigits()
        broadcast.visibility = if (broadcast.text.isBlank()) View.INVISIBLE else View.VISIBLE
    }

    private fun refreshFormat(size:String) {
        format.text = listOfNotNull(if (position > 0) position.toString().faDigits() else null,
            size.takeIf { it.isNotBlank() }).joinToString("  ·  ")
    }

    fun show(channel: Channel, sources: List<Source>, number:Int = 0) {
        if (closed) return
        view.removeCallbacks(submit)
        digits = ""
        position = number
        refreshFormat("")
        broadcast.visibility = View.INVISIBLE
        currentProgramme = null
        progress.visibility=View.GONE
        captions.reset()
        this.channel = channel
        limit=qualityChoices.current(channel.id)
        this.sources = sources.distinctBy { it.url }
        title.text = channel.displayName
        noted = false
        markFavorite(favorite(channel))
        choose.visibility = if (this.sources.size > 1) View.VISIBLE else View.GONE
        hidePanel()
        peek.text = (if (number>0) number.toString().faDigits()+"    " else "") + title.text
        peek.visibility = View.VISIBLE
        view.removeCallbacks(dismissPeek)
        view.postDelayed(dismissPeek, 3_000)
        tune(0)
    }

    private fun markFavorite(marked: Boolean) {
        save.text = if (marked) liveText("★  حذف از علاقه‌ها", "★  Remove favorite") else liveText("☆  افزودن به علاقه‌ها", "☆  Add favorite")
        ui.style(save, marked)
    }

    private fun tune(index: Int) {
        val preferred = sources.getOrNull(index)
        val ordered = if (preferred == null || index == 0) sources else listOf(preferred) + (sources - preferred)
        val current = engine ?: engineFactory(surface, ::onStatus) { playing = it }.also { live ->
            engine = live
            live.onResolution {
                if (!closed && live===engine) {
                    refreshFormat(it)
                    if(panel.isShown) {
                        if (layer==Layer.LIMIT && displayedHeights!=live.heights)
                            openOptions(Layer.LIMIT,keepScope=true)
                        else refreshDetails()
                    }
                }
            }
            live.onVerified { source,ms,stalls,audio ->
                if (checking && source == sources.getOrNull(checkIndex)) {
                    val size = if (audio) liveText("فقط صدا", "Audio only") else live.resolution.ifBlank { liveText("تصویر", "Video") }
                    finishCheck((if (LiveLanguage.english) "$size  ·  $ms ms  ·  Stalls: $stalls" else "$size  ·  $ms میلی‌ثانیه  ·  $stalls وقفه").faDigits())
                }
            }
            live.onDiscontinuity { if(!closed && engine===live) captions.rebase() }
            live.onCaption { text -> if (!closed && engine===live) captions.cue(text) }
        }
        current.station(channel?.id.orEmpty())
        current.quality(limit)
        captions.rebase()
        current.start(title.text.toString(), ordered)
    }

    private fun onStatus(message: String) {
        if (closed) return
        hasPicture = message.isEmpty()
        refreshDetails()
        refreshFormat(engine?.resolution.orEmpty())
        status.text = message
        status.visibility = if (hasPicture) View.GONE else View.VISIBLE
        play.text = if (playing) liveText("مکث", "Pause") else liveText("پخش", "Play")
        badge.text = when {
            hasPicture && engine?.shift!=null -> liveText("مرور", "Browse")
            hasPicture -> liveText("زنده", "Live")
            playing -> liveText("اتصال", "Connect")
            else -> liveText("توقف", "Stop")
        }
        detail.text = engine?.activeSource?.let { source ->
            val index = sources.indexOf(source) + 1
            val number = if (index > 0 && sources.size > 1) (if (LiveLanguage.english) "Source $index of ${sources.size}" else "منبع $index از ${sources.size}").faDigits() else ""
            listOf(number, sourceInfo(source.copy(quality=""))).filter { it.isNotBlank() }.joinToString("    •    ")
        }.orEmpty()
        if (checking) {
            if (!playing) finishCheck(liveText("پخش ناموفق", "Playback failed"))
            return
        }
        if (layer == Layer.SOURCES && !sourceActions.hasFocus()) currentActions()
        if (hasPicture && !noted) {
            noted = true
            channel?.let(watched)
        }
        if (!playing && !browsing && panel.visibility != View.VISIBLE) openPanel()
        resetTimer()
    }

    private fun resetTimer() {
        view.removeCallbacks(dismiss)
        if (!closed && hasPicture && actions.isShown) view.postDelayed(dismiss, 6_000)
    }

    private fun openPanel() {
        if (closed) return
        layer = Layer.NORMAL
        shortcut=false
        qualityKey.visibility=View.VISIBLE
        sourceActions.visibility = View.GONE
        help.visibility = View.GONE
        caption.visibility = View.GONE
        peek.visibility = View.GONE
        picture.isFocusable = false
        refreshDetails()
        panel.visibility = View.VISIBLE
        versions.visibility = View.GONE
        actions.visibility = View.VISIBLE
        play.requestFocus()
        resetTimer()
    }

    private fun hidePanel() {
        view.removeCallbacks(dismiss)
        layer = Layer.NORMAL
        shortcut=false
        qualityKey.visibility=View.VISIBLE
        sourceActions.visibility = View.GONE
        help.visibility = View.GONE
        if (caption.text.isNotBlank()) caption.visibility = View.VISIBLE
        panel.visibility = View.GONE
        versions.visibility = View.GONE
        actions.visibility = View.VISIBLE
        picture.isFocusable = true
        picture.isFocusableInTouchMode = true
        picture.requestFocus()
    }

    fun browsing(enabled: Boolean) {
        browsing = enabled
        if (enabled) {
            hidePanel()
            view.descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
            view.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        } else {
            view.descendantFocusability = android.view.ViewGroup.FOCUS_AFTER_DESCENDANTS
            view.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
            if (playing) picture.requestFocus() else openPanel()
        }
    }

    private fun sourceInfo(source: Source): String {
        val language = when (source.lang) {
            "fas" -> liveText("فارسی", "Persian")
            "eng" -> liveText("انگلیسی", "English")
            "ara" -> liveText("عربی", "Arabic")
            "tur" -> liveText("ترکی", "Turkish")
            "fra" -> liveText("فرانسوی", "French")
            "spa" -> liveText("اسپانیایی", "Spanish")
            "deu" -> liveText("آلمانی", "German")
            "rus" -> liveText("روسی", "Russian")
            "kur" -> liveText("کردی", "Kurdish")
            else -> source.lang.uppercase(Locale.ROOT)
        }
        val edition = source.feed.takeUnless { it in setOf("SD", "HD", "FHD", "UHD", "Main") }
        return listOfNotNull(language, source.quality, edition)
            .filter { it.isNotBlank() }.distinct().joinToString("  ·  ")
    }

    private var checking = false
    private var checkIndex = 0
    private var restoreIndex = 0
    private val results = mutableListOf<String>()
    private val checkTimeout = Runnable { if (checking) finishCheck(liveText("پخش پایدار تأیید نشد", "Stable playback unconfirmed")) }
    private fun checkSources() {
        if (checking || closed || sources.isEmpty()) return
        restoreIndex = sources.indexOf(engine?.activeSource).coerceAtLeast(0)
        checkIndex=0
        results.clear()
        checking=true
        hidePanel()
        trySource()
    }
    private fun trySource() {
        if (!checking || closed) return
        peek.visibility = View.VISIBLE
        peek.text = (if (LiveLanguage.english) "Testing source ${checkIndex+1} of ${sources.size}    ·    Back to stop" else "آزمایش منبع ${checkIndex+1} از ${sources.size}    ·    بازگشت برای توقف").faDigits()
        view.removeCallbacks(dismissPeek)
        view.postDelayed(checkTimeout,30_000)
        engine?.start(title.text.toString(),listOf(sources[checkIndex]))
    }
    private fun finishCheck(result:String) {
        if (!checking || checkIndex != results.size) return
        results.add((if (LiveLanguage.english) "Source ${checkIndex+1}   " else "منبع ${checkIndex+1}   ").faDigits()+result)
        view.removeCallbacks(checkTimeout)
        view.post {
            if (checking && !closed) {
                checkIndex++
                if (checkIndex < sources.size) trySource() else endChecks(true)
            }
        }
    }
    private fun endChecks(show:Boolean) {
        checking=false
        view.removeCallbacks(checkTimeout)
        peek.visibility=View.GONE
        tune(restoreIndex)
        if (show) android.app.AlertDialog.Builder(ui.activity).setTitle(liveText("نتیجهٔ آزمایش پخش", "Playback test"))
            .setItems(results.toTypedArray()) { _,index -> if (!closed) tune(index) }
            .setNegativeButton(liveText("بازگشت", "Back"),null).show()
    }

    private fun currentActions() {
        sourceActions.removeAllViews()
        val id = channel?.id ?: return
        val source = engine?.activeSource ?: return
        val index = sources.indexOf(source)
        if (index < 0) return
        val last = health.lastSuccess(listOf(source))
        val clock = if (last == 0L) liveText("بدون سابقهٔ موفق", "No successful playback") else liveText("آخرین پخش موفق  ", "Last success  ") +
            java.time.Instant.ofEpochMilli(last).atZone(java.time.ZoneId.systemDefault())
                .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm",Locale.ROOT))
        sourceActions.visibility = View.VISIBLE
        val successful=sources.distinctBy { it.url }.count { health.recentSuccess(listOf(it)) }
        val tested=RecordProbe.verified(ui.activity,source.url)
        val other=sources.any { it!=source && it.feed==source.feed && it.lang==source.lang && RecordProbe.verified(ui.activity,it.url) }
        val evidence=when { tested -> liveText("نمونهٔ ضبط موفق", "Recording sample passed");other -> liveText("نمونهٔ پشتیبان موفق", "Backup sample passed");else -> clock }
        sourceActions.put(ui.label((if (LiveLanguage.english) "Source ${index+1} of ${sources.size}   ·   $evidence   ·   Played in last day: $successful" else "منبع ${index+1} از ${sources.size}   ·   $evidence   ·   موفق در روز اخیر  $successful").faDigits(),14,true,GREEN),0,FILL,1f)
        sourceActions.put(button(liveText("آزمایش منابع", "Test sources")) {
            android.app.AlertDialog.Builder(ui.activity).setTitle(liveText("آزمایش پخش روی این دستگاه", "Test playback on this device"))
                .setMessage(liveText("منابع یکی‌یکی پخش می‌شوند. برای هر منبع تا ۲۳ ثانیه زمان و اینترنت مصرف می‌شود.", "Tests each source in sequence. Uses data for up to 23 seconds per source."))
                .setNegativeButton(liveText("بازگشت", "Back"),null).setPositiveButton(liveText("شروع", "Start")) { _,_ -> checkSources() }.show()
        },ui.d(138),FILL,gap=ui.d(6))
        val pin = health.preferred(id,source)
        sourceActions.put(button(if (pin) liveText("لغو اولویت", "Clear preference") else liveText("اولویت دادن", "Prefer")) {
            if (engine?.activeSource != source) { chooseSource(); return@button }
            val ok = health.togglePin(id,source)
            currentActions()
            sourceActions.getChildAt(2)?.requestFocus()
            help.text = when {
                !ok -> liveText("برای ذخیرهٔ انتخاب، سابقهٔ پخش را فعال کنید.", "Enable watch history to save your choice.")
                pin -> liveText("اولویت این منبع برداشته شد.", "Source preference removed.")
                else -> liveText("این منبع برای پخش بعدی در همین زبان و نسخه در اولویت است.", "Preferred for subsequent playback in this language and edition.")
            }
            help.visibility = View.VISIBLE
        },ui.d(143),FILL)
        sourceActions.put(button(liveText("گزارش خرابی", "Report issue")) {
            if (engine?.activeSource != source) { chooseSource(); return@button }
            health.report(id,source)
            val alternate = sources.indexOfFirst { it.url != source.url && it.lang == source.lang && it.feed == source.feed }
            val note = if (alternate < 0) liveText("منبع جایگزین هم‌زبان پیدا نشد", "No backup in the same language") else liveText("تلاش با منبع جایگزین", "Try backup")
            android.widget.Toast.makeText(ui.activity,note,android.widget.Toast.LENGTH_SHORT).show()
            openPanel()
            if (alternate >= 0) tune(alternate)
        },ui.d(156),FILL,gap=ui.d(8))
    }

    private fun chooseSource() {
        currentActions()
        layer = Layer.SOURCES
        qualityKey.visibility=View.GONE
        val current = sources.indexOf(engine?.activeSource).coerceAtLeast(0)
        versions.visibility = View.VISIBLE
        actions.visibility = View.GONE
        showSources(current / PAGE, current)
    }

    private fun showSources(page: Int, focusIndex: Int) {
        selectedPage = page
        versions.removeAllViews()
        val first = page * PAGE
        versions.put(button(liveText("بازگشت", "Back")) { back() }, ui.d(88), FILL)
        if (page > 0) versions.put(button(liveText("قبلی", "Previous")) {
            showSources(selectedPage - 1, first - 1)
        }, ui.d(76), FILL, gap = ui.d(8))
        for (i in first until minOf(first + PAGE, sources.size)) {
            val source = sources[i]
            val name = listOf(liveText("منبع ", "Source ") + (i + 1).toString().faDigits(),if (health.manualOnly(source)) liveText("آزمون دستی", "Manual test") else health.evidence(source))
                .filter { it.isNotEmpty() }.joinToString(" · ")
            val host = if (channel?.id?.startsWith("m3u:") == true) null
                else runCatching { java.net.URI(source.url).host }.getOrNull()
            val option = button(listOfNotNull(name,sourceInfo(source),host).joinToString("\n")) {
                val replay = engine?.shift
                val station = channel
                fun switch() {
                    if (!closed && channel == station) {
                        openPanel()
                        tune(i)
                    }
                }
                if (replay != null && station != null && (replay.window?.length ?: 0) > 0) {
                    android.app.AlertDialog.Builder(ui.activity)
                        .setTitle(liveText("بازپخش پیش از تغییر منبع ذخیره شود؟", "Save timeshift before switching sources?"))
                        .setPositiveButton(liveText("ذخیره و تغییر", "Save and switch")) { _,_ ->
                            if (!closed && engine?.shift === replay && channel == station) {
                                if (replay.save(station)) switch()
                            }
                        }
                        .setNeutralButton(liveText("فقط تغییر منبع", "Switch only")) { _,_ -> switch() }
                        .setNegativeButton(liveText("بازگشت", "Back"),null).show()
                } else switch()
            }.apply {
                setSingleLine(false)
                maxLines = 3
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,ui.d(13).toFloat())
                ui.style(this, source == engine?.activeSource)
            }
            versions.put(option, 0, FILL, 1f, ui.d(8))
            if (i == focusIndex) option.requestFocus()
        }
        if (first + PAGE < sources.size) versions.put(button(liveText("بعدی", "Next")) {
            showSources(selectedPage + 1, first + PAGE)
        }, ui.d(76), FILL, gap = ui.d(8))
    }

    private fun openSettings(focus: Layer = Layer.LIMIT, info: String = "") {
        view.removeCallbacks(dismiss)
        layer = Layer.SETTINGS
        qualityKey.visibility=View.GONE
        actions.visibility = View.GONE
        versions.visibility = View.VISIBLE
        versions.removeAllViews()
        help.text = info.ifEmpty { liveText("انتخاب صدا و زیرنویس برای هر شبکه ذخیره می‌شود.", "Audio and subtitle choices are saved per channel.") }
        help.visibility = View.VISIBLE
        versions.put(button(liveText("بازگشت", "Back")) { back() }, ui.d(112), FILL)
        listOf(
            Layer.LIMIT to (if (LiveLanguage.english) "Quality  ·  ${limit.label}" else "کیفیت  ·  ${limit.label}"),
            Layer.AUDIO to liveText("زبان صدا", "Audio language"),
            Layer.SUBTITLES to liveText("زیرنویس", "Subtitles")
        ).forEach { (item, label) ->
            val tab = button(label) { openOptions(item) }
            versions.put(tab, 0, FILL, 1f, ui.d(12))
            if (focus == item) tab.requestFocus()
        }
        versions.put(button(liveText("هماهنگی صدا", "Audio sync")) {
            LanguageSettings.timing(ui.activity) { engine?.timing(it) }
        },0,FILL,1f,ui.d(8))
    }

    private fun returnFromOptions(item:Layer) {
        if (item==Layer.LIMIT && shortcut) { openPanel(); qualityKey.requestFocus() }
        else openSettings(item)
    }

    private fun openOptions(item: Layer,keepScope:Boolean=false) {
        val id=channel?.id.orEmpty()
        val heights=engine?.heights.orEmpty()
        val available = when (item) {
            Layer.LIMIT -> {
                if (!keepScope) localChoice=qualityChoices.custom(id)
                displayedHeights=heights
                qualityKey.visibility=View.GONE
                fun applyChoice(value:VideoLimit?) {
                    if (closed || channel?.id!=id) return
                    qualityChoices.save(id,value,localChoice)
                    limit=qualityChoices.current(id)
                    engine?.quality(limit)
                    refreshDetails()
                }
                buildList {
                    add(StreamOption(VideoLimit.AUTO.label,limit==VideoLimit.AUTO) { applyChoice(VideoLimit.AUTO) })
                    if (heights.size>1) add(StreamOption(VideoLimit.SAVE.label,limit==VideoLimit.SAVE) { applyChoice(VideoLimit.SAVE) })
                    for (h in heights) {
                        val value=VideoLimit(h)
                        val label=(value.label+" "+qualityBadge(h)).trim()
                        add(StreamOption(label,value==limit) {
                            if (h in engine?.heights.orEmpty()) applyChoice(value)
                            else ui.activity.note(liveText("کیفیت‌های منبع تغییر کرد","Source qualities changed"))
                        })
                    }
                    if (qualityChoices.custom(id)) add(StreamOption(liveText("پیش‌فرض برنامه","Use default"),false) { applyChoice(null) })
                }
            }
            else -> engine?.options(item == Layer.SUBTITLES).orEmpty()
        }
        val options=if(item==Layer.SUBTITLES && pickCaption!=null) {
            val builtIn=available.ifEmpty { listOf(StreamOption(liveText("خاموش", "Off"),true) {}) }
            val choices=builtIn.map { option ->
                StreamOption(option.label,option.active && !captions.external) {
                    captions.reset()
                    option.select()
                }
            }
            choices+listOf(StreamOption(liveText("فایل زیرنویس", "Subtitle file"),captions.external) { selectFile() },
                StreamOption(liveText("ظاهر و زمان", "Style & timing"),false) { captions.settings() })
        } else available
        if (options.isEmpty()) {
            help.text = if (item == Layer.SUBTITLES) liveText("برای این پخش زیرنویس متنی موجود نیست.", "No text subtitles available.")
                else liveText("در حال حاضر صدای قابل انتخاب موجود نیست.", "No selectable audio available.")
            help.announceForAccessibility(help.text)
            return
        }
        layer = item
        help.text = when (item) {
            Layer.LIMIT -> when {
                heights.isEmpty() -> liveText("هنوز کیفیتی برای انتخاب گزارش نشده است.","No selectable video sizes reported yet.")
                heights.size==1 -> liveText("این منبع فقط یک کیفیت دارد.","This source has one video quality.")
                else -> liveText("ابتدا محدودهٔ ذخیره و سپس کیفیت تصویر را انتخاب کنید.","Choose where to save the setting, then select a quality.")
            }
            Layer.AUDIO -> liveText("صدای این پخش را انتخاب کنید.", "Select audio for this stream.")
            else -> if(pickCaption!=null && available.size<=2) liveText("مسیر متنی شناسایی نشد. می‌توانید فایل SRT یا VTT باز کنید.", "No text tracks found. Open an SRT or VTT file.")
                else liveText("زیرنویس متنی این پخش را انتخاب کنید.", "Choose text subtitles for this stream.")
        }
        val size = PAGE
        help.visibility=View.VISIBLE
        refreshDetails()
        fun show(index: Int) {
            versions.removeAllViews()
            val first = index / size * size
            versions.put(button(liveText("بازگشت", "Back")) { back() }, ui.d(88), FILL)
            if (item==Layer.LIMIT) {
                fun scope()=if (localChoice) liveText("فقط این شبکه","This channel") else liveText("همهٔ شبکه‌ها","All channels")
                lateinit var scopeKey:TextView
                scopeKey=button(scope()) {
                    localChoice=!localChoice
                    scopeKey.text=scope()
                    ui.style(scopeKey,localChoice)
                }
                ui.style(scopeKey,localChoice)
                versions.put(scopeKey,ui.d(134),FILL,gap=ui.d(8))
            }
            if (first > 0) versions.put(button(liveText("قبلی", "Previous")) { show(first - 1) }, ui.d(76), FILL, gap = ui.d(8))
            for (i in first until minOf(first + size, options.size)) {
                val option = options[i]
                val key = button(option.label) {
                    option.select()
                    if (!picker && panel.visibility==View.VISIBLE) returnFromOptions(item)
                }
                ui.style(key, option.active)
                versions.put(key, 0, FILL, 1f, ui.d(8))
                if (i == index) key.requestFocus()
            }
            if (first + size < options.size) versions.put(button(liveText("بعدی", "Next")) {
                show(first + size)
            }, ui.d(76), FILL, gap = ui.d(8))
        }
        show(options.indexOfFirst { it.active }.coerceAtLeast(0))
    }

    private fun selectFile() {
        if (preparePicker()) pickCaption?.invoke()
    }

    fun preparePicker(): Boolean {
        if(closed || picker) return false
        if(engine?.shift!=null) {
            ui.activity.note(liveText("ابتدا بازپخش موقت را متوقف کنید", "Stop timeshift first"))
            return false
        }
        picker=true
        resumeSource=sources.indexOf(engine?.activeSource).coerceAtLeast(0)
        return true
    }

    fun pausePicker() {
        if(!picker || closed) return
        engine?.close()
        engine=null
        captions.rebase()
    }

    fun finishPicker(file:LocalCaptions?) {
        if(!picker || closed) return
        picker=false
        if(engine==null) tune(resumeSource)
        if(file!=null) {
            captions.reset(file)
            ui.activity.note(liveText("شروع فایل از این لحظه", "Start the file here"))
        }
        hidePanel()
    }

    fun back(): Boolean {
        if (checking) { endChecks(false);return true }
        if (digits.isNotEmpty()) {
            view.removeCallbacks(submit)
            digits = ""
            peek.visibility = View.GONE
            return true
        }
        if (closed || panel.visibility != View.VISIBLE) return false
        when (layer) {
            Layer.LIMIT, Layer.AUDIO, Layer.SUBTITLES -> returnFromOptions(layer)
            Layer.SETTINGS -> { openPanel(); settings.requestFocus() }
            Layer.SOURCES -> { openPanel(); choose.requestFocus() }
            Layer.NORMAL -> hidePanel()
        }
        return true
    }

    fun key(event: KeyEvent): Boolean {
        if (closed || event.keyCode == KeyEvent.KEYCODE_BACK) return false
        if (checking) return true
        val digit = when (event.keyCode) {
            in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> event.keyCode-KeyEvent.KEYCODE_0
            in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> event.keyCode-KeyEvent.KEYCODE_NUMPAD_0
            else -> null
        }
        if (digit != null || digits.isNotEmpty() && event.keyCode in listOf(KeyEvent.KEYCODE_DPAD_CENTER,KeyEvent.KEYCODE_ENTER)) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                view.removeCallbacks(submit)
                view.removeCallbacks(dismissPeek)
                if (digit == null) submit.run() else {
                    if (digits.length == 5) digits = ""
                    digits += digit
                    peek.text = liveText("شمارهٔ شبکه   ", "Channel number   ") + digits.faDigits()
                    peek.visibility = View.VISIBLE
                    view.postDelayed(submit,1500)
                }
            }
            return true
        }
        val hidden = panel.visibility != View.VISIBLE
        if (event.action == KeyEvent.ACTION_DOWN) resetTimer()
        val action: () -> Unit = when (event.keyCode) {
            KeyEvent.KEYCODE_MEDIA_REWIND -> ({ if(engine?.shift==null) replay() else engine?.rewind(-30000) })
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> ({ if(engine?.shift==null) replay() else engine?.rewind(30000) })
            KeyEvent.KEYCODE_MEDIA_RECORD -> ({ record() })
            KeyEvent.KEYCODE_LAST_CHANNEL -> ({ recall?.invoke() })
            KeyEvent.KEYCODE_INFO -> ({ channel?.let { schedule?.invoke(it) } })
            KeyEvent.KEYCODE_GUIDE, KeyEvent.KEYCODE_MENU -> ({ browseWhilePlaying?.invoke() })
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
        checking = false
        view.removeCallbacks(checkTimeout)
        view.removeCallbacks(submit)
        view.removeCallbacks(dismissPeek)
        view.removeCallbacks(dismiss)
        captions.reset()
        engine?.close()
        engine = null
    }

    private companion object {
        const val PAGE = 4
    }
}
