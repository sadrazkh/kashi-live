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
        if (!HlsRecorder.accepts(url)) return "نشانی ناسازگار"
        val stamp=context.getSharedPreferences("probe",0).getLong(key(url),0)
        return when {
            System.currentTimeMillis()-kotlin.math.abs(stamp) !in 0..24*HOUR_MS -> "بررسی نشده"
            stamp>0 -> "نمونهٔ صدا و تصویر تأیید شد"
            else -> "نمونه تأیید نشد"
        }
    }
    fun show(activity:Activity,url:String) {
        if(!HlsRecorder.accepts(url)) {activity.note("نشانی برای ضبط پشتیبانی نمی‌شود");return}
        if(!busy.compareAndSet(false,true)) {activity.note("یک آزمایش در حال اجراست");return}
        val cancel=AtomicBoolean()
        val dialog=AlertDialog.Builder(activity).setTitle("آزمایش ضبط")
            .setMessage("در حال بررسی نمونهٔ صدا و تصویر…").setNegativeButton("توقف"){_,_->cancel.set(true)}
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
                val prefs=activity.getSharedPreferences("probe",0)
                val edit=prefs.edit()
                if(prefs.all.size>=256) edit.clear()
                edit.putLong(key(url),System.currentTimeMillis()*(if(probe) 1 else -1)).apply()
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
