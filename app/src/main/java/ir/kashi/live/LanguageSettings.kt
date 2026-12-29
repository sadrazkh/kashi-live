package ir.kashi.live

import android.app.AlertDialog
import android.content.Context

internal object LanguageSettings {
    private val labels get()=linkedMapOf("fa" to liveText("فارسی", "Persian"),"en" to liveText("انگلیسی", "English"),"tr" to liveText("ترکی", "Turkish"),"az" to liveText("آذری", "Azerbaijani"),
        "ar" to liveText("عربی", "Arabic"),"ku" to liveText("کردی", "Kurdish"),"fr" to liveText("فرانسوی", "French"),"de" to liveText("آلمانی", "German"),"es" to liveText("اسپانیایی", "Spanish"),
        "ru" to liveText("روسی", "Russian"),"hi" to liveText("هندی", "Hindi"),"it" to liveText("ایتالیایی", "Italian"),"ur" to liveText("اردو", "Urdu"))
    fun name(code:String)=labels[code] ?: code.uppercase(java.util.Locale.ROOT)
    private fun prefs(context:Context)=context.getSharedPreferences("tracks-v1",0)
    fun order(context:Context):List<String> = prefs(context).getString("priority","fa").orEmpty()
        .split(',').filter { it in labels }.distinct().take(3)
    fun observed(context:Context,id:String):String {
        val items=prefs(context).getString("s:$id",null)?.split(',') ?: return ""
        fun line(kind:Char):String=items.filter { it.firstOrNull()==kind && it.length>1 }
            .take(3).joinToString(liveText("، ", ", ")) { name(it.drop(1)) }
        val audio=line('a')
        val sub=line('t')
        return listOfNotNull(audio.takeIf { it.isNotEmpty() },
            if(sub.isEmpty()) null else (if (LiveLanguage.english) "Subtitles $sub" else "زیرنویس $sub")).joinToString("  ·  ")
    }
    fun show(context:Context) {
        val p=prefs(context)
        val current=order(context)
        val auto=p.getBoolean("autoFa",false)
        val options=(0..2).map { i ->
            liveText("صدای اولویت ", "Audio priority ")+(i+1).toString().faDigits()+"  ·  "+(current.getOrNull(i)?.let(::name) ?: liveText("تعیین نشده", "Unset"))
        }+listOf(liveText("زیرنویس فارسی برای صدای غیرفارسی  ·  ", "Persian subtitles for other audio languages  ·  ")+if(auto)liveText("روشن", "On") else liveText("خاموش", "Off"),liveText("تنظیم هماهنگی صدا و تصویر", "Adjust audio sync"))
        AlertDialog.Builder(context).setTitle(liveText("پیش‌فرض پخش شبکه‌ها", "Playback defaults"))
            .setItems(options.toTypedArray()) { _,i ->
                when(i) {
                    4 -> timing(context)
                    3 -> { p.edit().putBoolean("autoFa",!auto).apply();show(context) }
                    else -> {
                        val keys=labels.keys.toList()+listOf("")
                        AlertDialog.Builder(context).setTitle(liveText("انتخاب زبان صدا", "Choose audio language"))
                            .setSingleChoiceItems((labels.values+listOf(liveText("حذف این اولویت", "Remove priority"))).toTypedArray(),
                                keys.indexOf(current.getOrNull(i).orEmpty())) { d,index ->
                                val code=keys[index]
                                val list=current.toMutableList()
                                if(i<list.size) list.removeAt(i)
                                if(code.isNotEmpty()) {
                                    list.remove(code)
                                    list.add(i.coerceAtMost(list.size),code)
                                }
                                p.edit().putString("priority",list.joinToString(",")).apply()
                                d.dismiss()
                                show(context)
                            }.show()
                    }
                }
            }.setNegativeButton(liveText("بازگشت", "Back"),null).show()
    }
    fun timing(context:Context,apply:(Int)->Unit={}) {
        val p=prefs(context)
        val times=(-10..10).map { it*25 }
        val labels=times.map { if(it==0)liveText("بدون تغییر", "No change") else
            ((if(it>0)liveText("صدا دیرتر  ", "Audio later  ") else liveText("صدا زودتر  ", "Audio earlier  "))+kotlin.math.abs(it)+liveText(" میلی‌ثانیه", " ms")).faDigits() }
        AlertDialog.Builder(context).setTitle(liveText("هماهنگی صدا با تصویر", "Audio sync"))
            .setSingleChoiceItems(labels.toTypedArray(),times.indexOf(p.getInt("offset",0))) { d,i ->
                p.edit().putInt("offset",times[i]).apply()
                apply(times[i])
                d.dismiss()
            }.show()
    }
}
