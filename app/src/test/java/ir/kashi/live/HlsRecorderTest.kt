package ir.kashi.live

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import org.junit.Assert.*
import org.junit.Test

class HlsRecorderTest {
    private val url = "https://tv.example/hls/live.m3u8"
    private val packets = ByteArray(188*250) { if (it%188 == 0) 0x47 else 0 }
    private fun media(first:Int, end:Boolean, vararg names:String):ByteArray = buildString {
        append("#EXTM3U\n#EXT-X-MEDIA-SEQUENCE:$first\n")
        for (name in names) append("#EXTINF:4.0,\n$name\n")
        if (end) append("#EXT-X-ENDLIST\n")
    }.toByteArray()

    @Test fun masterLiveEdgeAndDuplicateSegments() {
        val master = """#EXTM3U
            |#EXT-X-STREAM-INF:BANDWIDTH=5700000
            |high.m3u8
            |#EXT-X-STREAM-INF:BANDWIDTH=650000
            |low.m3u8
            |#EXT-X-STREAM-INF:RESOLUTION=1280x720,BANDWIDTH=2300000
            |mid.m3u8
        """.trimMargin()
        val out = ByteArrayOutputStream()
        var poll = 0
        val hits = mutableListOf<String>()
        val saved = HlsRecorder.capture(url,out,{false},{},{ uri ->
            when (uri.path) {
                "/hls/live.m3u8" -> master.byteInputStream()
                "/hls/mid.m3u8" -> if (++poll == 1) media(8,false,"old.ts","a.ts").inputStream()
                    else media(9,true,"a.ts","b.ts").inputStream()
                else -> {
                    hits.add(uri.path)
                    object:java.io.ByteArrayInputStream(packets) {
                        override fun read(b:ByteArray,off:Int,len:Int) = super.read(b,off,minOf(317,len))
                    }
                }
            }
        },{})
        assertEquals(listOf("/hls/a.ts","/hls/b.ts"),hits)
        assertArrayEquals(packets+packets,out.toByteArray())
        assertEquals(packets.size*2L,saved)
    }

    @Test fun rejectsEncryptionUnsupportedFormatsAndUnsafeUrlsBeforeReadingSegments() {
        for (tag in listOf("#EXT-X-KEY:METHOD=AES-128,URI=\"x\"","#EXT-X-SESSION-KEY:METHOD=SAMPLE-AES",
            "#EXT-X-MAP:URI=\"stream.mp4\"","#EXT-X-BYTERANGE:40@0","#EXT-X-GAP")) {
            var requests = 0
            val out = ByteArrayOutputStream()
            assertThrows(Exception::class.java) {
                HlsRecorder.capture(url,out,{false},{},{
                    requests++
                    "#EXTM3U\n$tag\n#EXTINF:3,\nx.ts\n".byteInputStream()
                },{})
            }
            assertEquals(1,requests)
            assertEquals(0,out.size())
        }
        for (bad in listOf("http://tv.example/a.ts","https://root@tv.example/a.ts",
            "a.ts?token=x","//private.local/a.ts","//tv.example:9000/a.ts")) {
            assertThrows(IllegalArgumentException::class.java) {
                HlsRecorder.capture(url,ByteArrayOutputStream(),{false},{},{media(1,true,bad).inputStream()},{})
            }
        }
    }

    @Test fun retryBeforeWriteAndStopAtSegmentBoundary() {
        var attempts = 0
        var stop = false
        val out = ByteArrayOutputStream()
        val result = HlsRecorder.capture(url,out,{stop},{stop=true},{ uri ->
            if (uri.path.endsWith("m3u8")) media(4,false,"a.ts").inputStream()
            else if (++attempts == 1) throw IOException("temporary")
            else packets.inputStream()
        },{})
        assertEquals(2,attempts)
        assertEquals(packets.size.toLong(),result)
        assertArrayEquals(packets,out.toByteArray())
    }

    @Test fun missingSegmentLeavesValidPrefixAndNoDuplicates() {
        var polls = 0
        val out = ByteArrayOutputStream()
        assertThrows(IOException::class.java) {
            HlsRecorder.capture(url,out,{false},{},{ uri ->
                if (uri.path.endsWith("ts")) packets.inputStream()
                else if (++polls==1) media(1,false,"first.ts").inputStream()
                else media(3,true,"third.ts").inputStream()
            },{})
        }
        assertArrayEquals(packets,out.toByteArray())
    }

    @Test fun failedWritesAreNeverRetried() {
        var writes = 0
        val out = object:OutputStream() {
            override fun write(b:Int) { writes++; throw IOException("full") }
        }
        assertThrows(IOException::class.java) {
            HlsRecorder.capture(url,out,{false},{},{ uri ->
                if (uri.path.endsWith("ts")) packets.inputStream() else media(1,true,"a.ts").inputStream()
            },{})
        }
        assertEquals(1,writes)
    }
}
