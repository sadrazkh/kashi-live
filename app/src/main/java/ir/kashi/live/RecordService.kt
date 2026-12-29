package ir.kashi.live

import android.app.*
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.os.SystemClock
import android.provider.DocumentsContract
import java.io.File
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean

class RecordService:Service() {
    companion object {
        // Both start/finish and activity subscriptions run on the main thread.
        internal var updateLanguage: (() -> Unit)? = null
            private set
        internal val observers = mutableSetOf<(Boolean) -> Unit>()
        @Volatile internal var running:String? = null
            private set(value) {
                field = value
                observers.toList().forEach { it(value != null) }
            }
        private const val CHANNEL = "recording"
        private const val STOP = "ir.kashi.live.STOP_RECORDING"
        fun stop(context:Context,id:String) {
            if (id==running) context.startService(Intent(context,RecordService::class.java).setAction(STOP).putExtra("id",id))
        }
    }

    internal var transfer:((String,OutputStream,()->Boolean,(Long)->Unit)->Long)? = null
    private val stopped = AtomicBoolean()
    @Volatile private var timedOut = false
    private val book by lazy { RecordBook(applicationContext) }
    private var task:Thread? = null
    // Main-thread only. A closing file may outlive its reservation by one network read.
    private var following:Intent? = null
    private var destroyed = false
    override fun onCreate() {
        super.onCreate()
        LiveLanguage.load(this)
    }
    override fun onBind(intent:Intent?) = null

    private fun notify(job:Capture) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL,liveText("ضبط برنامه", "Record program"),NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this,1,Intent(this,RecordService::class.java)
            .setAction(STOP).putExtra("id",job.id),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val library = PendingIntent.getActivity(this,2,Intent(this,RecordingsActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = Notification.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.presence_video_online).setContentTitle(liveText("ضبط ", "Recording ")+job.station)
            .setContentText(job.title).setContentIntent(library).setOngoing(true)
            .addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?,liveText("توقف ضبط", "Stop recording"),stop).build()).build()
        startForeground(712,notification)
    }

    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        val id = intent?.getStringExtra("id")
        if (intent?.action == STOP) {
            if (id==running) stopped.set(true)
            if (running==null) stopSelf()
            return START_NOT_STICKY
        }
        return begin(intent)
    }

    private fun begin(intent:Intent?):Int {
        val id = intent?.getStringExtra("id")
        val job = id?.let(book::get)
        val previous = running?.let(book::get)
        if (job != null && previous != null && job.id!=previous.id &&
            job.state==Capture.WAITING && job.from>=previous.until &&
            System.currentTimeMillis() in job.from until job.until &&
            (following==null || following?.getStringExtra("id")==id)) {
            following = intent
            return START_NOT_STICKY
        }
        if (job == null || job.state != Capture.WAITING || running != null || job.until<=System.currentTimeMillis()) {
            if (job?.state==Capture.WAITING && job.id!=running)
                book.finish(job.copy(state=Capture.PARTIAL,note=liveText("زمان نامعتبر یا تداخل با ضبط دیگر", "Invalid time or recording conflict")))
            if (running==null) stopSelf()
            return START_NOT_STICKY
        }
        try { notify(job) } catch (_:RuntimeException) {
            book.finish(job.copy(state=Capture.PARTIAL,note=liveText("اندروید ضبط پس‌زمینه را نپذیرفت", "Android blocked background recording")))
            stopSelf()
            return START_NOT_STICKY
        }
        updateLanguage = { runCatching { notify(job) } }
        running = job.id
        stopped.set(false)
        val active = job.copy(state=Capture.ACTIVE,began=System.currentTimeMillis())
        book.put(active)
        val url = intent?.getStringExtra("url")
        task = kotlin.concurrent.thread(name="kashi-capture") {
            try { capture(active,url) }
            finally {
                android.os.Handler(mainLooper).post {
                    if (running==active.id) {
                        updateLanguage = null
                        running = null
                        val next = following
                        following = null
                        if (next!=null && !timedOut && !destroyed) begin(next)
                        if (running==null) {
                            stopForeground(STOP_FOREGROUND_REMOVE)
                            stopSelf()
                        }
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun capture(job:Capture, selected:String?) {
        val power = getSystemService(PowerManager::class.java)
        val lock = power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"KashiLive:Capture")
        var row = job
        var written = 0L
        var completed = false
        var reason = liveText("دریافت مسیر پخش ممکن نشد", "No stream available")
        val store=RecordingStore(this)
        val folder=book.folder
        var failedStorage=false
        var interruptions=0
        var switches=0
        var lastWritingUrl:String?=null
        fun progressNote() = listOfNotNull(
            if (interruptions>0) liveText("$interruptions وقفه", "Interruptions $interruptions") else null,
            if (switches>0) liveText("$switches تغییر منبع", "Source changes $switches") else null
        ).joinToString(" · ")
        var lostMs=0L
        var outage=0L
        var lastSave=0L
        fun done()=stopped.get() || System.currentTimeMillis()>=job.until
        try {
            lock.acquire((job.until-job.began+30_000).coerceIn(30_000,6*HOUR_MS+30_000))
            val options = if (job.channel.startsWith("m3u:")) Playlist(this).sources(job.channel)
                else Catalog(this).use { db ->
                    val base=db.sources(job.channel)
                    Refresh(this).use {
                        val sources = Playlist(this).alternatives(job.channel,it.sources(job.channel,base))
                        SourceHealth(this).order(sources,job.channel)
                    }
                }
            val source=options.firstOrNull { it.url==selected && HlsRecorder.accepts(it.url) }
                ?: options.firstOrNull { HlsRecorder.accepts(it.url) }
            reason=liveText("این منبع برای ضبط سازگار نیست", "Recording unsupported for this source")
            require(source!=null)
            val candidates=options.distinctBy { it.url }.filter {
                it.feed==source.feed && it.lang==source.lang && HlsRecorder.accepts(it.url)
            }.sortedByDescending {
                when {
                    it.url == selected -> 2
                    RecordProbe.verified(this,it.url) -> 1
                    else -> 0
                }
            }.take(5)
            require(candidates.isNotEmpty())
            val remaining=candidates.toMutableList()
            var nextCandidate=0
            val network=getSystemService(android.net.ConnectivityManager::class.java)
            var offlineBudget=300
            var attempts=0
            var empty=0
            var reachedEnd=false
            // A brief outage should not truncate an established recording after only two tries.
            while(!done() && attempts<16 && empty<maxOf(candidates.size*2,if(written>0) 5 else 2)) {
                // Do not burn the retry budget during a brief loss of the active network.
                if(written>0 && transfer==null && network!=null) {
                    while(offlineBudget>0 && !done() && network.activeNetwork==null) {
                        Thread.sleep(200)
                        offlineBudget--
                    }
                    if(done()) break
                }
                val option=remaining[nextCandidate++]
                attempts++
                val before=written
                var mp4=false
                var sink:OutputStream?=null
                var path:String?=null
                val counted=object:OutputStream() {
                    override fun write(b:Int) { write(byteArrayOf(b.toByte())) }
                    override fun write(b:ByteArray,off:Int,len:Int) {
                        failedStorage=true
                        if(sink==null) {
                            require(store.room(row,1*MIB,folder.isBlank()))
                            val (uri,out)=store.open(job,folder,mp4,attempts)
                            sink=out
                            path=uri
                            row=if(row.uri.isEmpty()) row.copy(uri=uri) else row.copy(parts=row.parts+uri)
                            book.put(row)
                        }
                        sink!!.write(b,off,len)
                        if (written==before && len>0) {
                            if (lastWritingUrl!=null && lastWritingUrl!=option.url) switches++
                            lastWritingUrl=option.url
                        }
                        if (outage>0) {lostMs+=SystemClock.elapsedRealtime()-outage;outage=0}
                        written+=len
                        failedStorage=false
                    }
                    override fun flush() {
                        failedStorage=true
                        sink?.flush()
                        failedStorage=false
                    }
                }
                val progress:(Long)->Unit={
                    val elapsed=SystemClock.elapsedRealtime()
                    if (lastSave==0L || elapsed-lastSave>=5000 || written-row.bytes>=2*MIB) {
                        lastSave=elapsed
                        row=row.copy(bytes=written,note=progressNote())
                        book.put(row)
                        failedStorage=true
                        require(store.room(row,0,folder.isBlank()))
                        failedStorage=false
                    }
                }
                reason=liveText("قطع دریافت یا پایان زودهنگام پخش", "Stream disconnected or ended early")
                try {
                    var ended=false
                    val mock=transfer
                    if(mock!=null) mock(option.url,counted,::done,progress)
                    else HlsRecorder.recordWith(option.url,counted,::done,progress,job.bitrate,
                        { mp4=it },{ throw java.io.IOException("Timeline gap") },onEnd={ ended=true })
                    reachedEnd=done()
                    if(written>before) {
                        if(!ended || reachedEnd || remaining.size==1) break
                        // An early ENDLIST is final for this source. Do not record it twice.
                        remaining.removeAt(--nextCandidate)
                        interruptions++
                        outage=SystemClock.elapsedRealtime()
                    }
                } catch(e:Exception) {
                    if(failedStorage || timedOut) throw e
                    if (e is IllegalArgumentException) reason=liveText("این منبع برای ضبط سازگار نیست", "Recording unsupported for this source")
                    if (written>before && !done()) {
                        interruptions++
                        outage=SystemClock.elapsedRealtime()
                    }
                    if(done()) { reachedEnd=true;break }
                    if (e is IllegalArgumentException && written==before) {
                        remaining.removeAt(--nextCandidate)
                        if(remaining.isEmpty()) break
                    }
                } finally {
                    try { sink?.close() } catch(e:Exception) { failedStorage=true;throw e }
                    if (path!=null && written==before) {
                        store.remove(path!!)
                        row=if (before==0L) row.copy(uri="") else row.copy(parts=row.parts.dropLast(1))
                    }
                    row=row.copy(bytes=written,note=progressNote())
                    book.put(row)
                }
                empty=if(written==before) empty+1 else 0
                if (nextCandidate>=remaining.size && !done()) {
                    nextCandidate=0
                    val waitSteps=if(written==0L) 10 else 10 shl (empty/candidates.size).coerceAtMost(2)
                    repeat(waitSteps) { if(!done()) Thread.sleep(200) }
                }
            }
            completed=written>0 && !timedOut && reachedEnd && outage==0L && interruptions==0
            if (completed) reason=""
        } catch (_:Exception) {
            // Preserve earlier files after an I/O or system failure.
        } finally {
            if (lock.isHeld) lock.release()
            if(failedStorage) reason=if(folder.isBlank()) liveText("فضا یا سقف ضبط را بررسی کنید", "Check free space and recording limit")
                else liveText("اتصال حافظه، فضای آزاد و دسترسی پوشه را بررسی کنید", "Check drive connection, free space and folder access")
            if(timedOut) reason=liveText("محدودیت زمان اندروید", "Android time limit")
            if(outage>0) lostMs+=SystemClock.elapsedRealtime()-outage
            if(switches>0) reason=listOf(reason,liveText("$switches تغییر منبع","Source changes $switches"))
                .filter { it.isNotBlank() }.joinToString(" · ")
            if(interruptions>0) reason=listOf(reason,(if (LiveLanguage.english) "Interruptions: $interruptions, approx. ${lostMs/1000} sec reconnecting" else "$interruptions وقفه، حدود ${lostMs/1000} ثانیه تا اتصال مجدد")).filter { it.isNotBlank() }.joinToString(" · ")
            if (!completed && !timedOut) android.os.Handler(mainLooper).post {
                applicationContext.note(liveText("ضبط ", "Recording ")+job.station+liveText(" ناتمام ماند · ", " incomplete · ")+reason)
            }
            book.finish(row.copy(state=if(completed) Capture.DONE else Capture.PARTIAL,bytes=written,
                ended=System.currentTimeMillis(),note=reason))
            runCatching {
                val library=PendingIntent.getActivity(this,3,Intent(this,RecordingsActivity::class.java)
                    .putExtra("saved",job.id),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                val status=if(completed) liveText("ضبط ذخیره شد", "Recording saved") else liveText("ضبط ناتمام ماند", "Recording incomplete")
                val result=Notification.Builder(this,CHANNEL)
                    .setSmallIcon(android.R.drawable.presence_video_online).setContentTitle("$status  ·  "+job.station)
                    .setContentText(if(completed) job.title else reason).setContentIntent(library).setAutoCancel(true).build()
                getSystemService(NotificationManager::class.java).notify(713,result)
            }
        }
    }

    override fun onTimeout(startId:Int,fgsType:Int) {
        timedOut = true
        stopped.set(true)
        task?.interrupt()
        stopSelf()
    }
    override fun onDestroy() {
        updateLanguage = null
        destroyed = true
        stopped.set(true)
        super.onDestroy()
    }
}
