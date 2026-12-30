package ir.kashi.live

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.SurfaceView
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URI

/** Debug harness for a dedicated emulator. Only reviewed catalog addresses are accepted. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class ProbeActivity : Activity() {
    private val main = Handler(Looper.getMainLooper())
    private val queue = ArrayDeque<Pair<String, List<Source>>>()
    private lateinit var report: File
    private lateinit var video: SurfaceView
    private var engine: Playback? = null
    private var closed = false
    private var index = 0

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val run = intent.getStringExtra("run").orEmpty()
        require(run.matches(Regex("[a-z0-9]{8,32}")))
        report = File(filesDir, "probe.jsonl")
        report.writeText(JSONObject().put("run",run).toString()+"\n")
        video = SurfaceView(this)
        setContentView(video)
        val mode = intent.getStringExtra("mode")
        Catalog(this).use { db ->
            for (id in intent.getStringExtra("stations").orEmpty().split(',').distinct().take(32)) {
                if (!id.matches(Regex("[a-zA-Z0-9_.+-]{1,90}"))) continue
                val sources = db.sources(id).take(5)
                if (sources.isEmpty()) {
                    report.appendText(JSONObject().put("id",id).put("result","missing").toString()+"\n")
                    continue
                }
                val chosen = when(mode) {
                    "mirror" -> sources.filter {
                        (id=="GEMFood2.tr" && it.url=="https://cp12.adabmedia.com/hls/gmfood2/stream.m3u8") ||
                        (id=="GEMKids.tr" && it.url=="https://cp12.adabmedia.com/hls/gmkid/stream.m3u8")
                    }.map { it.copy(url=it.url.replace("cp12.","cp13.")) }
                    "backup" -> sources.drop(1)
                    "primary" -> sources.take(1)
                    else -> sources
                }
                if (mode == "recovery") {
                    // Missing local asset gives a deterministic failure without network traffic.
                    queue.add(id to listOf(sources.first().copy(url="asset:///missing.m3u8"), sources.first()))
                } else if (chosen.isEmpty()) {
                    report.appendText(JSONObject().put("id",id).put("result","no backup").toString()+"\n")
                } else chosen.forEach { queue.add(id to listOf(it)) }
            }
        }
        video.post { next() }
    }

    private fun next() {
        if (closed) return
        if (queue.isEmpty()) {
            report.appendText("{\"complete\":true}\n")
            finish()
            return
        }
        val (id, sources) = queue.removeFirst()
        val test = ++index
        val expected = sources.last()
        val recovery = sources.size > 1
        val data = JSONObject().put("id",id).put("host",URI(expected.url).host)
            .put("recovery",recovery)
        val seconds = intent.getIntExtra("seconds",10).takeIf { it in setOf(10,30,120) } ?: 10
        data.put("seconds",seconds).put("api",android.os.Build.VERSION.SDK_INT)
        val started = SystemClock.elapsedRealtime()
        val live = Playback(this,video,{}, {})
        engine = live
        // Debug classes are never minified. Keep the release engine free of test hooks.
        val player = Playback::class.java.getDeclaredField("player").run {
            isAccessible=true
            get(live) as ExoPlayer
        }
        player.volume=0f
        player.addAnalyticsListener(object : androidx.media3.exoplayer.analytics.AnalyticsListener {
            override fun onVideoDecoderInitialized(
                eventTime: androidx.media3.exoplayer.analytics.AnalyticsListener.EventTime,
                decoderName: String, initializedTimestampMs: Long, initializationDurationMs: Long
            ) { data.put("decoder",decoderName) }
        })
        val errors = JSONArray()
        var done = false
        var stalls = 0
        var firstFrame = -1L
        fun frames() = player.videoDecoderCounters?.run { ensureUpdated(); renderedOutputBufferCount } ?: 0
        var initialFrames = 0
        var highWater = 0
        val trace=JSONArray()
        var sustained = false
        var lastProgress = 0L
        var longestGap = 0L
        fun finishPath(outcome:String) {
            if (done || closed || test!=index) return
            done=true
            val rendered=(maxOf(highWater,frames())-initialFrames).coerceAtLeast(0)
            val result=if (outcome=="verified" && (firstFrame < 0 || rendered < 2 ||
                live.activeSource != expected || (recovery && errors.length()==0))) "unconfirmed" else outcome
            val gap=if (lastProgress==0L) 0 else maxOf(longestGap,SystemClock.elapsedRealtime()-lastProgress)
            val status=if (result=="verified" && (gap>=8000L || !player.isPlaying)) "stalled" else result
            data.put("maxFrameGapMs",gap).put("trace",trace)
            data.put("result",status).put("elapsedMs",SystemClock.elapsedRealtime()-started)
                .put("firstFrameMs",firstFrame).put("renderedAfterFirst",rendered)
                .put("stalls",stalls).put("errors",errors)
            report.appendText(data.toString()+"\n")
            main.post {
                if (!closed && test==index) {
                    live.close()
                    engine=null
                    main.postDelayed({next()},300)
                }
            }
        }
        fun sampleFrames() {
            if (closed || done || test!=index) return
            val now=SystemClock.elapsedRealtime()
            val current=frames()
            player.videoFormat?.takeUnless { data.has("codec") }?.let { format ->
                data.put("codec",format.sampleMimeType)
                data.put("inputSize",JSONArray(listOf(format.width,format.height)))
                if (format.sampleMimeType=="video/avc") {
                    format.initializationData.firstOrNull()?.let { bytes ->
                        val start=when {
                            bytes.size>4 && bytes[3].toInt()==1 -> 4
                            bytes.size>3 && bytes[2].toInt()==1 -> 3
                            else -> 0
                        }
                        if (bytes.size>start && (bytes[start].toInt() and 31)==7) runCatching {
                            val sps=androidx.media3.container.NalUnitUtil.parseSpsNalUnit(bytes,start,bytes.size)
                            data.put("frameOnly",sps.frameMbsOnlyFlag)
                        }
                    }
                }
            }
            if (trace.length()<50) trace.put(JSONArray(listOf(now-started,player.playbackState,
                player.currentPosition,player.totalBufferedDuration,current,player.isLoading)))
            if (current>highWater && firstFrame>=0) {
                if (lastProgress!=0L) longestGap=maxOf(longestGap,now-lastProgress)
                lastProgress=now
            }
            highWater=maxOf(highWater,current)
            if (sustained && firstFrame>=0 && now-started-firstFrame>=seconds*1000L) {
                finishPath("verified")
                return
            }
            main.postDelayed({sampleFrames()},500)
        }
        sampleFrames()
        player.addListener(object:Player.Listener {
            override fun onRenderedFirstFrame() {
                if(firstFrame<0) {
                    firstFrame=SystemClock.elapsedRealtime()-started
                    initialFrames=frames()
                    lastProgress=SystemClock.elapsedRealtime()
                }
            }
            override fun onPlaybackStateChanged(state:Int) {
                if (firstFrame>=0 && state==Player.STATE_BUFFERING) stalls++
            }
            override fun onPlayerError(error:PlaybackException) {
                errors.put(error.errorCodeName)
                if (!recovery || errors.length()>1) finishPath("error")
            }
            override fun onTracksChanged(tracks:Tracks) {
                if (tracks.groups.isEmpty()) return
                for ((type,name) in listOf(C.TRACK_TYPE_AUDIO to "audio",C.TRACK_TYPE_TEXT to "subtitles")) {
                    val languages=tracks.groups.filter { it.type==type }.flatMap { group ->
                        (0 until group.length).mapNotNull { trackCode(group.getTrackFormat(it).language).ifEmpty { null } }
                    }.distinct()
                    data.put(name,JSONArray(languages))
                }
            }
        })
        live.onVerified { _,_,_,audioOnly ->
            data.put("width",player.videoSize.width).put("height",player.videoSize.height)
            if (audioOnly) finishPath("audio only") else sustained=true
        }
        live.station(id)
        live.start(id,sources)
        main.postDelayed({finishPath("timeout")},seconds*1000L+15000L)
    }

    override fun onStop() {
        closed=true
        main.removeCallbacksAndMessages(null)
        engine?.close()
        engine=null
        super.onStop()
    }
}
