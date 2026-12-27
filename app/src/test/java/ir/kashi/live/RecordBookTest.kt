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
}
