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
        if (latest!=item || item.id==watching || item.state==Capture.ACTIVE) return false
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

    fun open(job:Capture, folder:String, mp4:Boolean, index:Int):Pair<String,OutputStream> {
        val ext=if(mp4) ".mp4" else ".ts"
        val name="Kashi-"+job.station.replace(Regex("[^\\p{L}0-9_-]"),"_").take(36)+"-"+job.id.take(12)+"-"+index+ext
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
