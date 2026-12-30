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
        val started = SystemClock.elapsedRealtime()
        val live = Playback(this,video,{}, {})
        engine = live
        // Debug classes are never minified. Keep the release engine free of test hooks.
        val player = Playback::class.java.getDeclaredField("player").run {
            isAccessible=true
            get(live) as ExoPlayer
        }
        player.volume=0f
        val errors = JSONArray()
        var done = false
        var stalls = 0
        var firstFrame = -1L
        fun frames() = player.videoDecoderCounters?.run { ensureUpdated(); renderedOutputBufferCount } ?: 0
        var initialFrames = 0
        var highWater = 0
        fun finishPath(outcome:String) {
            if (done || closed || test!=index) return
            done=true
            val rendered=(maxOf(highWater,frames())-initialFrames).coerceAtLeast(0)
            val result=if (outcome=="verified" && (firstFrame < 0 || rendered < 2 ||
                live.activeSource != expected || (recovery && errors.length()==0))) "unconfirmed" else outcome
            data.put("result",result).put("elapsedMs",SystemClock.elapsedRealtime()-started)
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
            highWater=maxOf(highWater,frames())
            main.postDelayed({sampleFrames()},500)
        }
        sampleFrames()
        player.addListener(object:Player.Listener {
            override fun onRenderedFirstFrame() {
                if(firstFrame<0) {
                    firstFrame=SystemClock.elapsedRealtime()-started
                    initialFrames=frames()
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
            finishPath(if (audioOnly) "audio only" else "verified")
        }
        live.station(id)
        live.start(id,sources)
        main.postDelayed({finishPath("timeout")},24000)
    }

    override fun onStop() {
        closed=true
        main.removeCallbacksAndMessages(null)
        engine?.close()
        engine=null
        super.onStop()
    }
}
