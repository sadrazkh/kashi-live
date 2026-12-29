package ir.kashi.live

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.io.File

/** A local document tree with optional silent corruption on the second part. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class RecordingExportTest {
    private val app get()=RuntimeEnvironment.getApplication()
    private class Drive(val folder: File): ContentProvider() {
        var corrupt=false
        override fun onCreate()=true
        override fun getType(uri:Uri)="video/mp2t"
        override fun query(uri:Uri,p:Array<out String>?,s:String?,a:Array<out String>?,o:String?):Cursor?=null
        override fun insert(uri:Uri,v:ContentValues?):Uri?=null
        override fun delete(uri:Uri,s:String?,a:Array<out String>?)=0
        override fun update(uri:Uri,v:ContentValues?,s:String?,a:Array<out String>?)=0
        override fun call(method:String,arg:String?,extras:Bundle?):Bundle {
            @Suppress("DEPRECATION")
            val uri=requireNotNull(extras?.getParcelable<Uri>("uri"))
            val result=Bundle()
            when(method) {
                "android:createDocument" -> {
                    val name=requireNotNull(extras?.getString("_display_name"))
                    val target=DocumentsContract.buildDocumentUriUsingTree(uri,name)
                    result.putParcelable("uri",target)
                }
                "android:deleteDocument" -> File(folder,DocumentsContract.getDocumentId(uri)).delete()
                else -> error(method)
            }
            return result
        }
        override fun openFile(uri:Uri,mode:String):ParcelFileDescriptor {
            val file=File(folder,DocumentsContract.getDocumentId(uri))
            if (mode=="r" && corrupt && file.name.endsWith("-002.ts")) file.appendText("bad")
            return ParcelFileDescriptor.open(file,ParcelFileDescriptor.parseMode(mode))
        }
    }

    @Test fun verifiedSplitCopyAndRollbackOnCorruptSecondPart() {
        val drive=Drive(File(app.cacheDir,"testdrive").apply { mkdirs() })
        drive.attachInfo(app,android.content.pm.ProviderInfo().apply { authority="test.drive"; exported=true })
        ShadowContentResolver.registerProviderInternal("test.drive",drive)
        val target=DocumentsContract.buildTreeDocumentUri("test.drive","usb").toString()
        val store=RecordingStore(app)
        val job=Capture("a","Channel","Title",1000,21000,state=Capture.DONE)
        val parts=(1..2).map { n ->
            val (uri,stream)=store.open(job,"",false,n)
            stream.use { it.write(byteArrayOf(1,2,n.toByte())) }
            uri
        }
        val saved=job.copy(uri=parts.first(),parts=parts.drop(1),bytes=6)
        val book=RecordBook(app)
        book.put(saved)
        drive.corrupt=true
        assertFalse(store.export(saved,target))
        assertEquals(0,drive.folder.listFiles()!!.size)
        drive.corrupt=false
        var cancel=false
        assertFalse(store.export(saved,target,{cancel}) { if(it>=50) cancel=true })
        assertTrue(cancel)
        assertEquals(0,drive.folder.listFiles()!!.size)
        assertEquals(saved,book.get(saved.id))
        val progress=mutableListOf<Int>()
        assertTrue(store.export(saved,target) { progress.add(it) })
        assertEquals(100,progress.last())
        assertTrue(progress.zipWithNext().all { (a,b)->a<b })
        assertEquals(saved,book.get(saved.id))
        parts.forEachIndexed { index,uri ->
            val original=File(Uri.parse(uri).path!!)
            assertArrayEquals(original.readBytes(),File(drive.folder,saved.recordName(index+1,false)).readBytes())
        }
        assertTrue(store.removeItem(saved))
        assertEquals(2,drive.folder.listFiles()!!.size)
    }
}
