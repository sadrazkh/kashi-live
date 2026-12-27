package ir.kashi.live

import java.io.ByteArrayOutputStream
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import javax.net.ssl.HttpsURLConnection

/** Blocking worker for authorized, clear, muxed MPEG-TS HLS. The caller owns the destination. */
internal object HlsRecorder {
    private const val PACKET = 188
    private const val MAX_PLAYLIST = 256 * 1024
    private const val MAX_SEGMENT = 32 * 1024 * 1024
    private val host = Regex("""(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}""")
    private val bitrate = Regex("""(?:^|,)BANDWIDTH=(\d+)(?:,|$)""")
    private data class Segment(val number:Long, val url:URI, val gap:Boolean)
    private data class Index(val variant:URI?, val segments:List<Segment>, val poll:Long, val end:Boolean)

    fun record(url:String, output:OutputStream, stop:()->Boolean, progress:(Long)->Unit):Long =
        capture(url,output,stop,progress,::request) { Thread.sleep(it) }

    private fun request(uri:URI):InputStream {
        val conn = uri.toURL().openConnection() as HttpsURLConnection
        try {
            conn.instanceFollowRedirects = false
            conn.useCaches = false
            conn.connectTimeout = 4000
            conn.readTimeout = 4500
            conn.setRequestProperty("Accept-Encoding","identity")
            val status = conn.responseCode
            if (status in 500..599 || status == 408) throw IOException("Temporary HLS error")
            require(status == 200)
            val length = conn.contentLengthLong
            require(length <= MAX_SEGMENT)
            return object : FilterInputStream(conn.inputStream) {
                var bytes = 0L
                override fun read(b:ByteArray, off:Int, len:Int):Int {
                    val n = super.read(b,off,len)
                    if (n < 0 && length >= 0 && bytes != length) throw IOException("Incomplete HLS response")
                    if (n > 0) bytes += n
                    return n
                }
                override fun close() {
                    try { super.close() } finally { conn.disconnect() }
                }
            }
        } catch (e:Exception) {
            conn.disconnect()
            throw e
        }
    }

    private fun resolve(base:URI, value:String):URI {
        require(value.length in 1..2048)
        val uri = base.resolve(value)
        require(uri.scheme == "https" && uri.host != null && uri.host.equals(base.host,true) &&
            uri.port in listOf(-1,443) && uri.rawUserInfo == null && uri.rawFragment == null &&
            uri.rawQuery == null && uri.rawPath.startsWith("/"))
        return uri
    }

    private fun parse(base:URI, bytes:ByteArray):Index {
        val lines = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF").lineSequence().iterator()
        require(lines.next().trim() == "#EXTM3U")
        var next = 0L
        var gap = false
        var end = false
        var poll = 2500L
        var segment = false
        var variant = false
        var bandwidth = 0
        val variants = mutableListOf<Pair<Int,URI>>()
        val segments = mutableListOf<Segment>()
        for (raw in lines) {
            val line = raw.trim()
            require(line.length <= 4096)
            when (line.substringBefore(':')) {
                "#EXT-X-MAP","#EXT-X-BYTERANGE","#EXT-X-I-FRAMES-ONLY","#EXT-X-SESSION-KEY",
                "#EXT-X-KEY","#EXT-X-DEFINE" -> throw IllegalArgumentException("Unsupported HLS")
                "#EXT-X-MEDIA-SEQUENCE" -> {
                    require(segments.isEmpty())
                    next = line.substringAfter(':').toLong()
                    require(next in 0..Long.MAX_VALUE-2048)
                }
                "#EXT-X-TARGETDURATION" -> poll = line.substringAfter(':').toLong().coerceIn(2,20)*500L
                "#EXT-X-GAP" -> gap = true
                "#EXT-X-ENDLIST" -> end = true
                "#EXTINF" -> {
                    require(!segment && !variant)
                    segment = true
                }
                "#EXT-X-STREAM-INF" -> {
                    require(!segment && !variant)
                    variant = true
                    val attrs = line.substringAfter(':')
                    bandwidth = if (attrs.contains("AUDIO=")) 0
                        else bitrate.find(attrs)?.groupValues?.get(1)?.toIntOrNull() ?: 0
                }
                else -> if (line.isNotEmpty() && !line.startsWith("#")) {
                    if (variant) {
                        require(variants.size < 64)
                        if (bandwidth > 0) {
                            val path = runCatching { resolve(base,line) }.getOrNull()
                            if (path != null) variants.add(bandwidth to path)
                        }
                        variant = false
                    } else {
                        require(segment && segments.size < 2048)
                        segments.add(Segment(next++,resolve(base,line),gap))
                        gap = false
                        segment = false
                    }
                }
            }
        }
        require(!segment && !variant && (segments.isEmpty() != variants.isEmpty()))
        val best = variants.filter { it.first <= 2_500_000 }.maxByOrNull { it.first }
            ?: variants.minByOrNull { it.first }
        return Index(best?.second,segments,poll,end)
    }

    internal fun capture(url:String, output:OutputStream, stop:()->Boolean, progress:(Long)->Unit,
                         open:(URI)->InputStream, sleep:(Long)->Unit):Long {
        val root = URI.create(url)
        require(host.matches(root.host?.lowercase().orEmpty()) && root.host.substringAfterLast('.').lowercase()
            !in setOf("localhost","local","internal","lan","home","arpa","onion","invalid"))
        var playlist = resolve(root,url)
        require(playlist.path.endsWith(".m3u8",true))
        val block = ByteArray(PACKET * 128)
        var total = 0L
        var pending = 0L
        var last:Long? = null
        var depth = 0
        var idle = 0
        fun pause(ms:Long) {
            var left = ms
            while (left > 0 && !stop()) {
                sleep(minOf(left,200L))
                left -= 200L
            }
        }
        fun transfer(uri:URI, media:Boolean):ByteArray? {
            val before = total
            for (attempt in 0..2) {
                if (stop()) return null
                try {
                    val bytes = if (media) null else ByteArrayOutputStream()
                    open(uri).use { input ->
                        var used = 0
                        var carry = 0
                        while (!stop()) {
                            val n = input.read(block,carry,block.size-carry)
                            if (n < 0) {
                                if (carry != 0 || used == 0) throw IOException("Truncated HLS data")
                                break
                            }
                            if (n == 0) throw IOException("HLS read stalled")
                            used += n
                            require(used <= if (media) MAX_SEGMENT else MAX_PLAYLIST)
                            if (bytes != null) {
                                bytes.write(block,0,n)
                                continue
                            }
                            val length = carry+n
                            val full = length-length%PACKET
                            for (i in 0 until full step PACKET) require(block[i] == 0x47.toByte())
                            if (full > 0) {
                                // An output failure might have written a prefix. Never replay that segment.
                                pending = total + full
                                output.write(block,0,full)
                                total = pending
                                if (total/262144 != (total-full)/262144) progress(total)
                            }
                            carry = length-full
                            if (carry > 0) block.copyInto(block,0,full,length)
                        }
                    }
                    if (media && total > before) {
                        output.flush()
                        progress(total)
                    }
                    return bytes?.toByteArray()
                } catch (e:IOException) {
                    if (pending != before || attempt == 2) throw e
                    pause(400L shl attempt)
                }
            }
            return null
        }
        while (!stop()) {
            val bytes = transfer(playlist,false) ?: break
            if (stop()) break
            val index = parse(playlist,bytes)
            if (index.variant != null) {
                require(++depth <= 2 && last == null)
                playlist = index.variant
                continue
            }
            val previous = last
            val first = previous?.plus(1) ?: index.segments.last().number
            for (item in index.segments) {
                if (item.number < first) continue
                if (stop()) return total
                if (item.gap || item.number != (last?.plus(1) ?: first)) throw IOException("HLS timeline gap")
                transfer(item.url,true)
                last = item.number
            }
            if (index.end) break
            idle = if (previous == last) idle+1 else 0
            if (idle >= 8) throw IOException("HLS feed stalled")
            pause(index.poll)
        }
        return total
    }
}
