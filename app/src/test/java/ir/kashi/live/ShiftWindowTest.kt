package ir.kashi.live

import java.io.File
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Test

class ShiftWindowTest {
    @Test fun rollingWindowUsesCompleteSegmentsAndPreservesPinnedFiles() {
        val base=Files.createTempDirectory("shift").toFile()
        try {
            val ring=ShiftWindow(File(base,"ring"),9000,2000)
            fun send(n:Int) { ring.write(ByteArray(188){n.toByte()});ring.commit(4000) }
            send(1)
            send(2)
            val (length,files)=ring.pin()
            assertEquals(8000L,length)
            send(3)
            val list=ring.index.readText()
            assertTrue(list.contains("#EXT-X-MEDIA-SEQUENCE:1"))
            assertFalse(list.contains("0.ts"))
            assertTrue(File(ring.dir,"0.ts").exists())
            assertEquals(376L,ring.bytes)
            ring.write(ByteArray(30))
            assertEquals(list,ring.index.readText())
            ring.clear()
            assertTrue(files.all { it.exists() })
            assertEquals(1,files.first().readBytes().first().toInt())
            assertTrue(ring.release())
            assertFalse(files.first().exists())
        } finally { base.deleteRecursively() }
    }
    @Test fun fragmentedWindowKeepsInitializationWhenByteLimitEvictsOldest() {
        val base=Files.createTempDirectory("shift").toFile()
        try {
            val ring=ShiftWindow(base,60000,500)
            ring.format(true)
            ring.write(ByteArray(40));ring.commit(0)
            repeat(3) { ring.write(ByteArray(200));ring.commit(5000) }
            val text=ring.index.readText()
            assertTrue(text.contains("#EXT-X-MAP:URI=\"init.mp4\""))
            assertTrue(text.contains("2.m4s"))
            assertEquals(10000L,ring.length)
            assertEquals(400L,ring.bytes)
            assertEquals(40L,File(base,"init.mp4").length())
            ring.clear()
        } finally { base.deleteRecursively() }
    }
}
