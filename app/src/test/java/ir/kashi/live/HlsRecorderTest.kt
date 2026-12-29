package ir.kashi.live

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import org.junit.Assert.*
import org.junit.Test

class HlsRecorderTest {
    @Test fun signalPlaylistEndOnlyOnEndlist() {
        var ended=0
        fun run(stop:Boolean)=HlsRecorder.captureStream(url,ByteArrayOutputStream(),{stop},{},{ uri ->
            if(uri.path.endsWith(".m3u8")) media(0,true,"a.ts").inputStream() else packets.inputStream()
        },{},2500000,{},{},null,{ended++})
        run(true)
        assertEquals(0,ended)
        run(false)
        assertEquals(1,ended)
    }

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
            "#EXT-X-MAP:URI=\"stream.mp4\",BYTERANGE=\"128@0\"","#EXT-X-BYTERANGE:40@0","#EXT-X-GAP")) {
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

    @Test fun recoveryResumesWithExactBoundariesAndNoRepeatedWrites() {
        val out = ByteArrayOutputStream()
        val events = mutableListOf<String>()
        var polls = 0
        var failed = 0
        HlsRecorder.capture(url,out,{false},{},{ uri ->
            when {
                uri.path.endsWith("a.ts") || uri.path.endsWith("c.ts") -> packets.inputStream()
                uri.path.endsWith("b.ts") -> { failed++; throw IOException("missing") }
                ++polls==1 -> media(1,false,"a.ts").inputStream()
                polls==2 -> media(2,false,"b.ts").inputStream()
                else -> media(2,true,"b.ts","c.ts").inputStream()
            }
        },{},0,{ events.add("format:$it") },{ events.add("gap") },{ events.add("segment:$it") })
        assertEquals(3,failed)
        assertEquals(listOf("format:false","segment:4000","gap","segment:4000"),events)
        assertArrayEquals(packets+packets,out.toByteArray())
    }

    @Test fun longRegionalManifestStartsAtLiveEdgeWithBoundedHistory() {
        val list=buildString {
            appendLine("#EXTM3U")
            appendLine("EXT-X-VERSION:6")
            appendLine("#EXT-X-MEDIA-SEQUENCE:1797503841447600")
            for (i in 1..1800) {
                appendLine("#EXTINF:2.0,")
                appendLine("a".repeat(150)+"-$i.ts")
            }
            appendLine("#EXT-X-ENDLIST")
        }
        assertTrue(list.length>256*1024)
        val out=ByteArrayOutputStream()
        HlsRecorder.capture("https://live.telewebion.ir/news/playlist.m3u8",out,{false},{},{ uri ->
            if(uri.path.endsWith(".m3u8")) list.byteInputStream()
            else { assertTrue(uri.path.endsWith("-1800.ts"));packets.inputStream() }
        },{})
        assertArrayEquals(packets,out.toByteArray())
    }

    @Test fun acceptsOnlyScopedRegionalRoutingHints() {
        assertTrue(HlsRecorder.accepts("https://live.telewebion.ir/live.m3u8?isp=abc&city=city01"))
        assertFalse(HlsRecorder.accepts("https://example.org/live.m3u8?isp=abc"))
        assertFalse(HlsRecorder.accepts("https://live.telewebion.ir/live.m3u8?isp=abc&token=x"))
    }
    @Test fun choosesLimitedBitrateAndValidatesEveryOriginAndQuery() {
        val master = """#EXTM3U
            |#EXT-X-STREAM-INF:BANDWIDTH=5700000
            |first.m3u8
            |#EXT-X-STREAM-INF:BANDWIDTH=650000
            |https://video.akamaized.net/second.m3u8?quality=sd
            |#EXT-X-STREAM-INF:BANDWIDTH=2300000
            |third.m3u8
        """.trimMargin()
        val hits = mutableListOf<String>()
        assertTrue(HlsRecorder.accepts("$url?v=2&lang=tr"))
        for (bad in listOf("?session=123","?secret=abc","?v=2&sid=a","?lang=bad%26token","?v=2#foo")) {
            assertFalse(HlsRecorder.accepts(url+bad))
        }
        val root = java.net.URI(url)
        for (bad in listOf("http://video.akamaized.net/chunk","https://akamaized.net.other.org/x",
            "//127.0.0.1/","//video.akamaized.net@other.org/x","https://other.org/x","https://video.akamaized.net:8080/")) {
            assertThrows(IllegalArgumentException::class.java) { HlsRecorder.resolve(root,bad) }
        }
        HlsRecorder.capture(url,ByteArrayOutputStream(),{false},{},{ uri ->
            hits.add(uri.toString())
            when(uri.path) {
                "/hls/live.m3u8" -> master.byteInputStream()
                "/second.m3u8" -> media(1,true,"part.ts?v=1").inputStream()
                else -> packets.inputStream()
            }
        },{},700000,{ assertFalse(it) },{},null)
        assertEquals(listOf(url,"https://video.akamaized.net/second.m3u8?quality=sd",
            "https://video.akamaized.net/part.ts?v=1"),hits)
    }

    private fun box(tag:String,text:String):ByteArray {
        val data = text.toByteArray()
        return java.nio.ByteBuffer.allocate(8+data.size).putInt(8+data.size)
            .put(tag.toByteArray()).put(data).array()
    }
    private fun captureMp4(init:ByteArray, frag:ByteArray, out:ByteArrayOutputStream, events:MutableList<String>) {
        val list = """#EXTM3U
            |#EXT-X-MAP:URI="init.mp4"
            |#EXTINF:4.125,
            |latest.m4s
            |#EXT-X-ENDLIST
        """.trimMargin()
        HlsRecorder.capture(url,out,{false},{},{ uri ->
            when(uri.path) {
                "/hls/live.m3u8" -> list.byteInputStream()
                "/hls/init.mp4" -> init.inputStream()
                else -> frag.inputStream()
            }
        },{},0,{ events.add("format:$it") },{}, { events.add("finished:$it") })
    }

    @Test fun singleInitSectionThenFragmentedMp4SupportsRotatingDestinations() {
        val out = ByteArrayOutputStream()
        val events = mutableListOf<String>()
        val init = box("ftyp","isom")+box("moov","mvex")
        val frag = box("styp","iso6")+box("moof","traf")+box("mdat","a".repeat(56000))
        captureMp4(init,frag,out,events)
        assertEquals(listOf("format:true","finished:0","finished:4125"),events)
        assertArrayEquals(init+frag,out.toByteArray())
    }

    @Test fun refusesProtectedMp4AndIncompleteFragments() {
        val init = box("ftyp","isom")+box("moov","mvex")
        val frag = box("moof","traf")+box("mdat","test")
        for (tag in listOf("pssh","senc","encv","tenc","enca","saiz")) {
            val out = ByteArrayOutputStream()
            assertThrows(IllegalArgumentException::class.java) {
                captureMp4(box("moov","mvex$tag"),frag,out,mutableListOf())
            }
            assertEquals(0,out.size())
            assertThrows(IllegalArgumentException::class.java) {
                captureMp4(init,box("moof","traf$tag")+box("mdat","test"),out,mutableListOf())
            }
            assertArrayEquals(init,out.toByteArray())
        }
        val events = mutableListOf<String>()
        assertThrows(IOException::class.java) {
            captureMp4(init,frag.copyOf(frag.size-1),ByteArrayOutputStream(),events)
        }
        assertEquals(listOf("format:true","finished:0"),events)
    }
}
