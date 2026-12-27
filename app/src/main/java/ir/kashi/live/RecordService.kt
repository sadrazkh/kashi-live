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
        @Volatile internal var running:String? = null
            private set
        private const val CHANNEL = "recording"
        private const val STOP = "ir.kashi.live.STOP_RECORDING"
        fun stop(context:Context,id:String) {
            if (id==running) context.startService(Intent(context,RecordService::class.java).setAction(STOP).putExtra("id",id))
        }
    }

    internal var transfer:(String,OutputStream,()->Boolean,(Long)->Unit)->Long = HlsRecorder::record
    private val stopped = AtomicBoolean()
    @Volatile private var timedOut = false
    private val book by lazy { RecordBook(applicationContext) }
    private var task:Thread? = null
    // Main-thread only. A closing file may outlive its reservation by one network read.
    private var following:Intent? = null
    private var destroyed = false
    override fun onBind(intent:Intent?) = null

    private fun notify(job:Capture) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL,"ضبط برنامه",NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this,1,Intent(this,RecordService::class.java)
            .setAction(STOP).putExtra("id",job.id),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val library = PendingIntent.getActivity(this,2,Intent(this,RecordingsActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification = Notification.Builder(this,CHANNEL)
            .setSmallIcon(android.R.drawable.presence_video_online).setContentTitle("ضبط "+job.station)
            .setContentText(job.title).setContentIntent(library).setOngoing(true)
            .addAction(Notification.Action.Builder(null as android.graphics.drawable.Icon?,"توقف ضبط",stop).build()).build()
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
                book.finish(job.copy(state=Capture.PARTIAL,note="زمان نامعتبر یا تداخل با ضبط دیگر"))
            if (running==null) stopSelf()
            return START_NOT_STICKY
        }
        try { notify(job) } catch (_:RuntimeException) {
            book.finish(job.copy(state=Capture.PARTIAL,note="اندروید ضبط پس‌زمینه را نپذیرفت"))
            stopSelf()
            return START_NOT_STICKY
        }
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
        var reason = "دریافت مسیر پخش ممکن نشد"
        var path:File? = null
        var destination:Uri? = null
        try {
            lock.acquire((job.until-job.began+30_000).coerceIn(30_000,6*HOUR_MS+30_000))
            val options = if (job.channel.startsWith("m3u:")) Playlist(this).sources(job.channel)
                else Catalog(this).use { db ->
                    val base = db.sources(job.channel)
                    Refresh(this).use { SourceHealth(this).order(it.sources(job.channel,base),job.channel) }
                }
            val source = if (selected!=null) options.firstOrNull { it.url==selected } else
                options.firstOrNull { it.url.substringBefore('?').endsWith(".m3u8",true) }
            require(source!=null && source.url.startsWith("https://"))
            val candidates = (listOf(source) + options).distinctBy { it.url }.filter {
                it.feed==source.feed && it.lang==source.lang && it.url.startsWith("https://") &&
                    it.url.endsWith(".m3u8",true)
            }.take(5)
            require(candidates.isNotEmpty())
            val fileName = "Kashi-"+job.station.replace(Regex("[^\\p{L}0-9_-]"),"_").take(36)+"-"+job.id.take(12)+".ts"
            val tree = book.folder
            reason = "فضای کافی یا دسترسی به محل ذخیره وجود ندارد"
            val stream:OutputStream
            if (tree.isEmpty()) {
                val dir = File(noBackupFilesDir,"recordings")
                require((dir.isDirectory || dir.mkdirs()) && dir.usableSpace>96L*1024*1024)
                path = File(dir,fileName)
                require(path.createNewFile())
                destination = Uri.fromFile(path)
                stream = path.outputStream()
            } else {
                val root = Uri.parse(tree)
                val folder = DocumentsContract.buildDocumentUriUsingTree(root,DocumentsContract.getTreeDocumentId(root))
                destination = requireNotNull(DocumentsContract.createDocument(contentResolver,folder,"video/mp2t",fileName))
                stream = requireNotNull(contentResolver.openOutputStream(destination,"w"))
            }
            stream.buffered(64*1024).use { out ->
                row = row.copy(uri=destination.toString())
                book.put(row)
                var lastSave = 0L
                reason = "قطع دریافت یا خطای ذخیره‌سازی"
                val counted = object:OutputStream() {
                    override fun write(b:Int) { out.write(b); written++ }
                    override fun write(b:ByteArray,off:Int,len:Int) { out.write(b,off,len); written+=len }
                    override fun flush() { out.flush() }
                }
                for ((i,option) in candidates.withIndex()) {
                    if (stopped.get() || System.currentTimeMillis()>=job.until) break
                    try {
                        transfer(option.url,counted,{
                            stopped.get() || System.currentTimeMillis() >= job.until
                        }) { n ->
                            val elapsed = SystemClock.elapsedRealtime()
                            if (lastSave == 0L || elapsed-lastSave>=5000) {
                                lastSave = elapsed
                                book.put(row.copy(bytes=n))
                                if ((path?.usableSpace ?: Long.MAX_VALUE)<64L*1024*1024) {
                                    reason = "فضای ذخیره کم است"
                                    throw java.io.IOException(reason)
                                }
                            }
                        }
                        if (written > 0) break
                    } catch (failure:Exception) {
                        if (written>0 || i==candidates.lastIndex || stopped.get()) throw failure
                    }
                }
            }
            completed = written>0 && !timedOut && (System.currentTimeMillis()>=job.until || stopped.get())
            reason = if (completed) "" else "جریان پخش زودتر پایان یافت"
        } catch (_:IllegalArgumentException) {
            if (destination!=null) reason = "این منبع برای ضبط سازگار نیست"
        } catch (_:Exception) {
            // Retain any complete TS packets already saved.
        } finally {
            if (lock.isHeld) lock.release()
            if (path != null) written = path.length()
            if (written == 0L && destination!=null) {
                runCatching { if (path!=null) path.delete() else DocumentsContract.deleteDocument(contentResolver,destination) }
                row = row.copy(uri="")
            }
            if (!completed && !timedOut) android.os.Handler(mainLooper).post {
                applicationContext.note("ضبط "+job.station+" ناتمام ماند · "+reason)
            }
            book.finish(row.copy(state=if(completed) Capture.DONE else Capture.PARTIAL,bytes=written,
                ended=System.currentTimeMillis(),note=if (timedOut) "محدودیت زمان اندروید" else reason))
        }
    }

    override fun onTimeout(startId:Int,fgsType:Int) {
        timedOut = true
        stopped.set(true)
        task?.interrupt()
        stopSelf()
    }
    override fun onDestroy() {
        destroyed = true
        stopped.set(true)
        super.onDestroy()
    }
}
