package ir.kashi.live

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.view.Gravity
import android.widget.Toast
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun Context.note(text:String) = Toast.makeText(this,text,Toast.LENGTH_LONG).show()
internal fun Long.whenLabel():String = Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofPattern("MM/dd  HH:mm",Locale.ROOT)).faDigits()

internal object RecordPrompt {
    fun show(activity:Activity, c:Channel, event:Programme?, source:Source?=null) {
        val ui = TvUi(activity)
        val book = RecordBook(activity)
        val now = System.currentTimeMillis()
        val current = event?.takeIf { it.end>now }
        val future = current!=null && current.start>now
        var manual:Long?=null
        val name = c.fa.ifBlank { c.name }
        val dialog = Dialog(activity)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val box = ui.line(true).apply {
            background = ui.shape(BG,18)
            setPadding(ui.d(22),ui.d(16),ui.d(22),ui.d(16))
        }
        val head = ui.label("ضبط  ·  "+name,20,true,GOLD)
        box.put(head,FILL,ui.d(32))
        box.put(ui.label(current?.title ?: "ضبط مستقیم از پخش زنده",16,true),FILL,ui.d(26))
        var minutes = if (current==null) 30 else 0
        val rates=listOf(850000,2500000,5000000)
        val labels=listOf("اقتصادی","معمولی","بالا")
        var quality=1
        var days = 0
        var early = false
        val estimate = ui.label("",14,color=GREEN)
        val lengths = ui.line()
        val choices = if (future) listOf(0) else listOfNotNull(if(current!=null) 0 else null,15,30,60,120)
        fun from() = manual ?: if (future) maxOf(now,current!!.start-(if (early) 120000 else 0)) else now
        fun end() = if (minutes==0) current!!.end else from()+minutes*60_000L
        fun update() {
            for (i in choices.indices) ui.style(lengths.getChildAt(i) as android.widget.TextView,choices[i]==minutes)
            val mb = ((end()-from())*rates[quality]/8000000000L).toInt()
            estimate.text = ((if(manual!=null) "از "+from().whenLabel()+"   " else "")+"تا "+end().whenLabel()+"   ·   حدود $mb مگابایت").faDigits()
        }
        choices.forEachIndexed { i,n ->
            val title = if (n==0) "تا پایان برنامه" else "$n دقیقه".faDigits()
            lengths.put(ui.action(title,14) { if (manual==null || n!=0) { minutes=n;update() } },0,FILL,if(n==0) 1.4f else 1f,if(i==0) 0 else ui.d(5))
        }
        box.put(lengths,FILL,ui.d(41),gap=ui.d(8))
        val repeat = ui.line()
        run {
            val cycle = listOf(0,1,7)
            listOf("یک بار","هر روز","هر هفته").forEachIndexed { i,t ->
                repeat.put(ui.action(t,14) {
                    days=cycle[i]
                    for (j in cycle.indices) ui.style(repeat.getChildAt(j) as android.widget.TextView,j==i)
                }.apply { ui.style(this,i==0) },0,FILL,1f,if(i==0) 0 else ui.d(5))
            }
            val advance = ui.action(if (future) "۲ دقیقه زودتر" else "انتخاب ساعت",14) {}
            advance.setOnClickListener {
                if(future) { early=!early; ui.style(advance,early); update() }
                else if(manual!=null) {
                    manual=null
                    days=0
                    repeat.getChildAt(0).performClick()
                    advance.text="انتخاب ساعت"
                    update()
                } else {
                    val local=java.time.ZonedDateTime.now()
                    android.app.TimePickerDialog(activity,{ _,h,m ->
                        var at=local.withHour(h).withMinute(m).withSecond(0).withNano(0)
                        if(at.toInstant().toEpochMilli()<=System.currentTimeMillis()) at=at.plusDays(1)
                        manual=at.toInstant().toEpochMilli()
                        if (minutes==0) minutes=30
                        advance.text="لغو انتخاب ساعت"
                        update()
                    },local.hour,local.minute,true).show()
                }
            }
            repeat.put(advance,0,FILL,1.3f,ui.d(6))
            box.put(repeat,FILL,ui.d(41),gap=ui.d(7))
        }
        val bitrate=ui.line()
        labels.forEachIndexed { i,t ->
            bitrate.put(ui.action(t,14) {
                quality=i
                for(j in labels.indices) ui.style(bitrate.getChildAt(j) as android.widget.TextView,j==i)
                update()
            }.apply {ui.style(this,i==quality)},0,FILL,1f,ui.d(4))
        }
        if(source!=null) bitrate.put(ui.action("آزمایش ضبط",14) {
            dialog.dismiss()
            RecordProbe.show(activity,source.url)
        },0,FILL,1.3f,ui.d(4))
        box.put(bitrate,FILL,ui.d(38),gap=ui.d(7))
        box.put(estimate,FILL,ui.d(32),gap=ui.d(8))
        box.put(ui.label(if(book.folder.isEmpty()) "محل ذخیره  ·  حافظهٔ داخلی" else "محل ذخیره  ·  پوشهٔ انتخابی",14),FILL,ui.d(24))
        val check=if(source==null) "" else "  ·  "+RecordProbe.label(activity,source.url)
        box.put(ui.label("فقط پخش مجاز و بدون رمز  ·  HLS$check",14,color=MUTED),FILL,ui.d(25))
        if (!book.exact()) box.put(ui.label("زمان تقریبی است. مجوز زمان دقیق در «ضبط‌های من»",14,color=GOLD),FILL,ui.d(26))
        val row = ui.line()
        val start = ui.action(if (future) "ثبت ضبط  ·  "+current!!.start.whenLabel() else "ثبت ضبط") {
            val at = System.currentTimeMillis()
            if (Build.VERSION.SDK_INT>=33 && activity.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                runCatching { activity.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),84) }
            val first = maxOf(at,from())
            val last = if (minutes==0) end() else first+minutes*60000L
            val job = Capture(c.id,name,if (manual==null) current?.title ?: name else name,first,last,days,bitrate=rates[quality])
            val required=(last-first)*rates[quality]/8000
            val small=book.folder.isEmpty() && activity.noBackupFilesDir.usableSpace<required+96*MIB
            val limited=book.cap>0 && book.all().sumOf { it.bytes }+required>book.cap
            if(small || limited) android.app.AlertDialog.Builder(activity).setTitle("ممکن است فضای ضبط کافی نباشد")
                .setMessage("برآورد بر اساس کیفیت انتخابی است. مصرف واقعی شبکه می‌تواند متفاوت باشد.")
                .setPositiveButton("ادامه") { _,_ -> activity.note(book.add(job,source?.url)) }
                .setNegativeButton("بازگشت",null).show()
            else activity.note(book.add(job,source?.url,at))
            dialog.dismiss()
        }
        row.put(start,0,FILL,1.5f)
        RecordService.running?.let { id ->
            row.put(ui.action("توقف ضبط فعال") { RecordService.stop(activity,id);dialog.dismiss() },0,FILL,1f,ui.d(6))
        }
        row.put(ui.action("بازگشت") { dialog.dismiss() },0,FILL,1f,ui.d(6))
        box.put(row,FILL,ui.d(45),gap=ui.d(10))
        update()
        dialog.setContentView(box)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
        dialog.window?.setLayout(ui.d(620),FIT)
        dialog.window?.setGravity(Gravity.CENTER)
        start.requestFocus()
    }
}
