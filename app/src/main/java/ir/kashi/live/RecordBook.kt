package ir.kashi.live

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

internal data class Capture(
    val channel:String, val station:String, val title:String,
    val from:Long, val until:Long, val repeatDays:Int = 0,
    val id:String = UUID.randomUUID().toString(),
    val state:String = WAITING, val uri:String = "", val bytes:Long = 0,
    val position:Long = 0, val note:String = "", val began:Long = 0, val ended:Long = 0,
    val bitrate:Int=2500000, val parts:List<String> = emptyList(), val part:Int=0, val keep:Boolean=false
) {
    fun files() = listOf(uri).filter { it.isNotBlank() } + parts
    fun pack() = JSONObject().put("c",channel).put("n",station).put("t",title)
        .put("a",from).put("b",until).put("r",repeatDays).put("s",state)
        .put("u",uri).put("z",bytes).put("p",position).put("m",note)
        .put("start",began).put("end",ended).put("rate",bitrate).put("parts",org.json.JSONArray(parts))
        .put("part",part).put("keep",keep).toString()

    fun next(now:Long, zone:ZoneId=ZoneId.systemDefault()):Capture? {
        if (repeatDays !in listOf(1,7)) return null
        var time = Instant.ofEpochMilli(from).atZone(zone)
        do { time = time.plusDays(repeatDays.toLong()) } while(time.toInstant().toEpochMilli() <= now)
        val start = time.toInstant().toEpochMilli()
        return Capture(channel,station,title,start,start+(until-from),repeatDays,bitrate=bitrate)
    }

    companion object {
        const val WAITING = "scheduled"
        const val ACTIVE = "active"
        const val DONE = "done"
        const val PARTIAL = "partial"
        fun unpack(id:String, raw:String):Capture = JSONObject(raw).run {
            Capture(getString("c"),getString("n"),getString("t"),getLong("a"),getLong("b"),optInt("r"),id,
                getString("s"),optString("u"),optLong("z"),optLong("p"),optString("m"),optLong("start"),optLong("end"),optInt("rate",2500000),
                optJSONArray("parts")?.let { a -> List(a.length()) { a.getString(it) } }.orEmpty(),
                optInt("part"),optBoolean("keep"))
        }
    }
}

internal class RecordBook(private val app:Context) {
    private val data = app.getSharedPreferences("record_index",0)
    private val settings = app.getSharedPreferences("recorder",0)
    private val alarms = app.getSystemService(AlarmManager::class.java)
    var folder:String
        get() = settings.getString("folder","").orEmpty()
        set(value) { settings.edit().putString("folder",value).apply() }
    var cap:Long
        get()=settings.getLong("budget",0)
        set(value) { settings.edit().putLong("budget",value).apply() }
    var clean:Boolean
        get()=settings.getBoolean("clean",false)
        set(value) { settings.edit().putBoolean("clean",value).apply() }
    fun archive(item:Capture):Boolean = synchronized(lock) {
        if (all().size>=256) return false
        put(item)
        true
    }
    fun all() = data.all.mapNotNull { (k,v) -> runCatching { Capture.unpack(k,v as String) }.getOrNull() }
        .sortedByDescending { it.from }
    fun get(id:String) = data.getString(id,null)?.let { Capture.unpack(id,it) }
    fun put(item:Capture) { data.edit().putString(item.id,item.pack()).apply() }
    fun forget(item:Capture) {
        if (item.state == Capture.WAITING) alarms.cancel(alarm(item))
        data.edit().remove(item.id).apply()
    }
    fun exact() = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()
    private fun alarm(job:Capture) = PendingIntent.getBroadcast(app,0,
        Intent(app,RecordAlarm::class.java).setAction(FIRE).setData(Uri.parse("kashilive://capture/"+job.id)),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    private fun arm(job:Capture):Boolean = runCatching {
        if (exact()) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,job.from,alarm(job))
        else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,job.from,alarm(job))
        true
    }.getOrDefault(false)

    fun start(item:Capture,url:String? = null):Boolean = runCatching {
        app.startForegroundService(Intent(app,RecordService::class.java)
            .putExtra("id",item.id).putExtra("url",url)) != null
    }.getOrDefault(false)

    fun add(item:Capture,url:String?=null,now:Long=System.currentTimeMillis()):String = synchronized(lock) {
        if (item.until <= now || item.until-item.from !in 1..6*HOUR_MS) return liveText("مدت ضبط باید حداکثر شش ساعت باشد", "Recordings can last up to six hours")
        val entries = all()
        if (entries.size >= 256) return liveText("فهرست پر است. یک مورد قدیمی را حذف کنید", "List full. Remove an old item")
        if (entries.any { it.state in listOf(Capture.WAITING,Capture.ACTIVE) &&
                item.from < it.until && item.until > it.from }) return liveText("این زمان با ضبط دیگری تداخل دارد", "Another recording overlaps")
        put(item)
        val immediate = item.from <= now
        if (!(if (immediate) start(item,url) else arm(item))) {
            forget(item)
            return liveText("اندروید شروع ضبط را نپذیرفت", "Android blocked recording")
        }
        if (immediate) liveText("درخواست ضبط ارسال شد", "Recording requested") else if (exact()) liveText("ضبط زمان‌بندی شد", "Recording scheduled")
        else liveText("زمان‌بندی تقریبی است. در ضبط‌های من دسترسی زمان دقیق را فعال کنید", "Approximate start. Enable exact timing in My recordings")
    }

    fun finish(job:Capture) = synchronized(lock) {
        put(job)
        job.next(System.currentTimeMillis())?.let {
            val result = add(it)
            if (get(it.id)==null) put(job.copy(note=job.note+liveText(" · تکرار ثبت نشد، ", " · Repeat not scheduled, ")+result))
        }
        Unit
    }

    fun restoreFuture() = restore(false)
    fun restore(resume:Boolean=true) = synchronized(lock) {
        val now = System.currentTimeMillis()
        for (job in all()) when {
            job.state==Capture.ACTIVE && job.id != RecordService.running ->
                finish(job.copy(state=Capture.PARTIAL,ended=now,note=liveText("ضبط متوقف شد", "Recording stopped")))
            job.state==Capture.WAITING && job.until <= now ->
                finish(job.copy(state=Capture.PARTIAL,note=liveText("زمان ضبط گذشت", "Recording window passed")))
            job.state==Capture.WAITING && job.from > now -> arm(job)
            resume && job.state==Capture.WAITING && job.from < now-60000 && job.id != RecordService.running -> start(job)
        }
    }

    companion object {
        private val lock = Any()
        const val FIRE = "ir.kashi.live.CAPTURE"
    }
}

class RecordAlarm:BroadcastReceiver() {
    override fun onReceive(context:Context, intent:Intent) {
        LiveLanguage.load(context)
        val book = RecordBook(context)
        if (intent.action != RecordBook.FIRE) {
            // Boot may only restore future alarms. It cannot start a transfer.
            book.restoreFuture()
            return
        }
        val job = book.get(intent.data?.lastPathSegment ?: return) ?: return
        if (job.state != Capture.WAITING) return
        if (job.until<=System.currentTimeMillis() || !book.start(job))
            book.finish(job.copy(state=Capture.PARTIAL,note=liveText("شروع خودکار ممکن نشد", "Automatic start failed")))
    }
}
