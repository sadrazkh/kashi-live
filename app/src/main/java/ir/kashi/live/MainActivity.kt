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
    private val health = SourceHealth(context)
    var auto: Boolean
        get() = prefs.getBoolean("auto", true)
        set(value) { prefs.edit().putBoolean("auto",value).apply() }
    var startup: String
        get() = prefs.getString("startup","").orEmpty()
        set(value) {
            require(value in listOf("", "recent", "favorites"))
            prefs.edit().putString("startup",value).apply()
        }
    fun firstStation(): Pair<String,String>? = when(startup) {
        "recent" -> recent.firstOrNull()?.takeIf { remember }?.let { "recent" to it }
        "favorites" -> favorites.firstOrNull()?.let { "favorites" to it }
        else -> null
    }
    var logos: Boolean
        get() = prefs.getBoolean("logos", true)
        set(value) { prefs.edit().putBoolean("logos",value).apply() }
    private fun load(key: String) = runCatching {
        val array = JSONArray(prefs.getString(key, "[]") ?: "[]")
        MutableList(array.length()) { array.getString(it) }
    }.getOrDefault(mutableListOf())
    val favorites = load("favorites")
    val recent = load("recent")
    var remember: Boolean
        get() = prefs.getBoolean("remember", true)
        set(value) {
            prefs.edit().putBoolean("remember",value).apply()
            if (!value) health.clear()
        }
    fun groupOf(id: String) = prefs.getInt("folder:$id",0).coerceIn(folders.indices)

    fun members(group: Int) = if (group == 0) favorites.toList() else favorites.filter { groupOf(it) == group }

    fun group(id: String, group: Int) {
        require(group in folders.indices)
        if (group == 0) prefs.edit().remove("folder:$id").apply()
        else if (id in favorites) prefs.edit().putInt("folder:$id",group).apply()
    }

    fun move(id: String, group: Int, step: Int) {
        val ordered = members(group)
        val index = ordered.indexOf(id)
        if (index < 0) return
        val to = (index + step).coerceIn(ordered.indices)
        if (index == to) return
        val target = favorites.indexOf(ordered[to])
        favorites.remove(id)
        favorites.add(target,id)
        save("favorites",favorites)
    }

    fun clearLocal() {
        val edit = prefs.edit()
        favorites.filter { it.startsWith("m3u:") }.forEach { edit.remove("folder:$it") }
        edit.apply()
        for ((key, items) in listOf("favorites" to favorites,"recent" to recent)) {
            if (items.removeAll { it.startsWith("m3u:") }) save(key,items)
        }
    }
    fun clearRecent() {
        health.clear()
        recent.clear()
        save("recent", recent)
    }
    private fun save(key: String, items: List<String>) {
        prefs.edit().putString(key, JSONArray(items).toString()).apply()
    }
    fun toggle(channel: Channel): Boolean {
        val added = !favorites.remove(channel.id)
        if (added) favorites.add(0, channel.id) else group(channel.id,0)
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
    private lateinit var logos: LogoLoader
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
    private var requestedCard: Pair<Int,String>? = null
    private var count = 0
    private var group = 0
    private var filter = ""
    private var page = 0
    private var pageRows = emptyList<Channel>()
    private var more = false
    private var selected = 0
    private var keyboard: TvKeyboard? = null
    private var player: PlayerScreen? = null
    private var captionTarget:PlayerScreen?=null
    private var captionResult:LocalCaptions?=null
    private var captionReady=false
    // Reuse the existing source restoration path for both file pickers.
    internal fun selectRecordStorage() {
        val target=player
        if (target!=null && !target.preparePicker()) return
        captionTarget=target
        runCatching {
            startActivityForResult(Intent(this,RecordingsActivity::class.java).putExtra("storage",true),86)
        }.onFailure {
            deliverCaption(null)
            note(liveText("انتخاب‌گر فایل در دسترس نیست", "File picker unavailable"))
        }
    }

    private fun selectCaption(target:PlayerScreen) {
        captionTarget=target
        for (action in listOf(Intent.ACTION_OPEN_DOCUMENT,Intent.ACTION_GET_CONTENT)) {
            try {
                startActivityForResult(Intent(action).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),73)
                return
            } catch (_:RuntimeException) { }
        }
        note(liveText("انتخاب‌گر فایل در دسترس نیست", "File picker unavailable"))
        deliverCaption(null)
    }
    private fun deliverCaption(file:LocalCaptions?) {
        val target=captionTarget ?: return
        if(!started) { captionReady=true;captionResult=file;return }
        captionTarget=null
        captionReady=false
        captionResult=null
        if(player===target) target.finishPicker(file)
    }

    private val playlist by lazy { Playlist(applicationContext) }
    private val guide by lazy { Guide(applicationContext) }
    private var sheet: SchedulePanel? = null
    private var scheduleUpdate: Runnable? = null
    private var files: ImportPanel? = null
    private var importing: AtomicBoolean? = null
    private var quick: QuickList? = null
    private var selectionIds: List<String>? = null
    @Volatile private var revision = 0
    private var pendingPlay = false
    private var started = false
    private var ready = false
    internal var prepareScreen: (PlayerScreen) -> Unit = {}

    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(LiveLanguage.localized(base))
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        ui = TvUi(this)
        library = Library(this)
        logos = LogoLoader(applicationContext).apply { enabled = library.logos }
        root = FrameLayout(this).apply {
            setBackgroundColor(BG)
            layoutDirection = LiveLanguage.direction
        }
        home = BrowseScreen(ui, onQuery = {
            if (ready) request(0, debounce = true)
        }, onFilter = {
            home.doneEditing()
            group = 0
            filter = it
            request(0)
            if (it in listOf("tur","aze","eng")) syncData()
        }, onPage = { direction -> movePage(direction) },
            onPlay = { index -> activate(index) }, onKeyboard = { openKeyboard() },
            onTimeline = ::openTimeline, onGroup = {
                if (filter == "favorites") {
                    group = (group+1) % folders.size
                    request(0)
                }
            }, logos = logos, onCountries = ::openCountries, onSettings = ::openSettings,
            onSpeak = if (speechIntent().resolveActivity(packageManager) != null) ::speak else null)
        home.openSports = ::openSports
        home.openFilms = ::openFilms
        home.recordings = { startActivity(Intent(this,RecordingsActivity::class.java)) }
        root.addView(home.view, FILL, FILL)
        setContentView(root)
        immersive()
        group = state?.getInt("group")?.coerceIn(folders.indices) ?: 0
        val launch = if (state == null) library.firstStation() else null
        filter = state?.getString("filter") ?: launch?.first.orEmpty()
        home.input.setText(state?.getString("term") ?: "")
        home.input.setSelection(home.input.length())
        home.input.requestFocus()
        ready = true
        request(state?.getInt("page") ?: 0)
        // Reuse the pending selection guard. Never play a replacement if an import disappeared.
        if (launch != null) requestedCard = 0 to launch.second
        if (state?.getBoolean("files") == true) { openSettings(); showImports() }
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
        outState.putInt("group",group)
        outState.putString("filter",filter)
        outState.putInt("page", returnToGuide?.page ?: page)
        outState.putBoolean("files", files != null)
        super.onSaveInstanceState(outState)
    }

    private val reminders by lazy { Reminders(applicationContext) }
    private var sync: AtomicBoolean? = null
    @Volatile private var timelineRevision = 0
    private var guidePage = emptyList<Channel>()
    private data class ReturnToGuide(val screen: TimelinePanel, val page: Int)
    private var returnToGuide: ReturnToGuide? = null
    private val tick = object : Runnable {
        override fun run() {
            if (!started) return
            reminders.due().forEach { Toast.makeText(this@MainActivity,it,Toast.LENGTH_LONG).show() }
            if (player != null) fillPlayer()
            if (player == null && keyboard == null) {
                if (panel == null) fillCards()
                (panel as? TimelinePanel)?.reload()
                adoptMirror()
                syncData()
            }
            main.postDelayed(this,30_000)
        }
    }

    private val mirror by lazy { getString(R.string.mirror_url).takeIf { it.startsWith("https://") } }
    private val checked = mutableMapOf<String,Long>()
    private var mirrorPending = false
    private var regionQueued = false
    private val syncRegion get() = when {
        filter.startsWith("country:") -> filter.substringAfter(':').lowercase()
        filter == "tur" -> "tr"
        filter == "aze" -> "az"
        filter == "eng" -> "gb"
        filter in listOf("favorites","recent") -> pageRows.firstOrNull { it.country.length == 2 && !it.langs.contains("fas") }?.country?.lowercase() ?: "fa"
        else -> "fa"
    }

    private fun syncData(force: Boolean = false) {
        if ((!force && !library.auto) || !started || player != null || pendingPlay || updating != null ||
            panel is SettingsPanel || importing != null) return
        val region = syncRegion
        if (sync != null) {
            regionQueued = true
            (panel as? TimelinePanel)?.checking(true)
            return
        }
        if (!force && SystemClock.elapsedRealtime() < (checked[region] ?: 0L)) return
        val stop = AtomicBoolean()
        sync = stop
        val app = applicationContext
        val artwork = library.logos
        val remote = mirror
        (panel as? TimelinePanel)?.checking(true)
        val linkCheck = !force && remote == null && !getSystemService(android.net.ConnectivityManager::class.java).isActiveNetworkMetered
        kotlin.concurrent.thread(name="live-data",isDaemon=true) {
            val auto = AutoGuide(app,remote)
            if(!stop.get() && !getSystemService(android.net.ConnectivityManager::class.java).isActiveNetworkMetered) runCatching { OnlineList.refresh(app,null,stop::get) }
                .onSuccess { added -> if(added>0) main.post {
                    if(!isDestroyed && started && filter=="mine" && panel==null && player==null && !resultPending && !pendingPlay)
                        request(0)
                } }
            val backupChanged = linkCheck && runCatching {
                ReviewedLinks(app).update(false,stop::get)
            }.getOrDefault(false)
            if (backupChanged) main.post { if (!isDestroyed && !worker.isShutdown) reloadLinks() }
            val satelliteChanged = linkCheck && runCatching {
                SatelliteList(app).update(false,stop::get)
            }.getOrDefault(false)
            if (satelliteChanged) main.post {
                if (!isDestroyed) {
                    mirrorPending = true
                    adoptMirror()
                }
            }
            val result = runCatching {
                val lastPaint = java.util.concurrent.atomic.AtomicLong(-5_000)
                fun fetch(load: () -> Int):Int {
                    if (stop.get()) return 0
                    val count = runCatching(load).getOrDefault(-1).coerceAtLeast(0)
                    val last = lastPaint.get()
                    val at = SystemClock.elapsedRealtime()
                    if (count > 0 && at-last >= 3500 && lastPaint.compareAndSet(last,at)) main.post {
                        if (started && !stop.get() && !isDestroyed) {
                            fillCards()
                            (panel as? TimelinePanel)?.reload()
                        }
                    }
                    return count
                }
                fun national() = fetch { DomesticGuide.update(app,force,stop::get) }
                val regional = fetch { auto.refresh("fa",force,stop::get) }
                fun international() = fetch { PersianaGuide.update(app,force,stop::get) } +
                    fetch { BroadcasterGuide.update(app,force,stop::get) } +
                    fetch { SatelliteGuide.update(app,force,stop::get) }
                val parallel = DeviceProfile.of(app) == DeviceProfile.HIGH &&
                    !getSystemService(android.net.ConnectivityManager::class.java).isActiveNetworkMetered
                val direct = if (parallel) {
                    val extra = java.util.concurrent.FutureTask<Int> { international() }
                    kotlin.concurrent.thread(name="live-schedules",isDaemon=true) { extra.run() }
                    national() + extra.get()
                } else {
                    // Keep the first, compact updates visible while the longer daily checks run.
                    international() + national()
                }
                regional + direct + fetch { ExtraGuide.update(app,force,stop::get) } +
                    if (region !in listOf("fa","ir")) fetch { auto.refresh(region,force,stop::get) } else 0
            }.getOrDefault(-1)
            main.post {
                if (isDestroyed) return@post
                (panel as? TimelinePanel)?.checking(false)
                if (!stop.get()) {
                    checked[region] = SystemClock.elapsedRealtime() + 15 * 60_000L
                    if (result > 0 && started) {
                        if (panel == null && player == null && keyboard == null && !resultPending &&
                            pageRows.isEmpty() && home.input.text.isNotBlank()) request(0)
                        else fillCards()
                        (panel as? TimelinePanel)?.reload()
                    }
                    if (force && panel is TimelinePanel && started) {
                        val note = if (result > 0) (if (LiveLanguage.english) "Listings received: $result" else "$result برنامه دریافت شد").faDigits()
                            else liveText("جدول تازه دریافت نشد. اطلاعات قبلی حفظ شد.", "No new guide. Previous data kept.")
                        Toast.makeText(this,note,Toast.LENGTH_SHORT).show()
                    }
                }
            }
            val changed = if (!force && remote != null && !stop.get()) runCatching {
                StaticData(app,remote).refresh(artwork,stop::get)
            }.getOrNull() else null
            val linksChanged = linkCheck && !stop.get() && runCatching {
                Refresh(app).use { it.automatic(stop::get) }
            }.getOrDefault(false)
            main.post {
                if (isDestroyed || worker.isShutdown) return@post
                sync = null
                if (changed?.artwork == true) logos.reload()
                if (changed?.catalog == true) mirrorPending = true
                if (linksChanged) reloadLinks()
                adoptMirror()
                if (regionQueued) {
                    regionQueued = false
                    (panel as? TimelinePanel)?.checking(false)
                    syncData()
                }
            }
        }
    }

    private fun reloadLinks() {
        worker.execute {
            links?.close()
            links = Refresh(applicationContext)
            val time = links!!.updatedAt()
            main.post { lastUpdate = time }
        }
    }

    // Reopen only on an idle grid so a selection cannot switch channels under a user's finger.
    private fun adoptMirror() {
        if (!mirrorPending || !started || panel != null || player != null || resultPending ||
            pendingPlay || keyboard != null || worker.isShutdown) return
        mirrorPending = false
        worker.execute {
            database?.close()
            database = null
            links?.close()
            links = null
        }
        request(page)
    }

    private fun fillCards() {
        if (panel != null || player != null || keyboard != null || pageRows.isEmpty() || !started) return
        val snapshot = pageRows
        worker.execute {
            val data = runCatching {
                val keys = snapshot.associate { it.id to if (it.id.startsWith("m3u:")) playlist.guideId(it.id) else it.id }
                val result = guide.nowNext(keys.values.filterNotNull())
                keys.mapValues { result[it.value].orEmpty() }
            }.getOrDefault(emptyMap())
            val summary = runCatching {
                val health = SourceHealth(applicationContext)
                snapshot.associate { c ->
                    val sources = if (c.id.startsWith("m3u:")) playlist.sources(c.id)
                        else playlist.alternatives(c.id,database?.sources(c.id).orEmpty().let { links?.sources(c.id,it) ?: it })
                    c.id to (sources.distinctBy { it.url }.size to health.lastSuccess(sources))
                }
            }.getOrDefault(emptyMap())
            main.post {
                if (started && snapshot === pageRows && player == null) {
                    home.programmes(data)
                    home.availability(summary)
                }
            }
        }
    }

    private fun openFilms() {
        // It may have gone since the button was shown.
        runCatching { startActivity(checkNotNull(Films.find(this))) }.onFailure {
            note(liveText("فیلم و سریال باز نشد", "Films and series could not be opened"))
            home.showFilms(Films.find(this) != null)
        }
    }

    private fun openSports() {
        openPanel(SportsPanel(ui,{ scope, text ->
            closePanel()
            home.doneEditing()
            group = 0
            filter = scope
            home.input.setText(text)
            home.input.setSelection(text.length)
            request(0,focus=0)
        },{ mode,team ->
            closePanel()
            openTimeline(mode,team)
        },::closePanel))
    }

    private fun openTimeline() = openTimeline(GuideMode.ALL)
    private fun openTimeline(mode:GuideMode,team:String="") {
        val timeline = TimelinePanel(ui,::loadTimeline,{ channel ->
            val index = guidePage.indexOfFirst { it.id == channel.id }
            if (index >= 0) {
                val screen = panel as? TimelinePanel ?: return@TimelinePanel
                returnToGuide = ReturnToGuide(screen,page)
                timelineRevision++
                root.removeView(screen.view)
                panel = null
                selectionIds = guidePage.map { it.id }
                request(0,play=index)
            }
        },{ c,p ->
            Toast.makeText(this,reminders.toggle(c,p,early=(panel as? TimelinePanel)?.mode in listOf(GuideMode.SPORTS,GuideMode.SPORT_NEXT)),Toast.LENGTH_SHORT).show()
        },::closePanel)
        timeline.record = { c,p -> RecordPrompt.show(this,c,p) }
        timeline.keyboard = ::openKeyboard
        timeline.refresh = { syncData(force=true) }
        val typed=home.input.text.toString()
        if (mode==GuideMode.ALL && ProgrammeQuery.parse(typed).period!=null) timeline.initialQuery(typed)
        if (team.isNotEmpty()) timeline.initialQuery(team)
        if (mode!=GuideMode.ALL) timeline.select(mode)
        openPanel(timeline)
        syncData()
    }

    private fun loadTimeline(query: String, pos: Int, time: Long) {
        val current = panel as? TimelinePanel ?: return
        val token = ++timelineRevision
        val favored = library.favorites.toSet()
        val onlyFavorites = current.onlyFavorites
        val mode = current.mode
        worker.execute {
            if (token != timelineRevision) return@execute
            val data = runCatching {
                val db = database ?: return@runCatching emptyList()
                val intent = ProgrammeQuery.parse(query)
                if (mode != GuideMode.ALL) {
                    val favoritesByKey = if (onlyFavorites) favored.mapNotNull { id ->
                        val key = if (id.startsWith("m3u:")) playlist.guideId(id) else id
                        key?.let { it to id }
                    }.toMap() else null
                    val picks = guide.picks(mode,intent,time,favoritesByKey?.keys)
                    return@runCatching picks.asSequence().mapNotNull { (id,events) ->
                        val saved = favoritesByKey?.get(id)
                        val channel = if (saved?.startsWith("m3u:") == true) playlist.channel(saved)
                            else db.channel(id) ?: playlist.byGuide(id)
                        if (channel == null || intent.language != null && intent.language !in channel.langs.split(",")) null
                        else channel to events
                    }.drop(pos*5).take(6).toList()
                }
                if (onlyFavorites && query.isBlank()) {
                    val ids = favored.associateWith { if (it.startsWith("m3u:")) playlist.guideId(it) else it }
                    val available = guide.nowNext(ids.values.filterNotNull(),time)
                    return@runCatching ids.asSequence().filter { it.value in available }.mapNotNull { (id,key) ->
                        val channel = db.channel(id) ?: playlist.channel(id) ?: return@mapNotNull null
                        channel to key!!
                    }.drop(pos*5).take(6).map { (channel,key) -> channel to guide.schedule(key,time) }.toList()
                }
                val matches = if (query.isBlank()) emptyMap() else guide.discover(intent,time).groupBy({ it.first },{ it.second })
                val ids = (if (query.isBlank()) guide.stations(time) else matches.keys).sortedByDescending { it in favored }
                val items = ids.asSequence().mapNotNull { id ->
                    db.channel(id) ?: playlist.byGuide(id)
                }.filter { !onlyFavorites || it.id in favored }.filter { c -> intent.language?.let { it in c.langs.split(",") } ?: true }.drop(pos*5).take(6).toList()
                val keys = items.associateWith { if (it.id.startsWith("m3u:")) playlist.guideId(it.id)!! else it.id }
                keys.map { (c,k) -> c to if(query.isBlank()) guide.schedule(k,time) else matches[k].orEmpty() }
            }.getOrDefault(emptyList())
            val fresh = guide.updatedAt()
            main.post {
                if (current === panel && token == timelineRevision && !isDestroyed) {
                    current.freshness(fresh)
                    guidePage = data.take(5).map { it.first }
                    current.render(data.take(5),data.size > 5)
                }
            }
        }
    }

    private fun personalIds() = when (filter) {
        "favorites" -> library.members(group)
        "recent", "played" -> library.recent.toList()
        else -> null
    }

    // Worker-owned snapshot keeps programme changes from retargeting a highlighted card.
    private var availability: Pair<String,List<String>>? = null
    private var liveHits: List<Channel>? = null
    private var liveKey: Pair<String,String>? = null
    private fun rows(db: Catalog, query: String, scope: String, ids: List<String>?, offset: Int, replay: Boolean = false): List<Channel> {
        if (scope=="arrivals" || scope=="guide24" || scope=="sampled" || scope=="multiple" || scope=="played") {
            // Freeze ordering while paging and when starting a selected result.
            if (availability?.first!=scope || (!replay && offset==0)) {
                val now=System.currentTimeMillis()
                fun sources(id:String):List<Source> {
                    if(id.startsWith("m3u:")) return playlist.sources(id)
                    val original=db.sources(id)
                    return playlist.alternatives(id,links?.sources(id,original) ?: original)
                }
                val keys=when(scope) {
                    "arrivals" -> db.arrivals
                    "guide24" -> guide.stations(now,now+24*HOUR_MS)
                    "multiple" -> db.multiple(links?.changedIds().orEmpty()+playlist.alternativeIds(),::sources)
                    "played" -> {
                        val health=SourceHealth(applicationContext)
                        ids.orEmpty().filter { health.recentSuccess(sources(it)) }
                    }
                    else -> RecordProbe.tested(applicationContext,now,::sources)
                }
                availability=scope to keys.distinct()
            }
            return rows(db,query,"",availability!!.second,offset,replay)
        }
        val backup = backupSearch(query)
        val hd = backup ?: qualitySearch(query)
        if (hd!=null) {
            val matches=if (backup==null) SourceHealth(applicationContext).observedHd()+db.highDefinition()
            else db.multiple(links?.changedIds().orEmpty()+playlist.alternativeIds()) { id ->
                val original=db.sources(id)
                playlist.alternatives(id,links?.sources(id,original) ?: original)
            }.toSet()
            if(ids!=null) return rows(db,hd,"",ids.filter { it in matches },offset,replay)
            if(scope=="mine") return playlist.personal(matches.filter { it.startsWith("m3u:") },hd)
                .drop(offset).take(PAGE+1)
            val found=mutableListOf<Channel>()
            var skip=offset
            var cursor=0
            do {
                val chunk=db.search(hd,scope,64,cursor)
                for (channel in chunk) if (channel.id in matches) {
                    if(skip>0) skip-- else found.add(channel)
                    if(found.size>PAGE) return found
                }
                cursor+=chunk.size
            } while(chunk.size==64)
            return found
        }
        if (query.isNotBlank()) TrackQuery.parse(query)?.let { filter ->
            val matches=filter.ids(applicationContext,ids)
            val result=matches.chunked(96).asSequence().flatMap { chunk ->
                val (mine,bundled)=chunk.partition { it.startsWith("m3u:") }
                val local=if(scope=="mine" || ids!=null) playlist.personal(mine,filter.rest) else emptyList()
                val regular=if(scope=="mine") emptyList() else db.personal(bundled,filter.rest,96,0).filter { c ->
                    when {
                        scope.isEmpty() || ids!=null -> true
                        scope.startsWith("country:") -> c.country.equals(scope.substringAfter(':'),true)
                        else -> ChannelGroups.matches(scope,c)
                    }
                }
                val hits=(local+regular).associateBy { it.id }
                chunk.asSequence().mapNotNull(hits::get)
            }
            return result.drop(offset).take(PAGE+1).toList()
        }
        if(ids==null && scope.isEmpty() && query.isNotBlank() && playlist.installed()) {
            val total=playlist.matchingCount(query)
            if(total>0) {
                val mine=if(offset<total) playlist.search(query,PAGE+1,offset) else emptyList()
                return if(mine.size>PAGE) mine else mine+db.search(query,scope,PAGE+1-mine.size,maxOf(0,offset-total))
            }
        }
        if (ids == null && scope != "mine" && query.isNotBlank()) {
            val intent = ProgrammeQuery.parse(query)
            val titleOnly=!intent.liveOnly && intent.period==null &&
                SearchKey.normalize(query).length>=3 && intent.terms.isNotEmpty()
            if (titleOnly) {
                // Never let a programme search displace channel matches or change a paged selection.
                val stations=db.search(query,scope,PAGE+1,offset)
                if(stations.isNotEmpty() || (offset>0 && liveKey!=(query to scope))) return stations
            }
            if (intent.liveOnly || intent.period!=null || titleOnly) {
                val key = query to scope
                if ((!replay && offset == 0) || key != liveKey) {
                    val time = System.currentTimeMillis()
                    liveHits = guide.discover(intent,time).asSequence().map { it.first }.distinct()
                        .mapNotNull(db::channel).filter { c ->
                            (intent.language == null || intent.language in c.langs.split(",")) && when {
                                scope.isEmpty() -> true
                                scope.startsWith("country:") -> c.country.equals(scope.substringAfter(':'),true)
                                else -> ChannelGroups.matches(scope,c)
                            }
                        }.toList()
                    liveKey = key
                }
                if (titleOnly || !liveHits.isNullOrEmpty() || intent.period!=null || intent.category != null || intent.terms.isEmpty())
                    return liveHits.orEmpty().drop(offset).take(PAGE+1)
                // A station name followed by “live” can still be tuned without a guide.
            }
        }
        if (scope == "mine") return playlist.search(query,PAGE+1,offset)
        if (ids == null) return db.search(query,scope,PAGE+1,offset)
        if (ids.none { it.startsWith("m3u:") }) return db.personal(ids,query,PAGE+1,offset)
        return ids.asSequence().chunked(96).flatMap { chunk ->
            val (mine, bundled) = chunk.partition { it.startsWith("m3u:") }
            val hits = (db.personal(bundled,query,96,0) + playlist.personal(mine,query)).associateBy { it.id }
            chunk.asSequence().mapNotNull(hits::get)
        }.drop(offset).take(PAGE+1).toList()
    }

    private data class Batch(val rows: List<Channel>, val total: Int, val streams: List<Source>)

    /** One outstanding revision for typing, navigation and playback. Never apply a stale selection. */
    private fun request(targetPage: Int, play: Int? = null, focus: Int? = null, debounce: Boolean = false) {
        val ticket = ++revision
        val began = SystemClock.elapsedRealtime()
        requestedCard = null
        resultPending = play == null
        val samePage = if (play != null && (player != null || returnToGuide==null && pageRows.any { it.id.startsWith("m3u:") })
            && page == targetPage) pageRows else null
        val keepMore = samePage != null && more
        if (panel == null) keyboard?.suggest(null)
        if (debounce && home.editing) home.doneEditing()
        if (play != null) selectedAt = began
        val fromTimeline = play != null && returnToGuide != null
        val query = if (fromTimeline) "" else home.input.text.toString().trim()
        val scope = if (fromTimeline) "" else filter
        val ids = if (play != null) selectionIds else personalIds()
        val recent = if (targetPage == 0 && play == null && ids == null && query.isNotBlank())
            (if (library.remember) library.recent.take(32) else emptyList()) else null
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
                    // Freeze this small tie-breaker for paging, replay and channel changes.
                    if (recent != null) {
                        val health = SourceHealth(applicationContext)
                        catalog.prefer(recent.filter { id ->
                            !id.startsWith("m3u:") && health.recentSuccess(catalog.sources(id))
                        })
                    } else if (query.isBlank()) catalog.prefer(emptyList())
                    val offset = targetPage * PAGE
                    val rows = samePage ?: rows(catalog,query,scope,ids,offset,play != null)
                    val chosen = play?.let { rows.take(PAGE).getOrNull(it) }
                    val sources = if (chosen == null) emptyList()
                    else if (chosen.id.startsWith("m3u:")) playlist.sources(chosen.id)
                    else {
                        val lang = if (scope in listOf("eng", "fas", "tur", "ara")) scope
                            else catalog.preferredLanguage(query)
                        val original = catalog.sources(chosen.id)
                        SourceHealth(applicationContext).order(
                            playlist.alternatives(chosen.id,links?.sources(chosen.id, original) ?: original).sortedByDescending { it.lang == lang },chosen.id
                        )
                    }
                    Batch(rows, count, sources)
                }
                main.post {
                    if (ticket != revision || isDestroyed) return@post
                    pendingPlay = false
                    resultPending = false
                    val batch = result.getOrNull()
                    if (batch == null) {
                        pageRows = emptyList()
                        keyboard?.suggest(emptyList())
                        if (player != null) leavePlayer()
                        home.showError(liveText("فهرست باز نشد. فضای خالی دستگاه را بررسی کنید و دوباره تلاش کنید.", "Could not open channels. Check available space and try again."))
                        return@post
                    }
                    if (play != null && play !in batch.rows.take(PAGE).indices) {
                        if (player == null) leavePlayer()
                        Toast.makeText(this,liveText("این شماره در فهرست نیست", "Channel number not found"),Toast.LENGTH_SHORT).show()
                        return@post
                    }
                    if (play != null && player != null && page*PAGE+selected != targetPage*PAGE+play)
                        previousIndex = page*PAGE+selected
                    if (targetPage > 0 && batch.rows.isEmpty() && play == null) {
                        request(targetPage - 1, focus = 0)
                        return@post
                    }
                    page = targetPage
                    pageRows = batch.rows.take(PAGE)
                    more = keepMore || batch.rows.size > PAGE
                    home.render(pageRows, filter, page, more, batch.total, library.favorites.toSet(), group)
                    if (play == null) {
                        val confirm = requestedCard
                        requestedCard = null
                        if (confirm != null && pageRows.getOrNull(confirm.first)?.id == confirm.second &&
                            started && panel == null && keyboard == null && player == null && !home.editing) {
                            activate(confirm.first)
                            return@post
                        }
                        fillCards()
                        if (!debounce && panel == null && filter in listOf("favorites","recent")) syncData()
                    }
                    if (panel == null) keyboard?.suggest(pageRows)
                    if (debounce && panel == null) searchMs = SystemClock.elapsedRealtime() - began
                    if (play != null && started && panel == null && keyboard == null) {
                        val channel = pageRows.getOrNull(play) ?: run {
                            leavePlayer()
                            return@post
                        }
                        selected = play
                        val live = player ?: newPlayer()
                        live.show(channel, batch.streams,page*PAGE+selected+1)
                        fillPlayer()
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
        if (keyboard != null || panel != null || !started || index !in pageRows.indices) return
        if (resultPending) {
            if (!home.editing) requestedCard = index to pageRows[index].id
            return
        }
        if (filter == "favorites" && home.editing) {
            selected = index
            openPanel(FavoritePanel(ui, library, pageRows[index], group, ::closePanel))
            return
        }
        selectionIds = personalIds()
        request(page, play = index)
    }

    private fun changeChannel(step: Int) {
        val next = selected + step
        when {
            next in pageRows.indices -> request(page, play = next)
            next < 0 && page > 0 -> request(page - 1, play = PAGE - 1)
            next >= pageRows.size && more -> request(page + 1, play = 0)
            else -> Toast.makeText(this, liveText("به انتهای فهرست رسیدید", "End of list"), Toast.LENGTH_SHORT).show()
        }
    }

    private var previousIndex: Int? = null

    private fun jumpTo(pos: Int) {
        if (pos >= 0 && !pendingPlay && player != null) request(pos/PAGE, play=pos%PAGE)
    }

    private fun fillPlayer() {
        val screen = player ?: return
        val id = pageRows.getOrNull(selected)?.id ?: return
        worker.execute {
            val data = runCatching {
                val key = if (id.startsWith("m3u:")) playlist.guideId(id) else id
                key?.let { guide.schedule(it) }.orEmpty()
            }.getOrDefault(emptyList())
            main.post { if (screen === player) screen.details(id,data) }
        }
    }

    private fun newPlayer(): PlayerScreen {
        sync?.set(true)
        home.view.visibility = View.GONE
        logos.pause()
        return PlayerScreen(ui, ::leavePlayer, ::changeChannel, { it.id in library.favorites },
            library::toggle, {
                firstFrameMs = SystemClock.elapsedRealtime() - selectedAt
                starts++
                library.watched(it)
            }).also {
            player = it
            val target=it
            it.pickCaption={ selectCaption(target) }
            it.jump = { number -> jumpTo(number-1) }
            it.recall = {
                previousIndex?.let(::jumpTo)
                    ?: Toast.makeText(this,liveText("هنوز شبکه‌ای عوض نشده", "No previous channel"),Toast.LENGTH_SHORT).show()
            }
            it.schedule = ::openSchedule
            it.browseWhilePlaying = ::openQuickList
            prepareScreen(it)
            root.addView(it.view, FILL, FILL)
        }
    }

    private fun leavePlayer() {
        captionTarget=null
        captionReady=false
        captionResult=null
        previousIndex = null
        closeSchedule()
        closeQuickList()
        revision++
        pendingPlay = false
        val screen = player
        player = null
        screen?.close()
        if (screen != null) root.removeView(screen.view)
        returnToGuide?.let { previous ->
            returnToGuide = null
            selectionIds = null
            val channel = pageRows.getOrNull(selected)?.id
            panel = previous.screen
            root.addView(previous.screen.view,FILL,FILL)
            request(previous.page)
            previous.screen.resumeFromPlayback(channel)
            return
        }
        if (screen == null) return
        home.view.visibility = View.VISIBLE
        if (started) logos.resume()
        selectionIds = null
        if (filter == "recent" || filter == "favorites") {
            request(if (filter == "recent") 0 else page, focus = if (filter == "recent") 0 else selected)
        } else {
            home.render(pageRows, filter, page, more, count, library.favorites.toSet())
            home.focusCard(selected)
            fillCards()
        }
    }

    private fun openSchedule(channel: Channel) {
        val screen = player ?: return
        if (pendingPlay || quick != null || sheet != null) return
        val overlay = SchedulePanel(ui,channel,::closeSchedule)
        screen.browsing(true)
        sheet = overlay
        root.addView(overlay.view,FILL,FILL)
        overlay.focus()
        loadSchedule(overlay, channel.id)
    }

    private fun loadSchedule(overlay: SchedulePanel, id: String) {
        if (sheet !== overlay || worker.isShutdown) return
        worker.execute {
            val key=runCatching { if(id.startsWith("m3u:")) playlist.guideId(id) else id }.getOrNull()
            val rows=key?.let { guide.schedule(it) }.orEmpty()
            val received=key?.let { guide.receivedAt(it) } ?: 0L
            val installed = guide.available()
            main.post {
                if (sheet !== overlay || isDestroyed) return@post
                overlay.render(rows, installed, received=received)
                val now = System.currentTimeMillis()
                val first = rows.firstOrNull() ?: return@post
                val deadline = if (first.start > now) first.start else first.end
                val refresh = Runnable { loadSchedule(overlay,id) }
                scheduleUpdate = refresh
                main.postDelayed(refresh, (deadline-now).coerceIn(1000L, 60 * 60_000L))
            }
        }
    }

    private fun closeSchedule() {
        val old = sheet ?: return
        scheduleUpdate?.let { main.removeCallbacks(it) }
        scheduleUpdate = null
        sheet = null
        root.removeView(old.view)
        player?.browsing(false)
    }

    private fun showImports() {
        val settings = panel as? SettingsPanel ?: return
        settings.view.visibility = View.GONE
        val next = ImportPanel(ui,::pickFile,{ importFile(it,null) },{ importing?.set(true) },::hideImports)
        next.editAddress=::openKeyboard
        next.refreshAddress=::downloadPlaylist
        files = next
        root.addView(next.view,FILL,FILL)
        next.focus()
        updateImports()
    }

    private fun downloadPlaylist(address:String) {
        val screen=files ?: return
        if(importing!=null) return
        val stop=AtomicBoolean()
        importing=stop
        updateImports(liveText("در حال بررسی فهرست آنلاین…", "Checking online list…"))
        kotlin.concurrent.thread(name="online-playlist",isDaemon=true) {
            val result=runCatching { OnlineList.refresh(applicationContext,address,stop::get) }
            main.post {
                if(isDestroyed) return@post
                importing=null
                if(files!==screen) return@post
                if(result.isSuccess && address.isEmpty()) screen.address.text.clear()
                updateImports(when {
                    result.isFailure -> liveText("دریافت انجام نشد. نشانی و اتصال را بررسی کنید. فهرست قبلی حفظ شد.", "Download failed. Check the URL and connection. Previous list kept.")
                    address.isEmpty() -> liveText("اتصال فهرست آنلاین قطع شد.", "Online list disconnected.")
                    else -> (liveText("فهرست ذخیره شد. ", "List saved. ")+result.getOrThrow()+liveText(" شبکهٔ آنلاین در فهرست من", " online channels in My list")).faDigits()
                })
            }
        }
    }

    private fun updateImports(note: String = "") {
        val screen = files ?: return
        worker.execute {
            val m3u = playlist.installed()
            val address=runCatching { playlist.online() }.getOrDefault("")
            val xml = guide.installed()
            main.post {
                if (files === screen && !isDestroyed) {
                    screen.savedAddress(address)
                    screen.display(m3u,xml,importing != null,note)
                }
            }
        }
    }

    private fun hideImports() {
        val old = files ?: return
        importing?.set(true)
        files = null
        root.removeView(old.view)
        panel?.view?.visibility = View.VISIBLE
        (panel as? SettingsPanel)?.focusFiles()
    }

    @Suppress("DEPRECATION")
    private fun pickFile(kind: FileKind) {
        if (importing != null) return
        for (action in listOf(Intent.ACTION_OPEN_DOCUMENT, Intent.ACTION_GET_CONTENT)) {
            try {
                startActivityForResult(Intent(action).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), kind.code)
                return
            } catch (_: RuntimeException) { /* Try the alternate system picker. */ }
        }
        updateImports(liveText("روی این دستگاه برنامه‌ای برای انتخاب فایل پیدا نشد.", "No file picker on this device."))
    }

    private fun importFile(kind: FileKind, uri: android.net.Uri?) {
        if (importing != null || files == null) return
        val stop = AtomicBoolean(false)
        importing = stop
        updateImports(liveText("در حال بررسی…", "Checking…"))
        val resolver = applicationContext.contentResolver
        kotlin.concurrent.thread(name = "file-import", isDaemon = true) {
            val result = runCatching {
                if (uri == null) {
                    if (kind == FileKind.GUIDE) guide.clear() else playlist.clear()
                    0
                } else {
                    require(uri.scheme == "content")
                    requireNotNull(resolver.openInputStream(uri)).use { input ->
                        when (kind) {
                            FileKind.GUIDE -> guide.replace(input,cancelled=stop::get)
                            FileKind.PLAYLIST -> playlist.merge(input,stop::get)
                            FileKind.REPLACE_PLAYLIST -> playlist.replace(input,stop::get)
                        }
                    }
                }
            }
            main.post {
                if (isDestroyed || worker.isShutdown) return@post
                importing = null
                if (result.isSuccess && kind == FileKind.PLAYLIST && uri == null) library.clearLocal()
                if(result.isSuccess && (kind==FileKind.REPLACE_PLAYLIST || kind==FileKind.PLAYLIST && uri==null))
                    files?.address?.text?.clear()
                val note = when {
                    result.isSuccess && uri == null -> (if (LiveLanguage.english) "Removed ${kind.title} data." else "داده‌های ${kind.title} حذف شد.")
                    result.isSuccess && kind == FileKind.GUIDE -> (if (LiveLanguage.english) "Listings saved: ${result.getOrThrow()}" else "${result.getOrThrow()} برنامه ذخیره شد.")
                    result.getOrNull() == 0 -> liveText("همهٔ لینک‌های معتبر از قبل در «فهرست من» بودند.", "All valid links are already in My list.")
                    result.isSuccess -> (if (LiveLanguage.english) "Channels added to My list: ${result.getOrThrow()}" else "${result.getOrThrow()} شبکه به «فهرست من» وارد شد.")
                    stop.get() -> liveText("لغو شد. داده‌های قبلی حفظ شد.", "Canceled. Previous data kept.")
                    result.exceptionOrNull() is TooManyChannels -> liveText("سقف هر فایل و فهرست من ۱۰٬۰۰۰ شبکه است. فهرست قبلی حفظ شد.", "Limit of 10,000 channels per file and in My list. Previous list kept.")
                    kind == FileKind.GUIDE -> liveText("جدول معتبر و به‌روز پیدا نشد. تاریخ و شناسهٔ شبکه‌ها را بررسی کنید.", "No current guide found. Check dates and channel IDs.")
                    else -> liveText("فهرست خوانده نشد. قالب M3U و لینک‌های HTTPS را بررسی کنید.", "Could not read playlist. Check M3U format and HTTPS links.")
                }
                updateImports(note.faDigits())
            }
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
        val query = if (returnToGuide != null) "" else home.input.text.toString().trim()
        val ids = selectionIds
        val scope = if (returnToGuide != null) "" else filter
        worker.execute {
            val db = database ?: return@execute
            val rows = runCatching {
                rows(db,query,scope,ids,to*PAGE,true)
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
        if (next is SettingsPanel) sync?.set(true)
        panel = next
        logos.pause()
        home.view.visibility = View.GONE
        root.addView(next.view, FILL, FILL)
        next.focus()
    }

    private fun closePanel() = dismissPanel(false)

    private fun dismissPanel(preservePage:Boolean) {
        val old = panel ?: return
        if (old is TimelinePanel) {
            timelineRevision++
            guidePage = emptyList()
        }
        if (old is FavoritePanel) home.doneEditing()
        updating?.set(true)
        panel = null
        root.removeView(old.view)
        home.view.visibility = View.VISIBLE
        if (old is FavoritePanel) {
            home.focusCard(selected)
            request(page,focus=selected)
        } else if (old is SportsPanel) home.focusSports() else if (old is TimelinePanel) home.focusTimeline() else home.focusFooter(old is CountryPanel)
        if (old is SettingsPanel) {
            logos.enabled = library.logos
            checked.clear()
            syncData()
        }
        if (started) logos.resume()
        if (old !is SettingsPanel) fillCards()
        if (old is SettingsPanel) {
            if (mirrorPending && started) adoptMirror()
            else request(if (!preservePage && (filter == "mine" || personalIds() != null)) 0 else page)
        }
    }

    private fun openCountries() {
        if (countryCodes.isEmpty()) {
            Toast.makeText(this,liveText("فهرست هنوز آماده نیست", "List not ready"),Toast.LENGTH_SHORT).show()
            return
        }
        openPanel(CountryPanel(ui, countryCodes, filter.removePrefix("country:"), { code ->
            closePanel()
            filter = if (code.isEmpty()) "" else "country:$code"
            home.input.text.clear()
            home.input.requestFocus()
            request(0, focus = 0)
            syncData()
        }, ::openKeyboard, ::closePanel))
    }

    private fun openSettings() {
        fun ms(t: Long?) = t?.let { (if (LiveLanguage.english) "$it ms" else "$it میلی‌ثانیه") } ?: "—"
        val stats = (if (LiveLanguage.english) "Last search  ${ms(searchMs)}     ·     First frame  ${ms(firstFrameMs)}     ·     Successful starts  $starts" else "آخرین جست‌وجو  ${ms(searchMs)}     ·     اولین تصویر  ${ms(firstFrameMs)}     ·     $starts پخش موفق")
        val next = SettingsPanel(ui, library, stats.faDigits(), ::refresh, ::closePanel, ::showImports)
        next.inspect = { inspectPage(next) }
        next.showState(updating != null, lastUpdate)
        openPanel(next)
        loadCoverage(next)
    }

    private fun inspectPage(settings: SettingsPanel) {
        val rows = pageRows
        if (rows.isEmpty() || resultPending) {
            note(liveText("ابتدا شبکه‌ای را جست‌وجو کنید", "Find a channel first"))
            return
        }
        val ticket = revision
        val dialog = android.app.AlertDialog.Builder(this)
            .setTitle(liveText("شبکه‌های همین صفحه", "Channels on this page"))
            .setItems(rows.map { it.displayName }.toTypedArray()) { _, index ->
                val channel = rows[index]
                worker.execute {
                    val info = runCatching {
                        val id = channel.id
                        val sources = if (id.startsWith("m3u:")) playlist.sources(id) else {
                            val base = checkNotNull(database).sources(id)
                            playlist.alternatives(id, links?.sources(id,base) ?: base)
                        }
                        val now = System.currentTimeMillis()
                        val shows = guide.nowNext(listOf(id),now)[id].orEmpty()
                        channelStatus(applicationContext,id,sources,shows,now)
                    }.getOrNull()
                    main.post {
                        if (!started || isDestroyed || panel !== settings || ticket != revision) return@post
                        if (info == null) {
                            note(liveText("وضعیت در دسترس نیست", "Status unavailable"))
                            return@post
                        }
                        android.app.AlertDialog.Builder(this)
                            .setTitle(channel.displayName).setMessage(info)
                            .setNegativeButton(liveText("بازگشت", "Back"),null)
                            .setPositiveButton(liveText("پخش", "Play")) { _,_ ->
                                if (revision == ticket && pageRows.getOrNull(index)?.id == channel.id &&
                                    panel === settings && started) {
                                    dismissPanel(true)
                                    home.doneEditing()
                                    activate(index)
                                }
                            }.show()
                    }
                }
            }.create()
        dialog.show()
    }

    private fun loadCoverage(settings: SettingsPanel) {
        worker.execute {
            val summary = runCatching {
                val app = applicationContext
                Catalog(app).use { catalog ->
                    Refresh(app).use { active ->
                        Guide(app).coverage(catalog,active,System.currentTimeMillis())
                    }
                }
            }.getOrDefault(liveText("خواندن وضعیت شبکه‌ها ممکن نشد", "Channel status unavailable"))
            main.post { if (!isDestroyed && panel === settings) settings.showCoverage(summary) }
        }
    }

    private fun refresh(reset: Boolean) {
        val settings = panel as? SettingsPanel ?: return
        updating?.let {
            it.set(true)
            settings.showState(true,lastUpdate,liveText("در حال لغو…", "Canceling…"))
            return
        }
        sync?.set(true)
        val stop = AtomicBoolean(false)
        updating = stop
        settings.showState(true,lastUpdate)
        val app = applicationContext
        // Network work never blocks a search or a transition back to the channel list.
        kotlin.concurrent.thread(name = "catalog-update", isDaemon = true) {
            val backup = if (!reset && mirror == null) runCatching {
                ReviewedLinks(app).update(true,stop::get)
            } else null
            val satellite = if (!reset && mirror == null) runCatching {
                SatelliteList(app).update(true,stop::get)
            } else null
            val result = runCatching {
                Refresh(app).use {
                    if (reset) {
                        it.reset()
                        StaticData.reset(app)
                        SatelliteList(app).reset()
                        0
                    } else it.update(stop::get)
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
                        if (satellite?.getOrNull() == true) mirrorPending = true
                        if (reset && result.isSuccess) {
                            mirrorPending = true
                            logos.reload()
                            adoptMirror()
                        }
                        val message = when {
                            result.isSuccess && reset -> liveText("نسخهٔ اولیه بازگردانده شد", "Original list restored")
                            backup?.getOrNull() == true && (result.isFailure || satellite?.isFailure == true) -> liveText("پشتیبان‌ها به‌روز شدند. بررسی سایر لینک‌ها کامل نشد.", "Backups updated. Other checks incomplete.")
                            backup?.isFailure == true && result.isSuccess -> liveText("بررسی پشتیبان‌ها کامل نشد. لینک‌های قبلی حفظ شدند.", "Backup checks incomplete. Previous links kept.")
                            satellite?.getOrNull() == true && result.isFailure -> liveText("فهرست تکمیلی به‌روز شد. بررسی سایر لینک‌ها کامل نشد.", "Extra channels updated. Other checks incomplete.")
                            satellite?.isFailure == true && result.isSuccess -> liveText("لینک‌ها بررسی شدند. دریافت فهرست تکمیلی کامل نشد.", "Links checked. Extra channel update incomplete.")
                            satellite?.getOrNull() == true -> liveText("فهرست تکمیلی به‌روز شد و لینک‌ها بررسی شدند.", "Extra channels updated and links checked.")
                            result.isSuccess -> (if (LiveLanguage.english) "Checked. Changes from original list: ${result.getOrNull()}" else "بررسی انجام شد. ${result.getOrNull()} شبکه با نسخهٔ اولیه تفاوت دارد.").faDigits()
                            stop.get() -> liveText("لغو شد. فهرست قبلی حفظ شد.", "Canceled. Previous list kept.")
                            else -> liveText("دریافت کامل نشد. فهرست قبلی حفظ شد.", "Download incomplete. Previous list kept.")
                        }
                        (panel as? SettingsPanel)?.let { it.showState(false,time,message); loadCoverage(it) }
                    }
                }
            }
        }
    }

    private fun speechIntent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE,if (LiveLanguage.english) "en-US" else "fa-IR")
        .putExtra(RecognizerIntent.EXTRA_PROMPT,liveText("نام شبکه را بگویید", "Say a channel name"))
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,1)

    @Suppress("DEPRECATION")
    private fun speak() {
        if (pendingPlay) leavePlayer()
        try {
            startActivityForResult(speechIntent(),72)
        } catch (_: RuntimeException) {
            Toast.makeText(this,liveText("ورودی گفتاری در دسترس نیست", "Voice input unavailable"),Toast.LENGTH_SHORT).show()
            home.input.requestFocus()
        }
    }

    @Deprecated("Standard activity result callback on TV")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode==86) { deliverCaption(null); return }
        if(requestCode==73) {
            val target=captionTarget ?: return
            val uri=data?.data
            if(resultCode!=RESULT_OK || uri?.scheme!="content") { deliverCaption(null); return }
            val resolver=applicationContext.contentResolver
            kotlin.concurrent.thread(name="caption-file",isDaemon=true) {
                val file=runCatching { resolver.openInputStream(uri)?.use { LocalCaptions.parse(it) } }.getOrNull()
                main.post {
                    if(!isDestroyed && captionTarget===target) {
                        if(file==null) note(liveText("فایل خوانا نیست. زیرنویس UTF-8 با فرمت SRT یا VTT انتخاب کنید.", "Unreadable file. Choose UTF-8 SRT or VTT subtitles."))
                        deliverCaption(file)
                    }
                }
            }
            return
        }
        val kind = FileKind.entries.firstOrNull { it.code == requestCode }
        if (kind != null) {
            if (resultCode == RESULT_OK) data?.data?.let { importFile(kind,it) }
            return
        }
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
        val keys = TvKeyboard(ui, target, if (target === home.input) ::pickSuggestion else null, ::closeKeyboard)
        if (target === home.input) {
            if (page > 0 && target.text.isNotBlank()) request(0)
            keys.suggest(if (resultPending) null else pageRows)
        }
        keyboard = keys
        logos.pause()
        (panel?.view ?: home.view).visibility = View.INVISIBLE
        root.addView(keys.view, FILL, FILL)
        keys.focusFirst()
    }

    private fun pickSuggestion(index: Int) {
        if (resultPending || panel != null || !started || index !in pageRows.indices) return
        closeKeyboard(false)
        if (home.editing) home.doneEditing()
        activate(index)
    }

    private fun closeKeyboard(results: Boolean) {
        val keys = keyboard ?: return
        keyboard = null
        root.removeView(keys.view)
        files?.let { it.address.requestFocus(); return }
        (panel as? TimelinePanel)?.let { it.view.visibility = View.VISIBLE; it.returnToSearch(results); return }
        (panel as? CountryPanel)?.let {
            it.view.visibility = View.VISIBLE
            if (results) it.focusResults() else it.focus()
            return
        }
        home.view.visibility = View.VISIBLE
        if (started) logos.resume()
        home.input.requestFocus()
        if (results) request(0, focus = 0) else fillCards()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (sheet != null) {
            if (event.keyCode == KeyEvent.KEYCODE_INFO) {
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) closeSchedule()
                return true
            }
            return super.dispatchKeyEvent(event)
        }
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
                    KeyEvent.KEYCODE_GUIDE -> { openTimeline(); return true }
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
            sheet != null -> closeSchedule()
            files != null -> if (files?.back() != true) hideImports()
            quick != null -> closeQuickList()
            panel != null -> if (panel?.back() != true) closePanel()
            screen != null -> if (!screen.back()) leavePlayer()
            pendingPlay -> leavePlayer()
            home.editing -> home.doneEditing()
            home.input.length() > 0 -> { home.input.text.clear(); home.input.requestFocus() }
            filter.isNotEmpty() || page != 0 -> {
                filter = ""
                home.input.requestFocus()
                request(0)
            }
            else -> finish()
        }
    }

    private val recordingIndicator: (Boolean) -> Unit = { active ->
        home.recording(active)
        player?.recording(active)
    }

    override fun onStart() {
        super.onStart()
        RecordService.observers.add(recordingIndicator)
        recordingIndicator(RecordService.running != null)
        started = true
        if(captionReady) deliverCaption(captionResult)
        worker.execute { RecordBook(applicationContext).restore() }
        if (panel == null && keyboard == null) logos.resume()
        main.postDelayed(tick,1200)
    }

    override fun onResume() {
        super.onResume()
        home.showFilms(Films.find(this) != null)
    }

    override fun onStop() {
        RecordService.observers.remove(recordingIndicator)
        requestedCard = null
        started = false
        main.removeCallbacks(tick)
        sync?.set(true)
        logos.pause()
        importing?.set(true)
        updating?.set(true)
        if (captionTarget!=null && captionTarget===player) player?.pausePicker()
        else if (player != null || pendingPlay) leavePlayer()
        super.onStop()
    }

    override fun onDestroy() {
        revision++
        main.removeCallbacksAndMessages(null)
        sync?.set(true)
        importing?.set(true)
        logos.close()
        player?.close()
        worker.execute { database?.close(); links?.close() }
        worker.shutdown()
        super.onDestroy()
    }
}
