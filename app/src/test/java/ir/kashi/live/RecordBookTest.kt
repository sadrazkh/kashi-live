package ir.kashi.live

import android.content.Intent
import android.os.Looper
import java.io.File
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.LooperMode

@Config(sdk=[35])
@RunWith(RobolectricTestRunner::class)
@LooperMode(LooperMode.Mode.PAUSED)
class RecordBookTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val book get() = RecordBook(app)
    private fun job(start:Long) = Capture("IRIB3.ir","شبکه سه","آزمایش",start,start+HOUR_MS)

    @Test fun launchOnlyUsesAnExplicitChoiceAndExistingStation() {
        val library=Library(app)
        val station=Channel("IRIB3.ir","IRIB 3","","IR","fas","")
        library.watched(station)
        assertNull(library.firstStation())
        library.startup="recent"
        assertEquals("recent" to station.id,Library(app).firstStation())
        library.remember=false
        assertNull(library.firstStation())
        library.startup="favorites"
        assertNull(library.firstStation())
        library.toggle(station)
        assertEquals("favorites" to station.id,Library(app).firstStation())
        library.toggle(station)
        assertNull(library.firstStation())
    }

    @Test fun onlyOfferedRecordingDurationsAreRestored() {
        val prefs=app.getSharedPreferences("live_record_defaults",0)
        assertEquals(30,RecordPrompt.duration(app))
        prefs.edit().putInt("minutes",60).apply()
        assertEquals(60,RecordPrompt.duration(app))
        prefs.edit().putInt("minutes",-1).apply()
        assertEquals(30,RecordPrompt.duration(app))
    }

    @Test fun schedulingConflictsCancelAndRecovery() {
        val now = System.currentTimeMillis()
        val first = job(now+HOUR_MS)
        assertTrue(book.add(first).contains("زمان‌بندی"))
        assertEquals(first,book.get(first.id))
        assertTrue(book.add(job(now+HOUR_MS+1)).contains("تداخل"))
        book.forget(first)
        assertNull(book.get(first.id))
        val old = job(now-2*HOUR_MS)
        book.put(old)
        book.restore()
        assertEquals(Capture.PARTIAL,book.get(old.id)?.state)
        assertFalse(book.add(job(now).copy(until=now+7*HOUR_MS)).contains("ارسال"))
    }

    @Test fun recurrenceUsesWallClockAndDoesNotInheritOutput() {
        val start=Instant.parse("2026-03-28T18:00:00Z").toEpochMilli()
        val source=job(start).copy(repeatDays=1,uri="file:///example",bytes=188)
        val next=source.next(start+HOUR_MS,ZoneId.of("Europe/London"))!!
        assertEquals(23*HOUR_MS,next.from-start)
        assertEquals(0L,next.bytes)
        assertEquals("",next.uri)
        assertNotEquals(source.id,next.id)
        assertEquals(Capture.WAITING,next.state)
        assertEquals(start+14*24*HOUR_MS,source.copy(repeatDays=7).next(start+8*24*HOUR_MS,ZoneId.of("UTC"))!!.from)
    }

    @Test fun serviceContinuesWithoutViewerAndSavesCompletePacketsOnStop() {
        val job = job(System.currentTimeMillis())
        book.put(job)
        val controller = Robolectric.buildService(RecordService::class.java).create()
        val service=controller.get()
        val started=java.util.concurrent.CountDownLatch(1)
        var attempts=0
        service.transfer = { _, out, stop, progress ->
            if (++attempts==1) throw java.io.IOException("primary unavailable")
            out.write(ByteArray(188){0x47})
            progress(188)
            started.countDown()
            repeat(600) { if (!stop()) Thread.sleep(5) }
            188L
        }
        service.onStartCommand(Intent().putExtra("id",job.id),0,1)
        assertTrue(started.await(10,java.util.concurrent.TimeUnit.SECONDS))
        assertEquals(2,attempts)
        assertEquals(job.id,RecordService.running)
        assertEquals(Capture.ACTIVE,book.get(job.id)?.state)
        service.onStartCommand(Intent("ir.kashi.live.STOP_RECORDING").putExtra("id",job.id),0,2)
        for (i in 0..400) {
            shadowOf(Looper.getMainLooper()).idle()
            if(RecordService.running==null) break
            Thread.sleep(5)
        }
        val saved=book.get(job.id)!!
        assertEquals(Capture.DONE,saved.state)
        assertEquals(188L,saved.bytes)
        assertEquals(188L,File(java.net.URI(saved.uri)).length())
        controller.destroy()
    }

    @Test fun adjacentReservationWaitsUntilPreviousFileCloses() {
        val first = job(System.currentTimeMillis())
        book.put(first)
        val controller = Robolectric.buildService(RecordService::class.java).create()
        val service = controller.get()
        val entered = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        var transfers = 0
        service.transfer = { _,out,_,_ ->
            out.write(ByteArray(188) { 0x47 })
            if (++transfers==1) {
                entered.countDown()
                release.await(10,java.util.concurrent.TimeUnit.SECONDS)
            }
            188L
        }
        service.onStartCommand(Intent().putExtra("id",first.id),0,1)
        assertTrue(entered.await(10,java.util.concurrent.TimeUnit.SECONDS))
        // Simulate the clock reaching the second slot during the first write.
        val boundary=System.currentTimeMillis()
        book.put(book.get(first.id)!!.copy(until=boundary))
        val second=job(boundary)
        book.put(second)
        service.onStartCommand(Intent().putExtra("id",second.id),0,2)
        assertEquals(Capture.WAITING,book.get(second.id)?.state)
        assertEquals(first.id,RecordService.running)
        release.countDown()
        for (i in 0..500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (RecordService.running==null) break
            Thread.sleep(5)
        }
        assertNull(RecordService.running)
        assertEquals(2,transfers)
        assertEquals(188L,book.get(second.id)?.bytes)
        controller.destroy()
    }

    @Test fun interruptedRecordingUsesSeparatePartsAndKeepsResumePosition() {
        val first=job(System.currentTimeMillis()).copy(bitrate=850000)
        book.put(first)
        val controller=Robolectric.buildService(RecordService::class.java).create()
        val service=controller.get()
        var writes=0
        val sources=mutableListOf<String>()
        service.transfer={ url,out,_,progress ->
            sources.add(url)
            writes++
            out.write(ByteArray(188){ writes.toByte() })
            progress(188)
            if(writes==1) throw java.io.IOException("network")
            188L
        }
        service.onStartCommand(Intent().putExtra("id",first.id),0,1)
        for (i in 0..500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (RecordService.running==null) break
            Thread.sleep(5)
        }
        val saved=book.get(first.id)!!
        assertEquals(Capture.PARTIAL,saved.state)
        assertEquals(376L,saved.bytes)
        assertEquals(2,saved.files().size)
        assertTrue(saved.note.contains("وقفه"))
        assertEquals(sources.distinct().size>1,saved.note.contains("تغییر منبع"))
        assertFalse(saved.note.contains("https"))
        saved.files().forEachIndexed { i,uri ->
            assertEquals(i+1,File(java.net.URI(uri)).readBytes().first().toInt())
        }
        book.put(saved.copy(position=345,part=1,keep=true))
        val current=book.get(first.id)!!
        assertEquals(1,current.part)
        assertEquals(850000,current.bitrate)
        assertTrue(current.keep)
        controller.destroy()
    }

    @Test fun optInCleanupProtectsLockedAndUnfinishedItems() {
        val store=RecordingStore(app)
        val time=System.currentTimeMillis()
        val dir=File(app.noBackupFilesDir,"recordings").apply {mkdirs()}
        fun archived(offset:Long,keep:Boolean=false):Capture {
            val file=File.createTempFile("saved",".ts",dir)
            val old=job(time-offset).copy(state=Capture.DONE,uri=android.net.Uri.fromFile(file).toString(),bytes=200,keep=keep)
            book.put(old)
            return old
        }
        val locked=archived(3,true)
        val old=archived(2)
        val partial=archived(1).copy(state=Capture.PARTIAL)
        book.put(partial)
        book.cap=650
        assertFalse(store.room(job(time),100,true))
        assertNotNull(book.get(old.id))
        book.clean=true
        assertTrue(store.room(job(time),100,true))
        assertNull(book.get(old.id))
        assertFalse(store.room(job(time),300,true))
        assertNotNull(book.get(locked.id))
        assertNotNull(book.get(partial.id))
    }

    @Test fun generatedAudioVideoFixtureThroughRecorder() {
        val path = System.getenv("KASHI_TEST_TS")
        org.junit.Assume.assumeTrue(!path.isNullOrBlank())
        val input=File(requireNotNull(path))
        val output=File(input.parentFile,"kashi7-recorded.ts")
        val manifest="#EXTM3U\n#EXT-X-TARGETDURATION:5\n#EXT-X-MEDIA-SEQUENCE:0\n#EXTINF:5.0,\npart.ts\n#EXT-X-ENDLIST\n"
        val count=output.outputStream().use { sink ->
            HlsRecorder.capture("https://test.example/index.m3u8",sink,{false},{},
                { uri -> if (uri.path.endsWith(".ts")) input.inputStream() else manifest.byteInputStream() },{})
        }
        assertEquals(input.length(),count)
        assertArrayEquals(input.readBytes(),output.readBytes())
    }
    @Test fun successfulSamplesMustStillMatchRouteAndSource() {
        val source=Source("https://stream.example.org/live.m3u8","","","")
        val now=System.currentTimeMillis()
        RecordProbe.save(app,"TV",source.url,true,now)
        assertEquals(listOf("TV"),RecordProbe.tested(app,now) { listOf(source) })
        assertTrue(RecordProbe.tested(app,now) { emptyList() }.isEmpty())
        assertTrue(RecordProbe.tested(app,now+25*HOUR_MS) { listOf(source) }.isEmpty())
        val old=Names.elsewhere
        try {
            Names.elsewhere={true}
            assertTrue(RecordProbe.tested(app,now) { listOf(source) }.isEmpty())
        } finally { Names.elsewhere=old }
        RecordProbe.save(app,"TV",source.url,false,now)
        assertTrue(RecordProbe.tested(app,now) { listOf(source) }.isEmpty())
    }

    @Test fun readablePartNamesAndSafeFailedExport() {
        val app=RuntimeEnvironment.getApplication()
        val book=RecordBook(app)
        val store=RecordingStore(app)
        val job=Capture("key","TV/1","News:../live",0L,60000L,state=Capture.DONE)
        assertTrue(job.recordName(2,true).contains("TV_1-News_live"))
        assertTrue(job.recordName(2,true).endsWith("-002.mp4"))
        val (uri,out)=store.open(job,"",false,1)
        out.use { it.write(123) }
        val saved=job.copy(uri=uri,bytes=1)
        book.put(saved)
        assertFalse(store.export(saved,"content://invalid"))
        assertEquals(saved,book.get(saved.id))
        assertEquals(1L,File(android.net.Uri.parse(uri).path!!).length())
        assertTrue(store.removeItem(saved))
    }
}
