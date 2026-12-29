package ir.kashi.live

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/** The manifest never points to the file currently being written. Only generated relative names are used. */
internal class ShiftWindow(val dir:File, private val span:Long, private val budget:Long):OutputStream() {
    private data class Piece(val file:File,val duration:Long,val size:Long,val sequence:Long)
    private val items=java.util.ArrayDeque<Piece>()
    private var next=0L
    private var out:OutputStream?=null
    private var pending:File?=null
    private var init:File?=null
    private var target=1L
    private var fragmented=false
    @Volatile var length=0L
        private set
    @Volatile var bytes=0L
        private set
    val index=File(dir,"live.m3u8")
    init { require(span>0 && budget>0 && (dir.mkdirs() || dir.isDirectory)) }
    fun format(value:Boolean) { fragmented=value }
    override fun write(b:Int) { write(byteArrayOf(b.toByte())) }
    override fun write(b:ByteArray,off:Int,len:Int) {
        if (out==null) {
            if (dir.usableSpace<128*MIB) throw IOException("Low space")
            val file=File(dir,if (fragmented && init==null) "init.mp4" else "$next."+(if(fragmented) "m4s" else "ts"))
            pending=file
            out=file.outputStream().buffered(65536)
        }
        out!!.write(b,off,len)
    }
    override fun flush() { out?.flush() }
    override fun close() { out?.close();out=null;pending?.delete();pending=null }
    @Synchronized fun commit(ms:Long) {
        val file=requireNotNull(pending)
        out?.close()
        out=null
        pending=null
        if(ms==0L) { require(fragmented && init==null);init=file;return }
        require(ms in 1..120000L)
        val n=file.length()
        require(n in 1..budget)
        items.addLast(Piece(file,ms,n,next++))
        length+=ms
        bytes+=n
        target=maxOf(target,(ms+999)/1000)
        val retired=mutableListOf<File>()
        while (items.size>1 && (length>span || bytes>budget || items.size>1200)) {
            val old=items.removeFirst()
            length-=old.duration
            bytes-=old.size
            retired.add(old.file)
        }
        val text=buildString {
            appendLine("#EXTM3U")
            appendLine("#EXT-X-VERSION:7")
            appendLine("#EXT-X-TARGETDURATION:$target")
            appendLine("#EXT-X-MEDIA-SEQUENCE:${items.first.sequence}")
            if (init!=null) appendLine("#EXT-X-MAP:URI=\"init.mp4\"")
            for (entry in items) {
                appendLine("#EXTINF:${entry.duration/1000.0},")
                appendLine(entry.file.name)
            }
        }
        val temp=File(dir,"pending.txt")
        temp.writeText(text)
        Files.move(temp.toPath(),index.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING)
        retired.filterNot { it in pinned }.forEach { it.delete() }
    }

    // Retain references only while copying. A channel switch may close the rolling window during export.
    private var pinned=emptySet<File>()
    private var closed=false
    @Synchronized fun pin():Pair<Long,List<File>> {
        require(!closed && items.isNotEmpty() && pinned.isEmpty())
        val files=listOfNotNull(init)+items.map { it.file }
        pinned=files.toSet()
        return length to files
    }
    @Synchronized fun release():Boolean {
        val current=items.mapTo(mutableSetOf()) { it.file }
        pinned.filter { it !in current && it!=init }.forEach { it.delete() }
        pinned=emptySet()
        if (closed) dir.deleteRecursively()
        return closed
    }
    @Synchronized fun clear():Boolean {
        closed=true
        runCatching { close() }
        items.clear()
        if(pinned.isNotEmpty()) return false
        dir.deleteRecursively()
        return true
    }
}

internal class TimeShift(context:Context,private val source:Source,val minutes:Int) {
    private val app=context.applicationContext
    private val main=Handler(Looper.getMainLooper())
    private val stopped=AtomicBoolean()
    @Volatile var window:ShiftWindow?=null
        private set
    private val root=File(app.cacheDir,"timeshift")
    companion object {
        private val saving=AtomicBoolean()
        private val active=mutableSetOf<File>()
        private fun session(root:File):File = synchronized(active) {
            root.mkdirs()
            root.listFiles()?.filter { it !in active && it.name.startsWith("session-") }?.forEach { it.deleteRecursively() }
            File(root,"session-"+UUID.randomUUID()).also { active.add(it) }
        }
        private fun retire(dir:File) { dir.deleteRecursively(); synchronized(active) { active.remove(dir) } }
    }

    fun start(ready:(Uri)->Unit,failed:()->Unit) {
        kotlin.concurrent.thread(name="kashi-shift",isDaemon=true) {
            val dir=session(root)
            try {
                val cap=minOf(minutes*24*MIB,dir.parentFile!!.usableSpace/2)
                require(cap>=32*MIB)
                val ring=ShiftWindow(dir,minutes*60000L,cap)
                window=ring
                var seen=0
                HlsRecorder.recordWith(source.url,ring,stopped::get,{},2500000,ring::format,
                    { throw IOException("Live gap") }) { duration ->
                    ring.commit(duration)
                    if (duration>0 && ++seen==2) main.post { if(!stopped.get()) ready(Uri.fromFile(ring.index)) }
                }
            } catch (_:Exception) {
                // Return to direct playback if the stream changes format or the local volume fills up.
            } finally {
                if(!stopped.get()) main.post { if(!stopped.get()) failed() }
                if (window?.clear()!=false) retire(dir)
            }
        }
    }
    fun stop() { stopped.set(true) }

    fun save(channel:Channel):Boolean {
        val ring=window
        if (ring==null || ring.length==0L) {app.note(liveText("هنوز بخشی آماده نیست", "No segments ready"));return false}
        if(!saving.compareAndSet(false,true)) {app.note(liveText("ذخیره در حال انجام است", "Already saving"));return false}
        // Pin before a source switch retires the rolling window. Copy bytes only on the worker.
        val snapshot = runCatching { ring.pin() }.getOrElse {
            saving.set(false)
            app.note(liveText("هنوز بخشی آماده نیست", "No segments ready"))
            return false
        }
        app.note(liveText("در حال ذخیرهٔ بازپخش", "Saving timeshift"))
        kotlin.concurrent.thread(name="save-replay") {
            val storage=RecordingStore(app)
            var output:String?=null
            val result=runCatching {
                val (length,files)=snapshot
                val size=files.sumOf { it.length() }
                val now=System.currentTimeMillis()
                val book=RecordBook(app)
                val job=Capture(channel.id,channel.displayName,liveText("بازپخش", "Timeshift"),now-length,now,state=Capture.DONE,
                    began=now-length,ended=now)
                val folder=book.folder
                require(storage.room(job,size,folder.isBlank()))
                val (uri,sink)=storage.open(job,folder,files.first().name=="init.mp4",1)
                output=uri
                sink.use { out -> files.forEach { f -> f.inputStream().use { it.copyTo(out,65536) } } }
                require(book.archive(job.copy(uri=uri,bytes=size)))
                liveText("بازپخش در ضبط‌های من ذخیره شد", "Timeshift saved in My recordings")
            }.getOrElse {
                output?.let(storage::remove)
                liveText("ذخیره نشد. فضای آزاد و پوشهٔ ضبط را بررسی کنید", "Save failed. Check storage and recording folder")
            }
            if(ring.release()) retire(ring.dir)
            saving.set(false)
            main.post { app.note(result) }
        }
        return true
    }
}
