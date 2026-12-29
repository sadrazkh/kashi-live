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
    private val durations = listOf(15,30,60,120)
    fun duration(context:Context) = context.getSharedPreferences("live_record_defaults",Context.MODE_PRIVATE)
        .getInt("minutes",30).takeIf { it in durations } ?: 30

    fun show(activity:Activity, c:Channel, event:Programme?, source:Source?=null) {
        val ui = TvUi(activity)
        val book = RecordBook(activity)
        val now = System.currentTimeMillis()
        val current = event?.takeIf { it.end>now }
        val future = current!=null && current.start>now
        var manual:Long?=null
        val name = c.displayName
        val dialog = Dialog(activity)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val box = ui.line(true).apply {
            background = ui.shape(BG,18)
            setPadding(ui.d(22),ui.d(16),ui.d(22),ui.d(16))
        }
        val head = ui.label(liveText("ضبط  ·  ", "Record  ·  ")+name,20,true,GOLD)
        box.put(head,FILL,ui.d(32))
        box.put(ui.label(current?.title ?: liveText("ضبط مستقیم از پخش زنده", "Record live TV"),16,true),FILL,ui.d(26))
        var minutes = if (current==null) duration(activity) else 0
        val rates=listOf(850000,2500000,5000000)
        val labels=listOf(liveText("اقتصادی", "Low"),liveText("معمولی", "Normal"),liveText("بالا", "High"))
        var quality=1
        var days = 0
        var early = false
        var extra = false
        val estimate = ui.label("",14,color=GREEN)
        val lengths = ui.line()
        val choices = if (future) listOf(0) else listOfNotNull(if(current!=null) 0 else null) + durations
        fun from() = manual ?: if (future) maxOf(now,current!!.start-(if (early) 120000 else 0)) else now
        fun end() = if (minutes==0) current!!.end + (if (extra) 300000L else 0L) else from()+minutes*60_000L
        fun update() {
            for (i in choices.indices) ui.style(lengths.getChildAt(i) as android.widget.TextView,choices[i]==minutes)
            val mb = ((end()-from())*rates[quality]/8000000000L).toInt()
            estimate.text = ((if(manual!=null) liveText("از ", "From ")+from().whenLabel()+"   " else "")+liveText("تا ", "To ")+end().whenLabel()+(if (LiveLanguage.english) "   ·   Approx. $mb MB" else "   ·   حدود $mb مگابایت")).faDigits()
        }
        choices.forEachIndexed { i,n ->
            val title = if (n==0) liveText("تا پایان برنامه", "Until program ends") else (if (LiveLanguage.english) "$n min" else "$n دقیقه").faDigits()
            lengths.put(ui.action(title,14) { if (manual==null || n!=0) { minutes=n;update() } },0,FILL,if(n==0) 1.4f else 1f,if(i==0) 0 else ui.d(5))
        }
        if(future) {
            val pad=ui.action(liveText("۵ دقیقه دیرتر تمام شود", "End 5 min later"),14) {}
            pad.setOnClickListener { extra=!extra;ui.style(pad,extra);update() }
            lengths.put(pad,0,FILL,1f,ui.d(5))
        }
        box.put(lengths,FILL,ui.d(41),gap=ui.d(8))
        val repeat = ui.line()
        run {
            val cycle = listOf(0,1,7)
            listOf(liveText("یک بار", "Once"),liveText("هر روز", "Every day"),liveText("هر هفته", "Every week")).forEachIndexed { i,t ->
                repeat.put(ui.action(t,14) {
                    days=cycle[i]
                    for (j in cycle.indices) ui.style(repeat.getChildAt(j) as android.widget.TextView,j==i)
                }.apply { ui.style(this,i==0) },0,FILL,1f,if(i==0) 0 else ui.d(5))
            }
            val advance = ui.action(if (future) liveText("۲ دقیقه زودتر", "2 min early") else liveText("انتخاب ساعت", "Set time"),14) {}
            advance.setOnClickListener {
                if(future) { early=!early; ui.style(advance,early); update() }
                else if(manual!=null) {
                    manual=null
                    days=0
                    repeat.getChildAt(0).performClick()
                    advance.text=liveText("انتخاب ساعت", "Set time")
                    update()
                } else {
                    val local=java.time.ZonedDateTime.now()
                    android.app.TimePickerDialog(activity,{ _,h,m ->
                        var at=local.withHour(h).withMinute(m).withSecond(0).withNano(0)
                        if(at.toInstant().toEpochMilli()<=System.currentTimeMillis()) at=at.plusDays(1)
                        manual=at.toInstant().toEpochMilli()
                        if (minutes==0) minutes=duration(activity)
                        advance.text=liveText("لغو انتخاب ساعت", "Clear time")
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
        if(source!=null) bitrate.put(ui.action(liveText("آزمایش ضبط", "Test recording"),14) {
            dialog.dismiss()
            RecordProbe.show(activity,c.id,source.url)
        },0,FILL,1.3f,ui.d(4))
        box.put(bitrate,FILL,ui.d(38),gap=ui.d(7))
        box.put(estimate,FILL,ui.d(32),gap=ui.d(8))
        val destination=ui.action(recordLocationLabel(activity,book),14) {
            if (activity is MainActivity) activity.selectRecordStorage()
            else activity.startActivity(android.content.Intent(activity,RecordingsActivity::class.java).putExtra("storage",true))
        }
        box.put(destination,FILL,ui.d(36))
        var externalFree:Long?=null
        dialog.window?.decorView?.viewTreeObserver?.addOnWindowFocusChangeListener { focused ->
            if(focused) {
                val folder=book.folder
                externalFree=null
                destination.text=recordLocationLabel(activity,book)
                if(folder.isNotBlank()) kotlin.concurrent.thread(name="prompt-space") {
                    val free=activity.applicationContext.driveSpace(folder)
                    if(free!=null) activity.runOnUiThread {
                        if(dialog.isShowing && book.folder==folder) {
                            externalFree=free
                            destination.text=recordLocationLabel(activity,book)+availableLabel(free)
                        }
                    }
                }
            }
        }
        val check=if(source==null) "" else "  ·  "+RecordProbe.label(activity,source.url)
        box.put(ui.label((if (LiveLanguage.english) "Authorized unencrypted streams only  ·  HLS$check" else "فقط پخش مجاز و بدون رمز  ·  HLS$check"),14,color=MUTED),FILL,ui.d(25))
        if (!book.exact()) box.put(ui.label(liveText("زمان تقریبی است. مجوز زمان دقیق در «ضبط‌های من»", "Approximate start. Enable exact timing in My recordings"),14,color=GOLD),FILL,ui.d(26))
        val row = ui.line()
        val start = ui.action(if (future) liveText("ثبت ضبط  ·  ", "Schedule  ·  ")+current!!.start.whenLabel() else liveText("ثبت ضبط", "Schedule")) {
            val at = System.currentTimeMillis()
            if (Build.VERSION.SDK_INT>=33 && activity.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                runCatching { activity.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),84) }
            val first = maxOf(at,from())
            val last = if (minutes==0) end() else first+minutes*60000L
            val job = Capture(c.id,name,if (manual==null) current?.title ?: name else name,first,last,days,bitrate=rates[quality])
            fun schedule() {
                val result=book.add(job,source?.url,System.currentTimeMillis())
                if(minutes in durations && book.get(job.id)!=null) {
                    activity.getSharedPreferences("live_record_defaults",Context.MODE_PRIVATE)
                        .edit().putInt("minutes",minutes).apply()
                }
                activity.note(result)
            }
            val required=(last-first)*rates[quality]/8000
            val small=if(book.folder.isEmpty()) activity.noBackupFilesDir.usableSpace<required+96*MIB else (externalFree ?: Long.MAX_VALUE)<required
            val limited=book.cap>0 && book.all().sumOf { it.bytes }+required>book.cap
            if(small || limited) android.app.AlertDialog.Builder(activity).setTitle(liveText("ممکن است فضای ضبط کافی نباشد", "Space may be insufficient"))
                .setMessage(liveText("برآورد بر اساس کیفیت انتخابی است. مصرف واقعی شبکه می‌تواند متفاوت باشد.", "Estimate based on selected quality. Actual usage may vary."))
                .setPositiveButton(liveText("ادامه", "Continue")) { _,_ -> schedule() }
                .setNegativeButton(liveText("بازگشت", "Back"),null).show()
            else schedule()
            dialog.dismiss()
        }
        row.put(start,0,FILL,1.5f)
        RecordService.running?.let { id ->
            row.put(ui.action(liveText("توقف ضبط فعال", "Stop recording")) { RecordService.stop(activity,id);dialog.dismiss() },0,FILL,1f,ui.d(6))
        }
        row.put(ui.action(liveText("بازگشت", "Back")) { dialog.dismiss() },0,FILL,1f,ui.d(6))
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

private fun recordLocationLabel(activity:Activity,book:RecordBook)=liveText("محل ذخیره  ·  ", "Save to  ·  ")+activity.recordLocation(book.folder)
