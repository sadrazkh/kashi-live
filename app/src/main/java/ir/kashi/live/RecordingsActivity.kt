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
    private var shownMinute = 0L
    private val refresh = object:Runnable {
        override fun run() {
            if (player==null && (book.all()!=shown || (shown.any { it.state==Capture.ACTIVE } &&
                    System.currentTimeMillis()/60000 != shownMinute))) render()
            main.postDelayed(this,4000)
        }
    }
    private var highlight: String? = null
    private var exportId:String?=null
    override fun onSaveInstanceState(outState:Bundle) {
        outState.putInt("tab",tab)
        outState.putInt("page",page)
        outState.putString("exportId",exportId)
        super.onSaveInstanceState(outState)
    }
    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(LiveLanguage.localized(base))
    }

    override fun onCreate(bundle:Bundle?) {
        super.onCreate(bundle)
        body = ui.line(true)
        book.restore()
        tab=bundle?.getInt("tab")?.coerceIn(0,4) ?: 0
        page=bundle?.getInt("page") ?: 0
        exportId=bundle?.getString("exportId")
        render()
        if(bundle==null && intent.getBooleanExtra("storage",false)) storage()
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
        top.put(ui.label(liveText("ضبط‌های من", "My recordings"),23,true,GOLD),0,FILL,1f)
        top.put(ui.action(liveText("سقف فضا", "Storage limit"),14) { budget() },ui.d(112),FILL,gap=ui.d(6))
        top.put(ui.action(liveText("منابع جدول", "Guide feeds"),14) { feeds() },ui.d(125),FILL,gap=ui.d(8))
        if (!book.exact() && Build.VERSION.SDK_INT>=31) top.put(ui.action(liveText("زمان دقیق", "Exact timing"),14) {
            runCatching { startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:$packageName"))) }
                .onFailure { note(liveText("تنظیم زمان دقیق در دسترس نیست", "Exact timing unavailable")) }
        },ui.d(120),FILL,gap=ui.d(8))
        top.put(ui.action(liveText("محل ذخیره", "Save to"),14) { storage() },ui.d(116),FILL,gap=ui.d(8))
        top.put(ui.action(liveText("بازگشت", "Back"),14) { finish() },ui.d(95),FILL,gap=ui.d(8))
        body.put(top,FILL,ui.d(44))
        val tabs = ui.line()
        listOf(liveText("همه", "All"),liveText("در حال ضبط", "Recording"),liveText("زمان‌بندی", "Scheduled"),liveText("تکمیل‌شده", "Completed"),liveText("ناتمام", "Incomplete")).forEachIndexed { i,t ->
            val key = ui.action(t) { tab=i;page=0;render() }.apply { contentDescription=t }
            ui.style(key,i==tab)
            tabs.put(key,0,FILL,1f,if(i==0) 0 else ui.d(7))
        }
        body.put(tabs,FILL,ui.d(40),gap=ui.d(12))
        val folder=book.folder
        val destination = recordLocation(folder)
        val location=ui.label((if (LiveLanguage.english) "$destination      ·      Select Record on live TV or Pick recording in the guide" else "$destination      ·      دکمهٔ ضبط در پخش زنده یا «انتخاب ضبط» در جدول پخش"),14,color=MUTED)
        body.put(location,FILL,ui.d(37))
        if (folder.isNotEmpty()) kotlin.concurrent.thread(name="live-space") {
            val free=applicationContext.driveSpace(folder)
            if(free!=null) main.post {
                if (!isDestroyed && location.parent===body) location.text=destination+availableLabel(free)
            }
        }
        shown = book.all()
        shownMinute = System.currentTimeMillis()/60000
        val list = shown.filter { tab==0 || it.state==listOf("",Capture.ACTIVE,Capture.WAITING,Capture.DONE,Capture.PARTIAL)[tab] }
            .sortedWith(compareBy<Capture> { when(it.state) { Capture.ACTIVE -> 0; Capture.WAITING -> 1; else -> 2 } }
                .thenBy { if(it.state==Capture.WAITING) it.from else -it.from })
        intent.getStringExtra("saved")?.let { id ->
            highlight=id
            page=list.indexOfFirst { it.id==id }.coerceAtLeast(0)/4
            intent.removeExtra("saved")
        }
        page = page.coerceIn(0,maxOf(0,(list.size-1)/4))
        val grid = ui.line(true)
        val keys = mutableListOf<View>()
        var requested: View? = null
        if (list.isEmpty()) grid.put(ui.label(liveText("در این بخش هنوز ضبطی ندارید", "No recordings here yet"),19,true,MUTED).apply { gravity=Gravity.CENTER },FILL,FILL)
        list.drop(page*4).take(4).forEach { item ->
            val row = ui.line().apply { background=ui.shape(CARD) }
            val info = ui.line(true)
            val status = when (item.state) {
                Capture.ACTIVE -> liveText("در حال ضبط", "Recording")
                Capture.WAITING -> when(item.repeatDays) { 1 -> liveText("روزانه", "Daily");7 -> liveText("هفتگی", "Weekly");else -> liveText("زمان‌بندی", "Scheduled") }
                Capture.DONE -> liveText("ذخیره شد", "Saved")
                else -> liveText("ناتمام", "Incomplete")
            }
            val length = ((if (item.ended>item.began && item.began>0) item.ended-item.began else item.until-item.from)+59999)/60000
            val prefix=if(item.keep) "★ " else ""
            val text = "$prefix$status   ·   ${item.station}   ·   ${item.title}"
            info.put(ui.label(text,16,true,if(item.state==Capture.ACTIVE) GOLD else TEXT),FILL,ui.d(30))
            val time = if (item.state==Capture.ACTIVE) {
                val minutes=((item.until-System.currentTimeMillis()).coerceAtLeast(0)+59999)/60000
                if (LiveLanguage.english) "$minutes min left" else "$minutes دقیقه مانده"
            } else if (LiveLanguage.english) "$length min" else "$length دقیقه"
            val detail = listOf(item.from.whenLabel(),time,if(item.bytes>0) (if (LiveLanguage.english) "${item.bytes/1048576} MB" else "${item.bytes/1048576} مگابایت") else "",item.note)
                .filter { it.isNotEmpty() }.joinToString("   ·   ").faDigits()
            info.put(ui.label(detail,13,color=MUTED),FILL,ui.d(25))
            row.put(info,0,FILL,1f,ui.d(16))
            fun key(label:String, action:()->Unit) {
                val v = ui.action(label,14,action).apply { contentDescription=listOf(label,text,item.from.whenLabel()).joinToString(liveText("، ", ", ")) }
                if (item.id==highlight && requested==null) requested=v
                keys.add(v)
                row.put(v,ui.d(if (item.state==Capture.WAITING) 152 else 100),ui.d(45),gap=ui.d(7))
            }
            when(item.state) {
                Capture.ACTIVE -> key(liveText("توقف", "Stop")) { RecordService.stop(this,item.id);note(liveText("در حال پایان ضبط", "Finishing recording")) }
                Capture.WAITING -> key(liveText("لغو ضبط", "Cancel recording")) { confirm(item) }
                else -> {
                    if (item.uri.isNotEmpty()) key(if(item.position>0) liveText("ادامهٔ پخش", "Resume") else liveText("پخش", "Play")) { movie(item) }
                    if(item.uri.isNotEmpty()) key(if(item.keep) liveText("رفع قفل", "Unlock") else liveText("محافظت", "Protect")) {
                        val latest=book.get(item.id)
                        if(latest==item) book.put(item.copy(keep=!item.keep))
                        render()
                    }
                    if(item.uri.startsWith("file:")) key(liveText("کپی", "Copy")) {
                        exportId=item.id
                        runCatching {
                            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(
                                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION),91)
                        }.onFailure { note(liveText("انتخاب پوشه در این دستگاه در دسترس نیست", "Folder picker unavailable")) }
                    }
                    key(liveText("حذف", "Delete")) { confirm(item) }
                }
            }
            grid.put(row,FILL,0,1f,ui.d(6))
        }
        if (list.isNotEmpty()) repeat(4-minOf(4,list.size-page*4)) { grid.put(View(this),FILL,0,1f,ui.d(6)) }
        body.put(grid,FILL,0,1f)
        val bottom = ui.line()
        bottom.put(ui.label((if (LiveLanguage.english) "Page ${page+1}   ·   Items: ${list.size}" else "صفحهٔ ${page+1}   ·   ${list.size} مورد").faDigits(),14),0,FILL,1f)
        if(page>0) bottom.put(ui.action(liveText("صفحهٔ قبل", "Previous")){page--;render()},ui.d(140),FILL)
        if((page+1)*4<list.size) bottom.put(ui.action(liveText("صفحهٔ بعد", "Next")){page++;render()},ui.d(140),FILL,gap=ui.d(8))
        body.put(bottom,FILL,ui.d(40),gap=ui.d(9))
        if(body.parent==null) setContentView(body)
        (requested ?: keys.find { it.contentDescription==focused } ?: tabs.getChildAt(tab)).requestFocus()
        highlight=null
    }
    private fun confirm(item:Capture) {
        if (item.keep) { note(liveText("ابتدا قفل ضبط را بردارید", "Unlock the recording first"));return }
        val question=if(item.state==Capture.WAITING) liveText("زمان‌بندی این ضبط لغو شود؟", "Cancel this scheduled recording?") else liveText("فایل ضبط‌شده حذف شود؟", "Delete the recording?")
        AlertDialog.Builder(this).setTitle(question).setMessage(item.title)
            .setNegativeButton(liveText("بازگشت", "Back"),null).setPositiveButton(liveText("تأیید", "Confirm")) { _,_ ->
                if (book.get(item.id)?.state!=item.state) { render(); return@setPositiveButton }
                kotlin.concurrent.thread {
                    val ok = RecordingStore(applicationContext).removeItem(item)
                    runOnUiThread {
                        if(!ok) note(liveText("حذف نشد. دسترسی پوشه را بررسی کنید", "Could not delete. Check folder access"))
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
            (if (LiveLanguage.english) "  ·  Approx. $minutes min at normal quality" else "  ·  حدود $minutes دقیقه جا در کیفیت معمولی")
        } else ""
        val cap=if (book.cap==0L) liveText("نامحدود", "Unlimited") else (if (LiveLanguage.english) "${book.cap/MIB/1024} GB" else "${book.cap/MIB/1024} گیگابایت")
        val options=arrayOf(liveText("بدون سقف", "No limit"),liveText("۱ گیگابایت", "1 GB"),liveText("۴ گیگابایت", "4 GB"),liveText("۸ گیگابایت", "8 GB"),liveText("۱۶ گیگابایت", "16 GB"),liveText("۳۲ گیگابایت", "32 GB"),
            if (book.clean) liveText("خاموش کردن حذف خودکار", "Disable auto-delete") else liveText("فعال کردن حذف خودکار…", "Enable auto-delete…"))
        AlertDialog.Builder(this).setTitle((if (LiveLanguage.english) "$used MB used · Limit $cap$space" else "مصرف $used مگابایت از $cap$space").faDigits()).setItems(options) { _,i ->
            if(i<6) { book.cap=listOf(0,1,4,8,16,32)[i]*1024*MIB;budget() }
            else if(book.clean) {book.clean=false;note(liveText("حذف خودکار خاموش شد", "Auto-delete off"))}
            else AlertDialog.Builder(this).setTitle(liveText("حذف خودکار ضبط‌های قدیمی؟", "Auto-delete older recordings?"))
                .setMessage(liveText("اگر سقف یا فضای آزاد کافی نباشد، فایل‌های کامل و بدون قفل از قدیمی‌ترین مورد برای همیشه حذف می‌شوند. شامل حافظهٔ جانبی هم می‌شود.", "When space runs low or the limit is reached, completed unlocked recordings are permanently deleted, oldest first. Includes external storage."))
                .setNegativeButton(liveText("بازگشت", "Back"),null).setPositiveButton(liveText("فعال‌سازی", "Enable")){_,_->book.clean=true}.show()
        }.setNegativeButton(liveText("بازگشت", "Back"),null).show()
    }
    private fun storage() {
        AlertDialog.Builder(this).setTitle(liveText("محل ضبط‌های بعدی", "Save future recordings to")).setItems(arrayOf(liveText("حافظهٔ داخلی برنامه", "Private app storage"),liveText("انتخاب پوشه یا حافظهٔ USB", "Choose folder or USB"))) { _,i ->
            if (i==0) {book.folder="";if(intent.getBooleanExtra("storage",false)) finish() else render()} else runCatching {
                startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION),90)
            }.onFailure { note(liveText("انتخاب پوشه در این دستگاه در دسترس نیست", "Folder picker unavailable")) }
        }.setOnCancelListener { if(intent.getBooleanExtra("storage",false)) finish() }.show()
    }
    @Deprecated("TV document picker")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode==91) {
            val id=exportId
            exportId=null
            if(resultCode!=RESULT_OK) return
            val folder=data?.data?.toString() ?: return
            val item=id?.let(book::get) ?: return note(liveText("ضبط پیدا نشد", "Recording missing"))
            copyRecording(item,folder)
            return
        }
        if (requestCode!=90) return
        if (resultCode!=RESULT_OK) {
            if(intent.getBooleanExtra("storage",false)) finish()
            return
        }
        val uri = data?.data ?: return
        runCatching {
            contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            book.folder=uri.toString()
            if(intent.getBooleanExtra("storage",false)) finish() else render()
        }.onFailure { note(liveText("دسترسی پایدار به این پوشه ممکن نیست", "Persistent folder access unavailable")) }
    }
    private fun copyRecording(item:Capture,folder:String) {
        val app=applicationContext
        val stop=AtomicBoolean()
        val progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal)
        progress.max=100
        val title=liveText("کپی و بررسی","Copy and verify")
        val dialog=AlertDialog.Builder(this).setTitle("$title  0%".faDigits()).setView(progress)
            .setNegativeButton(liveText("لغو","Cancel")) { _,_ -> stop.set(true) }
            .setOnCancelListener { stop.set(true) }.show()
        kotlin.concurrent.thread(name="live-export") {
            val ok=runCatching {
                RecordingStore(app).export(item,folder,stop::get) { percent ->
                    main.post {
                        if(!isDestroyed && dialog.isShowing) {
                            progress.progress=percent
                            dialog.setTitle("$title  $percent%".faDigits())
                        }
                    }
                }
            }.getOrDefault(false)
            main.post {
                if(!isDestroyed && dialog.isShowing) dialog.dismiss()
                app.note(when {
                    ok -> liveText("کپی تأیید شد  ·  ","Copy verified  ·  ")+app.recordLocation(folder)
                    stop.get() -> liveText("کپی لغو شد. ضبط اصلی محفوظ است.","Copy canceled. Original preserved.")
                    else -> liveText("کپی انجام نشد. دسترسی، فضا و اتصال حافظه را بررسی کنید","Copy failed. Check access, space and drive connection")
                })
            }
        }
    }

    private fun feeds() {
        if(updating) {note(liveText("در حال دریافت جدول", "Downloading guide"));return}
        val field=EditText(this).apply {
            hint="https://example.org/guide.xml.gz"
            setText(ExtraGuide.urls(this@RecordingsActivity))
            setSingleLine(false)
            maxLines=4
            textDirection=View.TEXT_DIRECTION_LTR
        }
        AlertDialog.Builder(this).setTitle(liveText("تا سه نشانی جدول پخش", "Up to three guide URLs"))
            .setMessage(liveText("نشانی‌های HTTPS را با فاصله جدا کنید. برای حذف، کادر را خالی کنید.", "Separate HTTPS URLs with spaces. Clear to remove."))
            .setView(field).setNegativeButton(liveText("بازگشت", "Back"),null).setPositiveButton(liveText("ذخیره و دریافت", "Save and download")) { _,_ ->
                val urls = field.text.toString()
                updating=true
                kotlin.concurrent.thread {
                    val message=runCatching {
                        if (!ExtraGuide.set(applicationContext,urls)) liveText("نشانی معتبر نیست", "Invalid URL")
                        else if(urls.isBlank()) liveText("نشانی‌ها حذف شدند", "URLs removed")
                        else {
                            val n=ExtraGuide.update(applicationContext,true,cancel::get)
                            if (n>0) (if (LiveLanguage.english) "Listings received: $n" else "$n برنامه دریافت شد").faDigits() else liveText("جدول تازه پیدا نشد", "No new guide found")
                        }
                    }.getOrDefault(liveText("دریافت جدول ناموفق بود", "Guide download failed"))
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
        controls.put(ui.action(liveText("۳۰ ثانیه عقب", "Back 30 sec")){engine.seekTo((engine.currentPosition-30000).coerceAtLeast(0))},ui.d(142),FILL)
        val pause=ui.action(liveText("مکث", "Pause")) {}
        pause.setOnClickListener { if(engine.isPlaying) engine.pause() else engine.play() }
        controls.put(pause,ui.d(90),FILL,gap=ui.d(6))
        controls.put(ui.action(liveText("۳۰ ثانیه جلو", "Forward 30 sec")){engine.seekTo(engine.currentPosition+30000)},ui.d(142),FILL,gap=ui.d(6))
        fun showTracks(text:Boolean) {
            val options=tracks.options(text) { caption.visibility=View.GONE }
            AlertDialog.Builder(this).setTitle(if(text) liveText("زیرنویس ضبط", "Recorded subtitles") else liveText("زبان صدا", "Audio language"))
                .setSingleChoiceItems(options.map { it.label }.toTypedArray(),options.indexOfFirst { it.active }) { dialog,i ->
                    if(player===engine) options[i].select()
                    dialog.dismiss()
                }.show()
        }
        controls.put(ui.action(liveText("صدا", "Audio")){showTracks(false)},ui.d(86),FILL,gap=ui.d(6))
        controls.put(ui.action(liveText("زیرنویس", "Subtitles")){showTracks(true)},ui.d(102),FILL,gap=ui.d(6))
        controls.put(ui.action(liveText("بازگشت", "Back")){closeMovie()},ui.d(98),FILL,gap=ui.d(6))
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
            override fun onIsPlayingChanged(isPlaying:Boolean) { pause.text=if(isPlaying) liveText("مکث", "Pause") else liveText("پخش", "Play") }
            override fun onPlaybackStateChanged(state:Int) {
                if (state==Player.STATE_ENDED && player===engine) { playing=null;book.put(item.copy(position=0,part=0));closeMovie() }
            }
            override fun onPlayerError(error:androidx.media3.common.PlaybackException) {
                if (player===engine) {note(liveText("فایل قابل پخش نیست یا در دسترس نیست", "File unavailable or unplayable"));closeMovie()}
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
