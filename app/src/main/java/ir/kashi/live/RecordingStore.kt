package ir.kashi.live

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File
import java.io.IOException
import java.io.OutputStream

internal const val MIB = 1048576L
internal class RecordingStore(private val app:Context) {
    private val book = RecordBook(app)
    private val dir = File(app.noBackupFilesDir,"recordings")
    companion object {
        @Volatile var watching:String?=null
        private var exporting:String?=null
        private val guard=Any()
    }

    fun remove(value:String):Boolean = runCatching {
        val uri=Uri.parse(value)
        when (uri.scheme) {
            "file" -> {
                val local=File(requireNotNull(uri.path)).canonicalFile
                local.parentFile==dir.canonicalFile && (!local.exists() || local.delete())
            }
            "content" -> DocumentsContract.deleteDocument(app.contentResolver,uri)
            else -> false
        }
    }.getOrDefault(false)

    fun removeItem(item:Capture):Boolean = synchronized(guard) {
        val latest=book.get(item.id) ?: return true
        if (latest!=item || item.id==exporting || item.id==watching || item.state==Capture.ACTIVE) return false
        val left=item.files().filterNot(::remove)
        if (left.isEmpty()) book.forget(item)
        else book.put(item.copy(uri=left.first(),parts=left.drop(1),position=0,part=0))
        left.isEmpty()
    }

    // The optional quota covers indexed recordings, including any on removable drives.
    fun room(job:Capture, needed:Long, internal:Boolean):Boolean = synchronized(guard) {
        val cap=book.cap
        fun free() = !internal || app.noBackupFilesDir.usableSpace > 96*MIB + needed
        if (cap==0L && free()) return true
        val all=book.all()
        var total=all.sumOf { it.bytes }
        fun fits()=free() && (cap==0L || total+needed<=cap)
        if (fits()) return true
        if (!book.clean || cap!=0L && job.bytes+needed>cap) return false
        for (old in all.asReversed()) {
            if (old.keep || old.id==job.id || old.state!=Capture.DONE || old.bytes<=0) continue
            if (removeItem(old)) total-=old.bytes
            if (fits()) return true
        }
        false
    }

    // Pin only the source. Slow removable drives must not block quota checks.
    fun export(item:Capture, folder:String, cancelled:()->Boolean={false},
               progress:(Int)->Unit={}):Boolean {
        synchronized(guard) {
            if (exporting!=null || book.get(item.id)!=item || folder.isBlank() ||
                item.state !in listOf(Capture.DONE,Capture.PARTIAL) || item.files().isEmpty()) return false
            exporting=item.id
        }
        val created=mutableListOf<String>()
        return try {
            val files=item.files().map { value ->
                val uri=Uri.parse(value)
                require(uri.scheme=="file")
                File(requireNotNull(uri.path)).canonicalFile.also {
                    require(it.parentFile==dir.canonicalFile && it.length()>0)
                }
            }
            val total=files.sumOf { it.length() }
            val buffer=ByteArray(65536)
            var processed=0L
            var reported=-1
            fun checkCancel() {
                if(cancelled()) throw java.io.InterruptedIOException("Export cancelled")
            }
            fun transfer(input:java.io.InputStream, output:OutputStream?, expected:Long):ByteArray {
                val digest=java.security.MessageDigest.getInstance("SHA-256")
                var count=0L
                while(true) {
                    checkCancel()
                    val n=input.read(buffer)
                    if(n<0) break
                    count+=n
                    check(n>0 && count<=expected)
                    digest.update(buffer,0,n)
                    output?.write(buffer,0,n)
                    processed+=n
                    val pct=(processed*50/total).coerceAtMost(99).toInt()
                    if(pct!=reported) { reported=pct; progress(pct) }
                }
                check(count==expected)
                return digest.digest()
            }
            files.forEachIndexed { index,file ->
                checkCancel()
                val size=file.length()
                val (target,output)=open(item,folder,file.extension=="mp4",index+1)
                created.add(target)
                val expected=output.use { out -> file.inputStream().use { transfer(it,out,size) } }
                checkCancel()
                val actual=requireNotNull(app.contentResolver.openInputStream(Uri.parse(target))).use {
                    transfer(it,null,size)
                }
                check(expected.contentEquals(actual))
            }
            checkCancel()
            progress(100)
            true
        } catch (_:Exception) {
            created.forEach { remove(it) }
            false
        } finally {
            synchronized(guard) { exporting=null }
        }
    }

    fun open(job:Capture, folder:String, mp4:Boolean, index:Int):Pair<String,OutputStream> {
        val name=job.recordName(index,mp4)
        if (folder.isBlank()) {
            if (!(dir.isDirectory || dir.mkdirs())) throw IOException()
            val file=File(dir,name)
            if (!file.createNewFile()) throw IOException()
            return Uri.fromFile(file).toString() to file.outputStream().buffered(65536)
        }
        val root=Uri.parse(folder)
        val tree=DocumentsContract.buildDocumentUriUsingTree(root,DocumentsContract.getTreeDocumentId(root))
        val uri=DocumentsContract.createDocument(app.contentResolver,tree,if(mp4) "video/mp4" else "video/mp2t",name)
            ?: throw IOException()
        try {
            val out=app.contentResolver.openOutputStream(uri,"w") ?: throw IOException()
            return uri.toString() to out.buffered(65536)
        } catch(e:Exception) { remove(uri.toString()); throw e }
    }
}

internal fun Capture.recordName(index:Int,mp4:Boolean):String {
    fun safe(s:String)=s.replace(Regex("[^\\p{L}\\p{N}_-]+"),"_").take(22)
    val stamp=java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmm",java.util.Locale.ROOT)
        .format(java.time.Instant.ofEpochMilli(from).atZone(java.time.ZoneId.systemDefault()))
    return "Kashi-$stamp-"+safe(station)+"-"+safe(title)+"-"+safe(id).take(12)+"-"+index.toString().padStart(3,'0')+if(mp4) ".mp4" else ".ts"
}

internal fun Context.recordLocation(folder:String):String {
    if(folder.isBlank()) return (liveText("حافظهٔ خصوصی برنامه  ·  ", "Private app storage  ·  ")+noBackupFilesDir.usableSpace/MIB+liveText(" مگابایت آزاد", " MB free")).faDigits()
    return runCatching {
        val uri=Uri.parse(folder)
        val path=DocumentsContract.getTreeDocumentId(uri)
        if(uri.authority=="com.android.externalstorage.documents") path.replace(":"," / ")
        else liveText("پوشهٔ انتخابی", "Selected folder")
    }.getOrDefault(liveText("پوشهٔ انتخابی", "Selected folder"))
}

/** Query a matching Android external storage root off the UI thread. Some TV
 * document providers expose no space information. Never substitute internal free space. */
internal fun Context.driveSpace(folder:String):Long? = runCatching {
    val uri=Uri.parse(folder)
    val authority=uri.authority ?: return null
    if(authority!="com.android.externalstorage.documents") return null
    val id=DocumentsContract.getTreeDocumentId(uri).substringBefore(':')
    val columns=arrayOf(DocumentsContract.Root.COLUMN_DOCUMENT_ID,DocumentsContract.Root.COLUMN_AVAILABLE_BYTES)
    contentResolver.query(DocumentsContract.buildRootsUri(authority),columns,null,null,null)?.use { cursor ->
        val root=cursor.getColumnIndexOrThrow(columns[0])
        val free=cursor.getColumnIndexOrThrow(columns[1])
        while(cursor.moveToNext()) {
            if(cursor.getString(root)?.substringBefore(':')==id && !cursor.isNull(free)) {
                return cursor.getLong(free).takeIf { it>=0 }
            }
        }
    }
    null
}.getOrNull()

internal fun availableLabel(bytes:Long) =
    ("  ·  "+bytes/MIB+liveText(" مگابایت آزاد"," MB free")).faDigits()
