package ir.kashi.live

import android.content.Context
import org.json.JSONArray

internal class Reminders(context: Context) {
    private val prefs = context.getSharedPreferences("reminders",0)
    fun active(channel: Channel,p: Programme) = prefs.contains(channel.id + ":" + p.start)
    fun toggle(channel: Channel,p: Programme,now: Long=System.currentTimeMillis(),early:Boolean=false): String {
        val key = channel.id + ":" + p.start
        if (prefs.contains(key)) {
            prefs.edit().remove(key).apply()
            return liveText("یادآوری لغو شد", "Reminder canceled")
        }
        if (p.start <= now) return liveText("این برنامه شروع شده است", "This program has started")
        if (prefs.all.size >= 32) return liveText("ظرفیت یادآوری‌ها پر است", "Reminder limit reached")
        val title = channel.displayName + "  ·  " + p.title
        prefs.edit().putString(key,JSONArray(listOf(p.start,p.end,title,if(early) maxOf(now,p.start-300000) else p.start)).toString()).apply()
        if (early) return liveText("یادآوری تا ۵ دقیقه پیش از شروع هنگام استفاده از کاشی لایو فعال شد", "Reminder set up to 5 min before the start while using Kashi Live")
        return liveText("یادآوری هنگام استفاده از کاشی لایو فعال شد", "Reminder set while using Kashi Live")
    }
    fun due(now: Long = System.currentTimeMillis()) = buildList {
        val edit = prefs.edit()
        for ((key,value) in prefs.all) {
            val data = runCatching { JSONArray(value.toString()) }.getOrNull()
            if (data == null || data.optLong(3,data.optLong(0)) <= now) {
                edit.remove(key)
                if (data != null && now < minOf(data.optLong(1),data.optLong(0)+120000)) add((if(now<data.optLong(0)) liveText("به‌زودی  ·  ", "Coming up  ·  ") else "") + data.optString(2))
            }
        }
        edit.apply()
    }
}
