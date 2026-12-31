package ir.kashi.live

import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.ConnectivityManager
import android.net.Network
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.SurfaceView
import android.view.View
import android.widget.FrameLayout
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.text.CueGroup
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.LoadEventInfo
import androidx.media3.exoplayer.source.MediaLoadData
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlin.math.roundToInt

data class Source(val url: String, val feed: String, val lang: String, val quality: String)

internal class StreamOption(val label: String, val active: Boolean, val select: () -> Unit)

/** The view can be exercised with a deterministic source instead of buffering a real feed. */
internal interface LiveEngine {
    fun timing(ms:Int) {}
    val selectedLanguages:String get()=""
    val downloadRate:String get()=""
    val activeSource: Source?
    val resolution: String get() = ""
    val videoInfo:String get()=""
    val heights:List<Int> get()=emptyList()
    fun onVerified(receive: (Source,Long,Int,Boolean) -> Unit) {}
    fun onResolution(receive: (String) -> Unit) {}
    fun start(name: String, sources: List<Source>)
    val shift:TimeShift? get()=null
    fun rewind(delta:Long) {}
    fun timeShift(minutes:Int) {}
    fun toggle()
    fun retry()
    fun close()
    fun quality(value: VideoLimit) {}
    fun options(captions: Boolean): List<StreamOption> = emptyList()
    fun station(id:String) {}
    fun onDiscontinuity(receive:()->Unit) {}
    val positionMs:Long get()=0
    val moving:Boolean get()=false
    fun onCaption(receive: (String) -> Unit) {}
}

/** Last completed media transfer, excluding short control requests. */
internal fun measuredRate(bytes:Long, durationMs:Long):String {
    if(bytes<16*1024 || durationMs<50) return ""
    return java.lang.String.format(java.util.Locale.ROOT,"%.1f Mbps",bytes*0.008/durationMs)
}

/** Fit the decoded display aspect ratio, including non-square broadcast pixels. */
internal fun fitVideo(width: Int, height: Int, ratio: Double): Pair<Int, Int>? {
    if (width <= 0 || height <= 0 || !ratio.isFinite() || ratio <= 0) return null
    return if (width > height * ratio) {
        (height * ratio).roundToInt().coerceIn(1, width) to height
    } else {
        width to (width / ratio).roundToInt().coerceIn(1, height)
    }
}

/** Increase the recovery interval on an unstable automatic stream. */
internal fun qualityHoldMs(stalls:Int,auto:Boolean):Long =
    if(!auto) 30_000L else 30_000L + (stalls-1).coerceIn(0,3)*15_000L

/**
 * When all quick attempts have failed, whether to try again later without the viewer. Internet may be gone while
 * the Wi-Fi or a VPN stays connected, and Android then still reports a network. A channel that has played is worth
 * a long wait. One that never did is tried a few times more, and only if the fault may be the connection's.
 */
internal class Comeback {
    private var played = false
    private var tries = 0

    /** A new channel knows nothing yet. */
    fun newChannel() { played = false; tries = 0 }

    /** Sustained playback, or the viewer's own retry: the next outage has all its attempts again. */
    fun played() { played = true; tries = 0 }
    fun renew() { tries = 0 }

    /** Milliseconds until the next round of attempts. Null: stop and leave it to the viewer. */
    fun next(connection: Boolean): Long? {
        val most = if (played) 30 else if (connection) 4 else 0
        if (tries >= most) return null
        return WAITS[tries++.coerceAtMost(WAITS.lastIndex)]
    }

    private companion object { val WAITS = longArrayOf(5_000, 10_000, 20_000, 30_000) }
}

/** Faults that a lost connection can cause. A server that answers with an error, or a broken playlist, is not one. */
internal val CONNECTION_ERRORS = setOf(PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT)

/** Monotonic time is supplied by the caller so tests need no player, network or real delays. */
internal class Recovery(input: List<Source>) {
    private val first = input.firstOrNull()
    private val options = input.asSequence()
        .filter { first != null && it.feed == first.feed && it.lang == first.lang }
        .distinctBy { it.url }.take(5).toList()
    // Slow segments or separate audio and video playlists can take more than seven seconds.
    // Avoid restarting these known feeds halfway through the first load.
    private var sustainedOnce=false
    private val longStart get() = when (current?.url) {
        "https://rta-tv.akamaized.net/live/SD/RTA-2/RTA/RTA-2.m3u8",
        "https://ib.abntv.live/hls/gemf2.m3u8", "https://ib.abntv.live/hls/gemkids.m3u8" -> true
        else -> false
    }
    private var extended = false

    fun finishStartup(bufferMs:Long):Boolean {
        if (!longStart || extended || offset != 0 || bufferMs < 250) return false
        deadline = (deadline ?: return false) + 6_000
        extended = true
        return true
    }
    private var start = 0
    private var offset = 0
    private var repeated = false
    private var deadline: Long? = null
    private var previousStall = -1L
    private var olderStall = -1L
    private var stuttering: Source? = null
    val current get() = if (options.isEmpty()) null else options[(start + offset) % options.size]
    val hasAlternatives get() = options.size > 1
    val hasNext get() = offset + 1 < options.size

    fun ready() { deadline = null }

    fun resetStalls() {
        previousStall = -1L
        olderStall = -1L
    }

    // Called once per interruption after playback has started, never for initial buffering.
    fun rebuffer(now: Long): Boolean {
        if (!hasNext) return false
        if (now < previousStall) resetStalls()
        val burst = olderStall >= 0 && now - olderStall <= 30_000
        olderStall = previousStall
        previousStall = now
        if (burst) stuttering = current
        return burst
    }

    // Only demote a frozen route if a distinct equivalent later plays reliably.
    fun frozenVideo() {
        if (hasNext) stuttering = current
    }

    // Only sustained playback earns a fresh round of retries.
    fun stable(): Source? {
        if (options.isNotEmpty()) start = (start + offset) % options.size
        offset = 0
        repeated = false
        sustainedOnce=true
        extended=false
        ready()
        val replaced = stuttering
        stuttering = null
        return replaced?.takeIf { it != current }
    }

    fun timeout(now: Long): Long {
        val end = deadline ?: (now + if (longStart && (options.size > 1 || sustainedOnce)) 19_000 else 12_000).also { deadline = it }
        val remaining = (end - now).coerceAtLeast(0)
        val left = options.size - offset
        return when {
            longStart && sustainedOnce && left==1 && !repeated -> minOf(remaining,7_000)
            longStart && offset == 0 -> minOf(remaining, if (left == 1) 12_000 else 9_000)
            left > 3 -> minOf(remaining / left, 4_000)
            left == 3 -> minOf(remaining, 5_000, remaining / 2)
            left == 2 -> minOf(remaining, 6_000, remaining / 2)
            left == 1 -> minOf(remaining, if (repeated) 12_000 else 7_000)
            else -> 0
        }
    }

    fun advance(now: Long, transient: Boolean, proven:(Source)->Boolean={ false }): Boolean {
        val remaining = timeout(now)
        if (remaining < 500) return false
        // A slow origin must leave time for alternatives. Only retry early transient failures.
        val preferBackup=transient && hasNext && proven(options[(start+offset+1)%options.size])
        if (!repeated && transient && !preferBackup && (options.size == 1 || (deadline!! - now) > 9_000)) {
            repeated = true
        } else if (hasNext) {
            offset++
        } else return false
        resetStalls()
        return true
    }
}

/** Counter samples avoid a callback and allocation per rendered frame. */
internal class FrameWatch {
    private var last: Int? = null
    private var changedAt = 0L
    private var windowAt=0L
    private var windowFrames=0

    // The two 25 fps backups can produce a trickle of frames on unsupported decoders.
    // Require at least 12 rendered frames per second over a full observation window.
    fun tooSlow(now:Long,count:Int?):Boolean {
        if (count==null || windowAt==0L || now<windowAt || count<windowFrames) {
            windowAt=if (count==null) 0L else now
            windowFrames=count ?: 0
            return false
        }
        val elapsed=now-windowAt
        if (elapsed<6_000L) return false
        val slow=(count-windowFrames)*1000L < elapsed*12L
        windowAt=now
        windowFrames=count
        return slow
    }

    fun progressing(now: Long) = last != null && now - changedAt in 0L..2_500L

    fun frozen(now: Long, count: Int?, interlacedTrial:Boolean=false): Boolean {
        if (count == null || last != count || now < changedAt) {
            last = count
            changedAt = now
            return false
        }
        return now - changedAt >= (if (interlacedTrial) 4_000L else 8_000L)
    }

    fun reset() { last = null; windowAt=0L }
}

internal fun lowerLimit(requested: VideoLimit, height: Int): VideoLimit {
    val current = minOf(requested.height, if (height > 0) height else requested.height)
    return when {
        current > 720 -> VideoLimit.HD
        current > 480 -> VideoLimit.SD
        else -> VideoLimit.SAVE
    }
}

/** One instance per visible player. All calls and callbacks run on the main looper. */
@androidx.annotation.OptIn(UnstableApi::class)
internal class Playback(
    context: Context,
    private val surface: SurfaceView,
    private val onStatus: (String) -> Unit,
    private val onPlaying: (Boolean) -> Unit,
    dataSource: androidx.media3.datasource.DataSource.Factory? = null,
    private val sync:SyncRenderers=SyncRenderers(context)
) : LiveEngine {
    private val handler = Handler(Looper.getMainLooper())
    private val health = SourceHealth(context)
    private var verified: ((Source,Long,Int,Boolean)->Unit)? = null
    override fun onVerified(receive:(Source,Long,Int,Boolean)->Unit) { verified=receive }
    private val network = context.getSystemService(ConnectivityManager::class.java)
    override fun timing(ms:Int) { sync.delayMs=ms }
    override val selectedLanguages get()=tracks.description()
    private var lastTransfer=""
    private var segmentBps=0
    private var segmentHeight=0
    private var lastSample=0L
    override val downloadRate get()=if(SystemClock.elapsedRealtime()-lastSample in 0L..15_000L) lastTransfer else ""
    private val player = ExoPlayer.Builder(context,sync)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource ?: DefaultHttpDataSource.Factory()
            .setConnectTimeoutMs(4_000).setReadTimeoutMs(6_000)))
        .setLoadControl(DefaultLoadControl.Builder()
            .setBufferDurationsMs(4_000, 14_000, 900, 1_800)
            .setTargetBufferBytes(DeviceProfile.of(context).bufferMiB * 1024 * 1024)
            .build())
        .setAudioAttributes(AudioAttributes.DEFAULT, true)
        .setHandleAudioBecomingNoisy(true)
        .build().apply {
            setVideoSurfaceView(surface)
            // Inspect only media already fetched by this player. No speed test traffic.
            addAnalyticsListener(object:AnalyticsListener {
                override fun onLoadCompleted(eventTime:AnalyticsListener.EventTime,loadEventInfo:LoadEventInfo,
                                             mediaLoadData:MediaLoadData) {
                    if (closed || local!=null || mediaLoadData.dataType!=C.DATA_TYPE_MEDIA ||
                        loadEventInfo.uri.scheme !in listOf("https","http")) return
                    val format=mediaLoadData.trackFormat
                    if (mediaLoadData.trackType==C.TRACK_TYPE_VIDEO || (format?.height ?: 0)>0) {
                        val rate=segmentRate(loadEventInfo.bytesLoaded,mediaLoadData.mediaStartTimeMs,mediaLoadData.mediaEndTimeMs)
                        if (rate>0) {
                            segmentHeight=format?.height ?: 0
                            segmentBps=rate
                        }
                    }
                    val sample=measuredRate(loadEventInfo.bytesLoaded,loadEventInfo.loadDurationMs)
                    if(sample.isNotBlank()) {
                        lastTransfer=sample
                        lastSample=SystemClock.elapsedRealtime()
                        report(pictureSize)
                    }
                }
            })
        }

    private val app=context.applicationContext
    override var shift:TimeShift?=null
        private set
    private var local:android.net.Uri?=null

    private fun clearShift() {
        shift?.stop()
        shift=null
        local=null
    }

    override fun timeShift(minutes:Int) {
        if(closed) return
        val origin=activeSource ?: return
        val wasLocal=local!=null
        clearShift()
        if(wasLocal) { cancelAttempt();wanted=true;recovery.ready();connect() }
        if(minutes !in listOf(5,15,30,60)) return
        if(!HlsRecorder.accepts(origin.url)) { app.note(liveText("این مسیر برای بازپخش سازگار نیست", "This source does not support timeshift"));return }
        val capture=TimeShift(app,origin,minutes)
        shift=capture
        app.note(liveText("بازپخش پس از دریافت دو بخش آماده می‌شود", "Timeshift needs two segments to start"))
        capture.start({ uri ->
            if (capture===shift && !closed && origin==activeSource) {
                val pause=!wanted
                cancelAttempt()
                local=uri
                recovery.ready()
                wanted=true
                connect()
                if(pause) toggle()
                app.note(liveText("بازپخش آماده است", "Timeshift ready"))
            }
        },{
            if(capture===shift && !closed) {
                timeShift(0)
                app.note(liveText("بازپخش متوقف شد. منبع یا فضای آزاد را بررسی کنید", "Timeshift stopped. Check the source and free space"))
            }
        })
    }
    override fun rewind(delta:Long) {
        if(local==null || player.duration<=0) { app.note(liveText("بازپخش هنوز آماده نیست", "Timeshift not ready"));return }
        val end=(player.duration-500).coerceAtLeast(0L)
        if(delta==0L) player.seekToDefaultPosition()
        else player.seekTo((player.currentPosition+delta).coerceIn(0L,end))
        if(!wanted) { wanted=true; player.play();update() }
        frames.reset()
    }

    private val session = MediaSession(context, "KashiLive").apply {
        setCallback(object : MediaSession.Callback() {
            override fun onPlay() { if (!wanted) toggle() }
            override fun onPause() { if (wanted) toggle() }
            override fun onStop() { onPause() }
            override fun onRewind() { rewind(-30000) }
            override fun onFastForward() { rewind(30000) }
        }, handler)
    }
    private var closed = false
    private var wanted = false
    private var sources = emptyList<Source>()
    private var recovery = Recovery(sources)
    private val comeback = Comeback()
    override val activeSource: Source? get() = recovery.current
    private var attempt = 0L
    private var listener: Player.Listener? = null
    private var connection: ConnectivityManager.NetworkCallback? = null
    private var timer: Runnable? = null
    private var buffering = false
    private var frame = false
    private var ratio = 0.0
    private var container: FrameLayout? = null
    private val resize = View.OnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> fitSurface() }
    private var caption: (String) -> Unit = {}

    private var pictureSize = ""
    private var report: (String) -> Unit = {}
    override val resolution: String get() = pictureSize
    override fun onResolution(receive: (String) -> Unit) {
        report = receive
        report(pictureSize)
    }

    private var variants=emptyMap<Int,androidx.media3.common.TrackSelectionOverride>()
    override val heights get()=variants.keys.toList()
    override val videoInfo get()=if (frame && !closed) videoDetails(player.videoFormat,
        if (segmentHeight==player.videoSize.height || segmentHeight<=0 && variants.size<=1) segmentBps else 0) else ""
    private val pictureSwitch=PictureSwitch()
    private var preference = VideoLimit.AUTO
    private var limited = false
    private var connectedAt = 0L
    private var startupMs = -1L
    private var stalls = 0
    private var stalledAt = 0L
    private var bufferingMs = 0L
    private val frames = FrameWatch()

    override fun onCaption(receive: (String) -> Unit) { caption = receive }

    // Media3 can exceed a cap if there is no matching supported variant. Never suppress video.
    override fun quality(value: VideoLimit) {
        if (closed) return
        pictureSwitch.request(if (frame && local==null && variants.size>1 && value.height in variants &&
            player.videoSize.height!=value.height) value.height else 0)
        preference = value
        limited = false
        applyLimit(value)
    }

    private fun applyLimit(value: VideoLimit) {
        val current=player.trackSelectionParameters
        val next=current.buildUpon().clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .setMaxVideoSize(Int.MAX_VALUE,if (value==VideoLimit.SAVE) Int.MAX_VALUE else value.height)
            .setForceLowestBitrate(value==VideoLimit.SAVE)
            .apply {
                if (!limited && variants.size>1) variants[value.height]?.let { setOverrideForType(it) }
            }.build()
        if (next!=current) player.trackSelectionParameters=next
    }

    private val tracks=TrackMenu(app,player)
    private var stationId=""
    private var discontinuity:()->Unit={}
    override fun onDiscontinuity(receive:()->Unit) { discontinuity=receive }
    override fun station(id:String) { stationId=id }
    override val moving get()=!closed && player.isPlaying
    private val timeWindow=androidx.media3.common.Timeline.Window()
    override val positionMs:Long get() {
        if (closed || player.currentTimeline.isEmpty) return 0
        val window=player.currentTimeline.getWindow(player.currentMediaItemIndex,timeWindow)
        val origin=if (window.windowStartTimeMs!=C.TIME_UNSET) window.windowStartTimeMs else window.positionInFirstPeriodMs
        return origin+player.currentPosition
    }
    override fun options(captions:Boolean):List<StreamOption> =
        if(closed || activeSource==null) emptyList() else tracks.options(captions) { caption("") }

    private fun fitSurface() {
        val box = container ?: return
        val (w, h) = fitVideo(box.width - box.paddingLeft - box.paddingRight,
            box.height - box.paddingTop - box.paddingBottom, ratio) ?: return
        val params = surface.layoutParams as? FrameLayout.LayoutParams ?: return
        if (params.width == w && params.height == h && params.gravity == Gravity.CENTER) return
        params.width = w
        params.height = h
        params.gravity = Gravity.CENTER
        surface.layoutParams = params
    }

    private fun setVideoSize(size: VideoSize) {
        if (size.width <= 0 || size.height <= 0) return
        pictureSize = "${size.width}×${size.height}"
        report(pictureSize)
        val parent = surface.parent as? FrameLayout ?: return
        if (container !== parent) {
            container?.removeOnLayoutChangeListener(resize)
            container = parent
            parent.addOnLayoutChangeListener(resize)
        }
        ratio = size.width.toDouble() * size.pixelWidthHeightRatio / size.height
        fitSurface()
    }

    override fun start(name: String, sources: List<Source>) {
        if (closed) return
        this.sources = sources.toList()
        session.setMetadata(MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, name).build())
        session.isActive = true
        comeback.newChannel()
        reconnect()
    }

    override fun retry() {
        comeback.renew()
        reconnect()
    }

    private fun reconnect() {
        if (closed) return
        clearShift()
        cancelAttempt()
        quality(preference)
        wanted = true
        recovery = Recovery(health.retrySources(sources))
        connect()
    }

    override fun toggle() {
        if (closed) return
        if (wanted) {
            wanted = false
            frames.reset()
            recovery.resetStalls()
            stalledAt = 0L
            buffering = false
            cancelTimer()
            stopWatchingNetwork()
            player.pause()
            publish(PlaybackState.STATE_PAUSED, liveText("پخش متوقف است", "Playback stopped"))
        } else if(local!=null && listener!=null) {
            wanted=true
            recovery.ready()
            if(player.playbackState==Player.STATE_IDLE) { player.seekToDefaultPosition();player.prepare() }
            player.play()
            update()
        } else if (listener != null && player.playbackState == Player.STATE_READY && (frame || audioOnly())) {
            wanted = true
            recovery.ready()
            buffering = false
            waitForVideo()
            player.play()
            update()
        } else retry()
    }

    private fun publish(state: Int, message: String) {
        val playing = state == PlaybackState.STATE_PLAYING
        surface.keepScreenOn = wanted
        session.setPlaybackState(PlaybackState.Builder()
            .setActions(PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP or
                (if (local!=null) PlaybackState.ACTION_REWIND or PlaybackState.ACTION_FAST_FORWARD else 0L))
            .setState(state, PlaybackState.PLAYBACK_POSITION_UNKNOWN, if (playing) 1f else 0f)
            .build())
        onPlaying(wanted)
        onStatus(message)
    }

    private fun cancelTimer() {
        timer?.let { handler.removeCallbacks(it) }
        timer = null
    }

    private fun later(ms: Long, action: () -> Unit) {
        cancelTimer()
        val id = attempt
        val task = Runnable {
            if (!closed && wanted && id == attempt) {
                timer = null
                action()
            }
        }
        timer = task
        handler.postDelayed(task, ms)
    }

    private fun cancelAttempt() {
        attempt++
        cancelTimer()
        stopWatchingNetwork()
        listener?.let { player.removeListener(it) }
        listener = null
        pictureSwitch.request()
        variants=emptyMap()
        limited=false
        applyLimit(preference)
        player.stop()
        player.clearMediaItems()
        caption("")
        if (!closed) { discontinuity(); tracks.reset(stationId) }
        pictureSize = ""
        lastTransfer = ""
        segmentBps=0
        segmentHeight=0
        if (!closed) report("")
        frames.reset()
        buffering = false
        frame = false
        ratio = 0.0
    }

    private fun stopWatchingNetwork() {
        connection?.let { runCatching { network?.unregisterNetworkCallback(it) } }
        connection = null
    }

    // Watch only during a real outage, with no background service and no periodic polling.
    private fun offline() = network?.let { cm ->
        runCatching { cm.activeNetwork == null }.getOrDefault(false)
    } ?: false

    private fun waitForConnection() {
        publish(PlaybackState.STATE_BUFFERING, liveText("اتصال اینترنت را بررسی کنید", "Check the internet connection"))
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(n: Network) {
                if (connection === this && wanted && !closed) reconnect()
            }
        }
        connection = callback
        try {
            network?.registerDefaultNetworkCallback(callback, handler)
        } catch (_: RuntimeException) {
            connection = null
            stopWithError(liveText("اتصال اینترنت را بررسی کنید و دوباره تلاش کنید", "Check the connection and try again"))
        }
    }

    private fun connect() {
        val source = recovery.current ?: return stopWithError(liveText("این شبکه منبع پخش ندارد", "No source for this channel"))
        if (local==null && offline()) return waitForConnection()
        connectedAt = SystemClock.elapsedRealtime()
        recovery.resetStalls()
        startupMs = -1L
        stalls = 0
        stalledAt = 0L
        bufferingMs = 0L
        val id = attempt
        val events = object : Player.Listener {
            override fun onTracksChanged(tracks:Tracks) {
                if (attempt!=id || closed) return
                this@Playback.tracks.changed(tracks)
                variants=videoTracks(tracks)
                if (!limited && preference!=VideoLimit.AUTO && preference!=VideoLimit.SAVE) applyLimit(preference)
                report(pictureSize)
            }
            override fun onCues(cueGroup: CueGroup) {
                if (attempt == id) caption(cueGroup.cues.mapNotNull { it.text }.joinToString("\n"))
            }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (id == attempt) setVideoSize(videoSize)
            }
            override fun onRenderedFirstFrame() {
                if (id != attempt) return
                frame = true
                setVideoSize(player.videoSize)
                update()
            }
            override fun onEvents(player: Player, events: Player.Events) {
                if (id == attempt) update()
            }
            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (id == attempt && !playWhenReady && wanted &&
                    (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS ||
                     reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY)) toggle()
            }
            override fun onPlayerError(error: PlaybackException) {
                if (id != attempt || !wanted) return
                val transient = error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
                    error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW
                fail(transient, error.errorCode)
            }
        }
        listener = events
        player.addListener(events)
        val mime = if (source.url.substringBefore('?').endsWith(".mpd", true))
            MimeTypes.APPLICATION_MPD else MimeTypes.APPLICATION_M3U8
        waitForVideo()
        val media=MediaItem.Builder().setMediaId(id.toString())
            .setUri(local ?: android.net.Uri.parse(source.url)).setMimeType(mime)
            .apply { if(local!=null) setLiveConfiguration(MediaItem.LiveConfiguration.Builder().setTargetOffsetMs(3500)
                .setMinPlaybackSpeed(1f).setMaxPlaybackSpeed(1f).build()) }.build()
        if (local==null) player.setMediaItem(media)
        else player.setMediaSource(androidx.media3.exoplayer.hls.HlsMediaSource.Factory(
            androidx.media3.datasource.FileDataSource.Factory()).createMediaSource(media))
        player.prepare()
        player.play()
    }

    private fun waitForVideo() {
        if (buffering) return
        buffering = true
        publish(PlaybackState.STATE_BUFFERING, if (frame) liveText("در حال دریافت تصویر…", "Waiting for video…") else liveText("در حال اتصال…", "Connecting…"))
        later(if(local!=null) 20000 else recovery.timeout(SystemClock.elapsedRealtime())) {
            if (local == null && startupMs < 0 && recovery.finishStartup(player.totalBufferedDuration)) {
                later(6_000) { fail(transient = !recovery.hasNext) }
            } else fail(transient = !recovery.hasNext)
        }
    }

    private fun downshift() {
        if (limited || preference != VideoLimit.AUTO || audioOnly()) return
        limited = true
        applyLimit(lowerLimit(preference,player.videoSize.height))
    }

    private fun observe(since: Long, stable: Boolean = false) {
        later(2_000) {
            if (!player.isPlaying || buffering) return@later
            val now = SystemClock.elapsedRealtime()
            val visible = frame && surface.isShown && surface.holder.surface.isValid &&
                player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO)
            val count = if (visible) player.videoDecoderCounters?.run {
                ensureUpdated()
                renderedOutputBufferCount
            } else null
            if (visible && pictureSwitch.needsRestart(now,player.videoFormat?.height ?: 0,player.videoSize.height)) {
                // Recreate a stale decoder once on the same item. Keep VOD position and track preferences.
                val live=player.isCurrentMediaItemLive
                frames.reset()
                frame=false
                waitForVideo()
                player.stop()
                if (live) player.seekToDefaultPosition()
                player.prepare()
                return@later
            }
            val interlacedTrial=local==null && recovery.current?.let(health::needsProof)==true
            if (frames.frozen(now, count, interlacedTrial) || interlacedTrial && frames.tooSlow(now,count)) {
                if (local==null) recovery.current?.let { health.frozen(it) }
                recovery.frozenVideo()
                downshift()
                fail(transient = !interlacedTrial && !recovery.hasNext)
                return@later
            }
            val sustained = stable || (now - since >= 10_000L && (frames.progressing(now) || audioOnly()))
            if (!stable && sustained) {
                val replaced = recovery.stable()
                comeback.played()
                recovery.current?.let {
                    if(local==null) {
                        health.stable(it,startupMs,stalls,bufferingMs,replaced,
                            if (preference == VideoLimit.AUTO && !limited) player.videoSize.height else 0)
                        health.rememberPicture(stationId,player.videoSize.height)
                    }
                    verified?.invoke(it,startupMs,stalls,audioOnly())
                }
            }
            if (limited && now - since >= qualityHoldMs(stalls,preference==VideoLimit.AUTO) && frames.progressing(now)) quality(preference)
            if (player.isPlaying && !buffering && !closed) observe(since,sustained)
        }
    }

    private fun audioOnly() = player.currentTracks.isTypeSelected(C.TRACK_TYPE_AUDIO) &&
        !player.currentTracks.isTypeSelected(C.TRACK_TYPE_VIDEO)

    private fun update() {
        if (!wanted || closed || listener == null) return
        when {
            player.playbackState == Player.STATE_ENDED -> fail(false)
            player.playbackSuppressionReason != Player.PLAYBACK_SUPPRESSION_REASON_NONE -> {
                cancelTimer()
                frames.reset()
                recovery.resetStalls()
                stalledAt = 0L
                buffering = false
                recovery.ready()
                publish(PlaybackState.STATE_PAUSED, liveText("منتظر آزاد شدن صدا…", "Waiting for audio…"))
            }
            player.isPlaying && (frame || audioOnly()) -> if (buffering || timer == null) {
                val now = SystemClock.elapsedRealtime()
                if (startupMs < 0L) startupMs = now - connectedAt
                if (stalledAt != 0L) {
                    bufferingMs += (now - stalledAt).coerceAtLeast(0)
                    stalledAt = 0L
                }
                buffering = false
                recovery.ready()
                publish(PlaybackState.STATE_PLAYING, "")
                observe(now)
            }
            else -> {
                if (!buffering && startupMs >= 0 && player.playbackState == Player.STATE_BUFFERING) {
                    frames.reset()
                    stalls++
                    stalledAt = SystemClock.elapsedRealtime()
                    if (local == null && recovery.rebuffer(stalledAt)) {
                        fail(transient = false)
                        return
                    }
                    waitForVideo()
                    downshift()
                } else waitForVideo()
            }
        }
    }

    private fun fail(transient: Boolean, errorCode: Int? = null) {
        if (local!=null) {
            if(errorCode==PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                player.seekToDefaultPosition()
                player.prepare()
                return
            }
            app.note(liveText("ادامه از پخش مستقیم", "Resuming live TV"))
            timeShift(0)
            return
        }
        clearShift()
        cancelAttempt()
        if (offline()) return waitForConnection()
        recovery.current?.let {
            if (errorCode != null) health.failed(it, errorCode)
            health.rejectTrial(it)
        }
        val retrySame=transient && recovery.current?.let(health::needsProof)!=true
        if (!recovery.advance(SystemClock.elapsedRealtime(), retrySame) { health.recentSuccess(listOf(it)) }) {
            val wait = comeback.next(connection = errorCode == null || errorCode in CONNECTION_ERRORS)
            if (wait != null) {
                publish(PlaybackState.STATE_BUFFERING, liveText("ارتباط قطع شد. خودش دوباره وصل می‌شود…", "Connection lost. Reconnecting automatically…"))
                later(wait) { reconnect() }
                return
            }
            stopWithError(liveText("پخش این شبکه ممکن نشد. دوباره تلاش کنید یا شبکه را عوض کنید.", "Playback failed. Retry or switch channels."))
            return
        }
        publish(PlaybackState.STATE_BUFFERING, liveText("تلاش دوباره برای اتصال…", "Reconnecting…"))
        later(250) { connect() }
    }

    private fun stopWithError(message: String) {
        wanted = false
        publish(PlaybackState.STATE_ERROR, message)
    }

    override fun close() {
        if (closed) return
        closed = true
        clearShift()
        wanted = false
        cancelAttempt()
        container?.removeOnLayoutChangeListener(resize)
        container = null
        surface.keepScreenOn = false
        session.isActive = false
        session.release()
        player.clearVideoSurfaceView(surface)
        player.release()
    }
}
