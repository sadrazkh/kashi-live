package ir.kashi.live

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.SystemClock
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/** Explicit user-initiated, local only. A container check does not claim that decoded playback works. */
internal object RecordProbe {
    private val busy=AtomicBoolean()
    private fun key(url:String)=java.security.MessageDigest.getInstance("SHA-256")
        .digest((if(Names.elsewhere()) "remote\u0000$url" else url).toByteArray()).take(12).joinToString(".")
    fun verified(context:Context,url:String):Boolean {
        val time=context.getSharedPreferences("probe",0).getLong(key(url),0)
        return time>0 && System.currentTimeMillis()-time in 0..24*HOUR_MS
    }
    fun label(context:Context,url:String):String {
        if (!HlsRecorder.accepts(url)) return liveText("نشانی ناسازگار", "Incompatible URL")
        val stamp=context.getSharedPreferences("probe",0).getLong(key(url),0)
        return when {
            System.currentTimeMillis()-kotlin.math.abs(stamp) !in 0..24*HOUR_MS -> liveText("بررسی نشده", "Untested")
            stamp>0 -> liveText("نمونهٔ صدا و تصویر تأیید شد", "Audio/video sample passed")
            else -> liveText("نمونه تأیید نشد", "Sample unconfirmed")
        }
    }
    /** Only remember the station and the route-specific digest, never a stream URL. */
    internal fun save(context:Context, channel:String, url:String, success:Boolean, now:Long) {
        val prefs=context.getSharedPreferences("probe",0)
        val edit=prefs.edit()
        if(prefs.all.size>=256) edit.clear()
        val digest=key(url)
        if(success) edit.putString("id:$digest",channel) else edit.remove("id:$digest")
        edit.putLong(digest,if(success) now else -now).apply()
    }

    fun tested(context:Context, now:Long, sources:(String)->List<Source>):List<String> {
        val prefs=context.getSharedPreferences("probe",0).all
        return prefs.entries.asSequence().filter { it.key.startsWith("id:") }
            .mapNotNull { it.value as? String }.distinct().filter { id ->
                sources(id).any { source ->
                    val digest=key(source.url)
                    val stamp=prefs[digest] as? Long
                    stamp!=null && stamp>0 && now-stamp in 0..24*HOUR_MS && prefs["id:$digest"]==id
                }
            }.toList()
    }

    fun show(activity:Activity,channel:String,url:String) {
        if(!HlsRecorder.accepts(url)) {activity.note(liveText("نشانی برای ضبط پشتیبانی نمی‌شود", "Recording unsupported for this URL"));return}
        if(!busy.compareAndSet(false,true)) {activity.note(liveText("یک آزمایش در حال اجراست", "Test already running"));return}
        val cancel=AtomicBoolean()
        val dialog=AlertDialog.Builder(activity).setTitle(liveText("آزمایش ضبط", "Test recording"))
            .setMessage(liveText("در حال بررسی نمونهٔ صدا و تصویر…", "Checking audio/video sample…")).setNegativeButton(liveText("توقف", "Stop")){_,_->cancel.set(true)}
            .setOnCancelListener {cancel.set(true)}.show()
        kotlin.concurrent.thread(name="probe-recording") {
            val probe=runCatching {
                val file=File.createTempFile("probe-",".bin",activity.cacheDir)
                try {
                    val end=SystemClock.elapsedRealtime()+15000
                    var complete=false
                    file.outputStream().buffered(65536).use { sink ->
                        HlsRecorder.recordWith(url,sink,{ cancel.get() || complete || SystemClock.elapsedRealtime()>=end },
                            { if(it>8*MIB) throw java.io.IOException() },2500000,{}, {}) { if(it>0) complete=true }
                    }
                    require(complete && !cancel.get())
                    val extractor=MediaExtractor()
                    try {
                        extractor.setDataSource(file.path)
                        val tracks=(0 until extractor.trackCount).map {
                            extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME).orEmpty().substringBefore('/')
                        }
                        require("video" in tracks && "audio" in tracks)
                        tracks.forEachIndexed { i,type -> if (type=="video" || type=="audio") extractor.selectTrack(i) }
                        val found=mutableSetOf<String>()
                        for(i in 0..512) {
                            val index=extractor.sampleTrackIndex
                            if(index<0) break
                            found.add(tracks[index])
                            if(found.size>=2 || !extractor.advance()) break
                        }
                        require(found.size==2)
                    } finally { extractor.release() }
                } finally { file.delete() }
            }.isSuccess
            busy.set(false)
            if(!cancel.get()) {
                save(activity,channel,url,probe,System.currentTimeMillis())
            }
            activity.runOnUiThread {
                if(!activity.isDestroyed && !activity.isFinishing) {
                    dialog.dismiss()
                    if(!cancel.get()) activity.note(label(activity,url))
                }
            }
        }
    }
}
