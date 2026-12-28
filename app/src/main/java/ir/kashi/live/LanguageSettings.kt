package ir.kashi.live

import android.app.AlertDialog
import android.content.Context

internal object LanguageSettings {
    private val labels=linkedMapOf("fa" to "فارسی","en" to "انگلیسی","tr" to "ترکی","az" to "آذری",
        "ar" to "عربی","ku" to "کردی","fr" to "فرانسوی","de" to "آلمانی","es" to "اسپانیایی",
        "ru" to "روسی","hi" to "هندی","it" to "ایتالیایی","ur" to "اردو")
    fun name(code:String)=labels[code] ?: code.uppercase(java.util.Locale.ROOT)
    private fun prefs(context:Context)=context.getSharedPreferences("tracks-v1",0)
    fun order(context:Context):List<String> = prefs(context).getString("priority","fa").orEmpty()
        .split(',').filter { it in labels }.distinct().take(3)
    fun observed(context:Context,id:String):String {
        val items=prefs(context).getString("s:$id",null)?.split(',') ?: return ""
        fun line(kind:Char):String=items.filter { it.firstOrNull()==kind && it.length>1 }
            .take(3).joinToString("، ") { name(it.drop(1)) }
        val audio=line('a')
        val sub=line('t')
        return listOfNotNull(audio.takeIf { it.isNotEmpty() },
            if(sub.isEmpty()) null else "زیرنویس $sub").joinToString("  ·  ")
    }
    fun show(context:Context) {
        val p=prefs(context)
        val current=order(context)
        val auto=p.getBoolean("autoFa",false)
        val options=(0..2).map { i ->
            "صدای اولویت "+(i+1).toString().faDigits()+"  ·  "+(current.getOrNull(i)?.let(::name) ?: "تعیین نشده")
        }+listOf("زیرنویس فارسی برای صدای غیرفارسی  ·  "+if(auto)"روشن" else "خاموش","تنظیم هماهنگی صدا و تصویر")
        AlertDialog.Builder(context).setTitle("پیش‌فرض پخش شبکه‌ها")
            .setItems(options.toTypedArray()) { _,i ->
                when(i) {
                    4 -> timing(context)
                    3 -> { p.edit().putBoolean("autoFa",!auto).apply();show(context) }
                    else -> {
                        val keys=labels.keys.toList()+listOf("")
                        AlertDialog.Builder(context).setTitle("انتخاب زبان صدا")
                            .setSingleChoiceItems((labels.values+listOf("حذف این اولویت")).toTypedArray(),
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
            }.setNegativeButton("بازگشت",null).show()
    }
    fun timing(context:Context,apply:(Int)->Unit={}) {
        val p=prefs(context)
        val times=(-10..10).map { it*25 }
        val labels=times.map { if(it==0)"بدون تغییر" else
            ((if(it>0)"صدا دیرتر  " else "صدا زودتر  ")+kotlin.math.abs(it)+" میلی‌ثانیه").faDigits() }
        AlertDialog.Builder(context).setTitle("هماهنگی صدا با تصویر")
            .setSingleChoiceItems(labels.toTypedArray(),times.indexOf(p.getInt("offset",0))) { d,i ->
                p.edit().putInt("offset",times[i]).apply()
                apply(times[i])
                d.dismiss()
            }.show()
    }
}
