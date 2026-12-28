package ir.kashi.live

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.SurfaceView
import android.view.View
import android.widget.*
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

class RecordingsActivity:Activity() {
    private val book by lazy { RecordBook(this) }
    private val ui by lazy { TvUi(this) }
    private val cancel = AtomicBoolean()
    private var updating = false
    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private var page = 0
    private var tab = 0
    private var player:ExoPlayer? = null
    private var playing:Capture? = null
    internal lateinit var body:LinearLayout
        private set
    private var shown = emptyList<Capture>()
    private val refresh = object:Runnable {
        override fun run() {
            if (player==null && book.all()!=shown) render()
            main.postDelayed(this,4000)
        }
    }
    override fun onCreate(bundle:Bundle?) {
        super.onCreate(bundle)
        body = ui.line(true)
        book.restore()
        render()
    }
    override fun onStart() {
        super.onStart()
        cancel.set(false)
        if (player==null) render()
        main.postDelayed(refresh,4000)
    }
    override fun onStop() {
        main.removeCallbacks(refresh)
        cancel.set(true)
        closeMovie(false)
        super.onStop()
    }
    private fun render() {
        if (isFinishing || isDestroyed || player!=null) return
        val focused = currentFocus?.contentDescription
        body.removeAllViews()
        body.setBackgroundColor(BG)
        body.setPadding(ui.d(25),ui.d(20),ui.d(25),ui.d(18))
        val top = ui.line()
        top.put(ui.label("ضبط‌های من",23,true,GOLD),0,FILL,1f)
        top.put(ui.action("سقف فضا",14) { budget() },ui.d(100),FILL,gap=ui.d(6))
        top.put(ui.action("منابع جدول",14) { feeds() },ui.d(125),FILL,gap=ui.d(8))
        if (!book.exact() && Build.VERSION.SDK_INT>=31) top.put(ui.action("زمان دقیق",14) {
            runCatching { startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:$packageName"))) }
                .onFailure { note("تنظیم زمان دقیق در دسترس نیست") }
        },ui.d(120),FILL,gap=ui.d(8))
        top.put(ui.action("محل ذخیره",14) { storage() },ui.d(116),FILL,gap=ui.d(8))
        top.put(ui.action("بازگشت",14) { finish() },ui.d(95),FILL,gap=ui.d(8))
        body.put(top,FILL,ui.d(44))
        val tabs = ui.line()
        listOf("همه","در حال ضبط","زمان‌بندی","تکمیل‌شده","ناتمام").forEachIndexed { i,t ->
            val key = ui.action(t) { tab=i;page=0;render() }.apply { contentDescription=t }
            ui.style(key,i==tab)
            tabs.put(key,0,FILL,1f,if(i==0) 0 else ui.d(7))
        }
        body.put(tabs,FILL,ui.d(40),gap=ui.d(12))
        val destination = if (book.folder.isEmpty()) "داخلی  ·  ${noBackupFilesDir.usableSpace/1_048_576} مگابایت آزاد".faDigits() else "پوشهٔ انتخابی"
        body.put(ui.label("$destination      ·      دکمهٔ ضبط در پخش زنده یا «انتخاب ضبط» در جدول پخش",14,color=MUTED),FILL,ui.d(37))
        shown = book.all()
        val list = shown.filter { tab==0 || it.state==listOf("",Capture.ACTIVE,Capture.WAITING,Capture.DONE,Capture.PARTIAL)[tab] }
            .sortedWith(compareBy<Capture> { when(it.state) { Capture.ACTIVE -> 0; Capture.WAITING -> 1; else -> 2 } }
                .thenBy { if(it.state==Capture.WAITING) it.from else -it.from })
        page = page.coerceIn(0,maxOf(0,(list.size-1)/4))
        val grid = ui.line(true)
        val keys = mutableListOf<View>()
        if (list.isEmpty()) grid.put(ui.label("در این بخش هنوز ضبطی ندارید",19,true,MUTED).apply { gravity=Gravity.CENTER },FILL,FILL)
        list.drop(page*4).take(4).forEach { item ->
            val row = ui.line().apply { background=ui.shape(CARD) }
            val info = ui.line(true)
            val status = when (item.state) {
                Capture.ACTIVE -> "در حال ضبط"
                Capture.WAITING -> when(item.repeatDays) { 1 -> "روزانه";7 -> "هفتگی";else -> "زمان‌بندی" }
                Capture.DONE -> "ذخیره شد"
                else -> "ناتمام"
            }
            val length = ((if (item.ended>item.began && item.began>0) item.ended-item.began else item.until-item.from)+59999)/60000
            val prefix=if(item.keep) "★ " else ""
            val text = "$prefix$status   ·   ${item.station}   ·   ${item.title}"
            info.put(ui.label(text,16,true,if(item.state==Capture.ACTIVE) GOLD else TEXT),FILL,ui.d(30))
            val detail = listOf(item.from.whenLabel(),"$length دقیقه",if(item.bytes>0) "${item.bytes/1048576} مگابایت" else "",item.note)
                .filter { it.isNotEmpty() }.joinToString("   ·   ").faDigits()
            info.put(ui.label(detail,13,color=MUTED),FILL,ui.d(25))
            row.put(info,0,FILL,1f,ui.d(16))
            fun key(label:String, action:()->Unit) {
                val v = ui.action(label,14,action).apply { contentDescription="$label، $text، "+item.from.whenLabel() }
                keys.add(v)
                row.put(v,ui.d(108),ui.d(45),gap=ui.d(7))
            }
            when(item.state) {
                Capture.ACTIVE -> key("توقف") { RecordService.stop(this,item.id);note("در حال پایان ضبط") }
                Capture.WAITING -> key("لغو ضبط") { confirm(item) }
                else -> {
                    if (item.uri.isNotEmpty()) key(if(item.position>0) "ادامهٔ پخش" else "پخش") { movie(item) }
                    if(item.uri.isNotEmpty()) key(if(item.keep) "رفع قفل" else "محافظت") {
                        val latest=book.get(item.id)
                        if(latest==item) book.put(item.copy(keep=!item.keep))
                        render()
                    }
                    key("حذف") { confirm(item) }
                }
            }
            grid.put(row,FILL,0,1f,ui.d(6))
        }
        if (list.isNotEmpty()) repeat(4-minOf(4,list.size-page*4)) { grid.put(View(this),FILL,0,1f,ui.d(6)) }
        body.put(grid,FILL,0,1f)
        val bottom = ui.line()
        bottom.put(ui.label("صفحهٔ ${page+1}   ·   ${list.size} مورد".faDigits(),14),0,FILL,1f)
        if(page>0) bottom.put(ui.action("صفحهٔ قبل"){page--;render()},ui.d(140),FILL)
        if((page+1)*4<list.size) bottom.put(ui.action("صفحهٔ بعد"){page++;render()},ui.d(140),FILL,gap=ui.d(8))
        body.put(bottom,FILL,ui.d(40),gap=ui.d(9))
        if(body.parent==null) setContentView(body)
        (keys.find { it.contentDescription==focused } ?: tabs.getChildAt(tab)).requestFocus()
    }
    private fun confirm(item:Capture) {
        if (item.keep) { note("ابتدا قفل ضبط را بردارید");return }
        val question=if(item.state==Capture.WAITING) "زمان‌بندی این ضبط لغو شود؟" else "فایل ضبط‌شده حذف شود؟"
        AlertDialog.Builder(this).setTitle(question).setMessage(item.title)
            .setNegativeButton("بازگشت",null).setPositiveButton("تأیید") { _,_ ->
                if (book.get(item.id)?.state!=item.state) { render(); return@setPositiveButton }
                kotlin.concurrent.thread {
                    val ok = RecordingStore(applicationContext).removeItem(item)
                    runOnUiThread {
                        if(!ok) note("حذف نشد. دسترسی پوشه را بررسی کنید")
                        render()
                    }
                }
            }.show()
    }
    private fun budget() {
        val used=book.all().sumOf { it.bytes }/MIB
        val space=if (book.folder.isEmpty()) {
            val free=(noBackupFilesDir.usableSpace/MIB-96).coerceAtLeast(0)
            val minutes=free*8388608/2500000/60
            "  ·  حدود $minutes دقیقه جا در کیفیت معمولی"
        } else ""
        val cap=if (book.cap==0L) "نامحدود" else "${book.cap/MIB/1024} گیگابایت"
        val options=arrayOf("بدون سقف","۱ گیگابایت","۴ گیگابایت","۸ گیگابایت","۱۶ گیگابایت","۳۲ گیگابایت",
            if (book.clean) "خاموش کردن حذف خودکار" else "فعال کردن حذف خودکار…")
        AlertDialog.Builder(this).setTitle("مصرف $used مگابایت از $cap$space".faDigits()).setItems(options) { _,i ->
            if(i<6) { book.cap=listOf(0,1,4,8,16,32)[i]*1024*MIB;budget() }
            else if(book.clean) {book.clean=false;note("حذف خودکار خاموش شد")}
            else AlertDialog.Builder(this).setTitle("حذف خودکار ضبط‌های قدیمی؟")
                .setMessage("اگر سقف یا فضای آزاد کافی نباشد، فایل‌های کامل و بدون قفل از قدیمی‌ترین مورد برای همیشه حذف می‌شوند. شامل حافظهٔ جانبی هم می‌شود.")
                .setNegativeButton("بازگشت",null).setPositiveButton("فعال‌سازی"){_,_->book.clean=true}.show()
        }.setNegativeButton("بازگشت",null).show()
    }
    private fun storage() {
        AlertDialog.Builder(this).setTitle("محل ضبط‌های بعدی").setItems(arrayOf("حافظهٔ داخلی برنامه","انتخاب پوشه یا حافظهٔ USB")) { _,i ->
            if (i==0) {book.folder="";render()} else runCatching {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),90)
            }.onFailure { note("انتخاب پوشه در این دستگاه در دسترس نیست") }
        }.show()
    }
    @Deprecated("TV document picker")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode!=90 || resultCode!=RESULT_OK) return
        val uri = data?.data ?: return
        runCatching {
            contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            book.folder=uri.toString()
            render()
        }.onFailure { note("دسترسی پایدار به این پوشه ممکن نیست") }
    }
    private fun feeds() {
        if(updating) {note("در حال دریافت جدول");return}
        val field=EditText(this).apply {
            hint="https://example.org/guide.xml.gz"
            setText(ExtraGuide.urls(this@RecordingsActivity))
            setSingleLine(false)
            maxLines=4
            textDirection=View.TEXT_DIRECTION_LTR
        }
        AlertDialog.Builder(this).setTitle("تا سه نشانی جدول پخش")
            .setMessage("نشانی‌های HTTPS را با فاصله جدا کنید. برای حذف، کادر را خالی کنید.")
            .setView(field).setNegativeButton("بازگشت",null).setPositiveButton("ذخیره و دریافت") { _,_ ->
                val urls = field.text.toString()
                updating=true
                kotlin.concurrent.thread {
                    val message=runCatching {
                        if (!ExtraGuide.set(applicationContext,urls)) "نشانی معتبر نیست"
                        else if(urls.isBlank()) "نشانی‌ها حذف شدند"
                        else {
                            val n=ExtraGuide.update(applicationContext,true,cancel::get)
                            if (n>0) "$n برنامه دریافت شد".faDigits() else "جدول تازه پیدا نشد"
                        }
                    }.getOrDefault("دریافت جدول ناموفق بود")
                    runOnUiThread {updating=false;if(!isDestroyed) note(message)}
                }
            }.show()
    }
    private fun movie(item:Capture) {
        val surface=SurfaceView(this)
        val frame=FrameLayout(this)
        frame.addView(surface,FILL,FILL)
        val controls=ui.line().apply { setBackgroundColor(0xbb181023.toInt()) }
        val engine = ExoPlayer.Builder(this,SyncRenderers(this)).build()
        val tracks=TrackMenu(this,engine,false)
        tracks.reset(item.channel)
        val caption=ui.label("",20,true).apply {
            gravity=Gravity.CENTER
            setSingleLine(false)
            maxLines=4
            visibility=View.GONE
        }
        frame.addView(caption,FrameLayout.LayoutParams(FIT,FIT,Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL))
        CaptionOverlay(ui,caption,{true},{null}).style()
        (caption.layoutParams as FrameLayout.LayoutParams).apply { bottomMargin=maxOf(bottomMargin,ui.d(66)) }
        player=engine
        playing=item
        RecordingStore.watching=item.id
        controls.put(ui.label(item.title,16,true),0,FILL,1f)
        controls.put(ui.action("۳۰ ثانیه عقب"){engine.seekTo((engine.currentPosition-30000).coerceAtLeast(0))},ui.d(142),FILL)
        val pause=ui.action("مکث") {}
        pause.setOnClickListener { if(engine.isPlaying) engine.pause() else engine.play() }
        controls.put(pause,ui.d(90),FILL,gap=ui.d(6))
        controls.put(ui.action("۳۰ ثانیه جلو"){engine.seekTo(engine.currentPosition+30000)},ui.d(142),FILL,gap=ui.d(6))
        fun showTracks(text:Boolean) {
            val options=tracks.options(text) { caption.visibility=View.GONE }
            AlertDialog.Builder(this).setTitle(if(text) "زیرنویس ضبط" else "زبان صدا")
                .setSingleChoiceItems(options.map { it.label }.toTypedArray(),options.indexOfFirst { it.active }) { dialog,i ->
                    if(player===engine) options[i].select()
                    dialog.dismiss()
                }.show()
        }
        controls.put(ui.action("صدا"){showTracks(false)},ui.d(86),FILL,gap=ui.d(6))
        controls.put(ui.action("زیرنویس"){showTracks(true)},ui.d(102),FILL,gap=ui.d(6))
        controls.put(ui.action("بازگشت"){closeMovie()},ui.d(98),FILL,gap=ui.d(6))
        frame.addView(controls,FrameLayout.LayoutParams(FILL,ui.d(50),Gravity.BOTTOM))
        setContentView(frame)
        pause.requestFocus()
        engine.setVideoSurfaceView(surface)
        engine.addListener(object: Player.Listener {
            override fun onTracksChanged(value:androidx.media3.common.Tracks) {
                if(player===engine) tracks.changed(value)
            }
            override fun onCues(cueGroup:androidx.media3.common.text.CueGroup) {
                caption.text=cueGroup.cues.mapNotNull { it.text }.joinToString("\n")
                caption.visibility=if(caption.text.isBlank()) View.GONE else View.VISIBLE
            }
            override fun onIsPlayingChanged(isPlaying:Boolean) { pause.text=if(isPlaying) "مکث" else "پخش" }
            override fun onPlaybackStateChanged(state:Int) {
                if (state==Player.STATE_ENDED && player===engine) { playing=null;book.put(item.copy(position=0,part=0));closeMovie() }
            }
            override fun onPlayerError(error:androidx.media3.common.PlaybackException) {
                if (player===engine) {note("فایل قابل پخش نیست یا در دسترس نیست");closeMovie()}
            }
        })
        val files=item.files().map { MediaItem.fromUri(Uri.parse(it)) }
        engine.setMediaItems(files,item.part.coerceIn(files.indices),item.position)
        engine.prepare()
        engine.play()
    }
    private fun closeMovie(refresh:Boolean=true) {
        val engine = player ?: return
        playing?.let { book.put(it.copy(position=engine.currentPosition.coerceAtLeast(0),part=engine.currentMediaItemIndex)) }
        RecordingStore.watching=null
        player=null
        playing=null
        engine.release()
        if(refresh) render()
    }
    override fun onKeyDown(keyCode:Int,event:KeyEvent):Boolean {
        val engine=player ?: return super.onKeyDown(keyCode,event)
        when(keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> if (engine.playWhenReady) engine.pause() else engine.play()
            KeyEvent.KEYCODE_MEDIA_PLAY -> engine.play()
            KeyEvent.KEYCODE_MEDIA_PAUSE -> engine.pause()
            KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> engine.seekTo(engine.currentPosition+30000)
            KeyEvent.KEYCODE_MEDIA_REWIND -> engine.seekTo((engine.currentPosition-30000).coerceAtLeast(0))
            KeyEvent.KEYCODE_MEDIA_STOP -> closeMovie()
            else -> return super.onKeyDown(keyCode,event)
        }
        return true
    }
    @Deprecated("TV controls")
    override fun onBackPressed() { if(player!=null) closeMovie() else finish() }
}
