package ir.kashi.live

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.URI
import javax.net.ssl.HttpsURLConnection

/** Blocking worker for authorized, clear HLS. The caller owns the destination and scheduling. */
internal object HlsRecorder {
    private const val PACKET = 188
    private const val MAX_PLAYLIST = 256 * 1024
    private const val MAX_SEGMENT = 32 * 1024 * 1024
    private const val DEFAULT_RATE = 2_500_000
    private val host = Regex("""(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}""")
    private val query = Regex("""(?:v|version|quality|resolution|lang|language|format|bitrate|bw|type|start|end|t|ts|_HLS_msn|_HLS_part|_HLS_skip)=[a-zA-Z0-9_.~-]{1,24}""")
    private val routing=Regex("""(?:city|isp)=[A-Za-z0-9_-]{1,24}""")
    private val local = setOf("localhost","local","internal","lan","home","arpa","onion","invalid","test")
    private val providers = listOf("telewebion.ir","telewebion.com","wns.live","persiana.live",
        "avatv.live","bbci.co.uk","akamaized.net","edgenextcdn.net","b-cdn.net","cloudfront.net")
    private val bitrate = Regex("""(?:^|,)BANDWIDTH=(\d+)(?:,|$)""")
    private val mapUri = Regex("URI=\"([^\"]+)\"")
    private data class Segment(val number:Long, val url:URI, val gap:Boolean, val boundary:Boolean,
                               val init:URI?, val duration:Long)
    private data class Index(val variant:URI?, val segments:List<Segment>, val poll:Long, val end:Boolean)

    internal fun accepts(url:String):Boolean = runCatching {
        val uri = URI.create(url)
        resolve(uri,url).path.endsWith(".m3u8",true)
    }.getOrDefault(false)

    fun record(url:String, output:OutputStream, stop:()->Boolean, progress:(Long)->Unit):Long =
        capture(url,output,stop,progress,::request,{ Thread.sleep(it) })

    fun recordWith(url:String, output:OutputStream, stop:()->Boolean, progress:(Long)->Unit,
                   maxBitrate:Int, onFormat:(Boolean)->Unit, onGap:()->Unit,
                   onSegment:((Long)->Unit)?=null):Long =
        capture(url,output,stop,progress,::request,{ Thread.sleep(it) },
            maxBitrate,onFormat,onGap,onSegment)

    // Check the complete address set before every new connection, including redirections.
    private fun publicAddress(ip:InetAddress):Boolean {
        if (ip.isAnyLocalAddress || ip.isLoopbackAddress || ip.isLinkLocalAddress ||
            ip.isSiteLocalAddress || ip.isMulticastAddress) return false
        val a = ip.address
        val first = a[0].toInt() and 255
        val second = a[1].toInt() and 255
        if (a.size == 16) return first in 32..63
        return first in 1..223 && !(first == 100 && second in 64..127) &&
            !(first == 198 && second in 18..19) && !(first == 192 && second == 0)
    }

    private class Response(val source:URI, val conn:HttpsURLConnection, val length:Long) :
        FilterInputStream(conn.inputStream) {
        private var bytes = 0L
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

    private fun request(uri:URI):InputStream {
        var target = uri
        for (hop in 0..3) {
            val addresses = InetAddress.getAllByName(target.host)
            require(addresses.isNotEmpty() && addresses.all(::publicAddress))
            val conn = target.toURL().openConnection() as HttpsURLConnection
            try {
                conn.instanceFollowRedirects = false
                conn.useCaches = false
                conn.connectTimeout = 4000
                conn.readTimeout = 4500
                conn.setRequestProperty("Accept-Encoding","identity")
                val status = conn.responseCode
                if (status in listOf(301,302,303,307,308)) {
                    require(hop<3)
                    target = resolve(target,requireNotNull(conn.getHeaderField("Location")))
                    conn.disconnect()
                    continue
                }
                if (status in 500..599 || status == 408 || status == 404 || status == 410)
                    throw IOException("Temporary or expired HLS item")
                require(status == 200)
                val length = conn.contentLengthLong
                require(length <= MAX_SEGMENT)
                return Response(target,conn,length)
            } catch (e:Exception) {
                conn.disconnect()
                throw e
            }
        }
        throw IOException("Too many redirects")
    }

    internal fun resolve(base:URI, value:String):URI {
        require(value.length in 1..2048)
        val uri = base.resolve(value)
        val target = requireNotNull(uri.host).lowercase()
        require(uri.scheme == "https" && target.length<=253 && host.matches(target) &&
            target.substringAfterLast('.') !in local && uri.port in listOf(-1,443) &&
            uri.rawUserInfo == null && uri.rawFragment == null && uri.rawPath.startsWith("/"))
        require(target.equals(base.host,true) || providers.any { target.endsWith(".$it") || target == it })
        uri.rawQuery?.let { args ->
            require(args.length<=256 && args.split('&').all {
                query.matches(it) || target.endsWith(".telewebion.ir") && routing.matches(it)
            })
        }
        return uri
    }

    private fun parse(base:URI, bytes:ByteArray, maxBitrate:Int):Index {
        val text = bytes.toString(Charsets.UTF_8).removePrefix("\uFEFF")
        // Long regional DVR manifests can list an hour of old segments. Only resolve the live tail.
        val large = text.length>160000
        val skip=if (large) (text.lineSequence().count { it.startsWith("#EXTINF:") }-48).coerceAtLeast(0) else 0
        var entries=0
        val lines = text.lineSequence().iterator()
        require(lines.next().trim() == "#EXTM3U")
        var next = 0L
        var gap = false
        var boundary = false
        var end = false
        var poll = 2500L
        var duration = 0L
        var variant = false
        var bandwidth = 0
        var init:URI? = null
        val variants = mutableListOf<Pair<Int,URI>>()
        val segments = mutableListOf<Segment>()
        for (raw in lines) {
            val line = raw.trim()
            require(line.length <= 4096)
            if (line.startsWith("EXT-X-VERSION:") && line.substringAfter(':').toIntOrNull()!=null) continue
            when (line.substringBefore(':')) {
                "#EXT-X-BYTERANGE","#EXT-X-I-FRAMES-ONLY","#EXT-X-SESSION-KEY",
                "#EXT-X-KEY","#EXT-X-DEFINE","#EXT-X-SKIP" -> throw IllegalArgumentException("Unsupported HLS")
                "#EXT-X-MAP" -> {
                    val attrs = requireNotNull(mapUri.matchEntire(line.substringAfter(':')))
                    init = resolve(base,attrs.groupValues[1])
                }
                "#EXT-X-MEDIA-SEQUENCE" -> {
                    require(segments.isEmpty())
                    next = line.substringAfter(':').toLong()
                    require(next in 0..Long.MAX_VALUE-2048)
                }
                "#EXT-X-TARGETDURATION" -> poll = line.substringAfter(':').toLong().coerceIn(2,20)*500L
                "#EXT-X-GAP" -> gap = true
                "#EXT-X-DISCONTINUITY" -> boundary = true
                "#EXT-X-ENDLIST" -> end = true
                "#EXTINF" -> {
                    require(duration==0L && !variant)
                    val seconds = line.substringAfter(':').substringBefore(',').trim().toDouble()
                    require(seconds in 0.001..3600.0)
                    duration = (seconds*1000.0+0.5).toLong()
                }
                "#EXT-X-STREAM-INF" -> {
                    require(duration==0L && !variant)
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
                        require(duration>0 && entries < 2048)
                        if (++entries>skip) segments.add(Segment(next,resolve(base,line),gap,boundary,init,duration))
                        next++
                        gap = false
                        boundary = false
                        duration = 0
                    }
                }
            }
        }
        require(duration==0L && !variant && (segments.isEmpty() != variants.isEmpty()))
        val budget = if (maxBitrate>0) maxBitrate else DEFAULT_RATE
        val best = variants.filter { it.first <= budget }.maxByOrNull { it.first }
            ?: variants.minByOrNull { it.first }
        return Index(best?.second,segments,if(large) maxOf(3500L,poll) else poll,end)
    }

    // Retain the strict API for callers unable to handle timeline breaks.
    internal fun capture(url:String, output:OutputStream, stop:()->Boolean, progress:(Long)->Unit,
                         open:(URI)->InputStream, sleep:(Long)->Unit):Long =
        capture(url,output,stop,progress,open,sleep,DEFAULT_RATE,{},null,null)

    internal fun capture(url:String, output:OutputStream, stop:()->Boolean, progress:(Long)->Unit,
                         open:(URI)->InputStream, sleep:(Long)->Unit, maxBitrate:Int,
                         onFormat:(Boolean)->Unit, onGap:(()->Unit)?, onSegment:((Long)->Unit)?):Long {
        require(accepts(url))
        var playlist = URI.create(url)
        var base = playlist
        val block = ByteArray(PACKET * 128)
        var total = 0L
        var last:Long? = null
        var depth = 0
        var idle = 0
        var init:URI? = null
        var gapPending = false
        var missing = 0L
        var writing = false
        fun pause(ms:Long) {
            var left = ms
            while (left > 0 && !stop()) {
                sleep(minOf(left,200L))
                left -= 200L
            }
        }
        fun write(bytes:ByteArray, length:Int) {
            writing = true
            output.write(bytes,0,length)
            val before = total
            total += length
            if (total/262144 != before/262144) progress(total)
        }
        fun readPlaylist(input:InputStream):ByteArray {
            val bytes = ByteArrayOutputStream()
            while (!stop()) {
                val n = input.read(block,0,block.size)
                if (n<0) break
                if (n==0) throw IOException("Stalled playlist")
                val limit=if(base.host.endsWith(".telewebion.ir")) 512*1024 else MAX_PLAYLIST
                require(bytes.size()+n<=limit)
                bytes.write(block,0,n)
            }
            if (bytes.size()==0 && !stop()) throw EOFException()
            return bytes.toByteArray()
        }
        fun transport(input:InputStream):Boolean {
            var used = 0
            var carry = 0
            while (!stop()) {
                val n = input.read(block,carry,block.size-carry)
                if (n < 0) {
                    if (carry != 0 || used == 0) throw EOFException()
                    return true
                }
                if (n == 0) throw IOException("HLS read stalled")
                used += n
                require(used<=MAX_SEGMENT)
                val length = carry+n
                val full = length-length%PACKET
                for (i in 0 until full step PACKET) {
                    require(block[i] == 0x47.toByte() && (block[i+3].toInt() and 0xc0)==0)
                }
                if (full>0) write(block,full)
                carry = length-full
                if (carry > 0) block.copyInto(block,0,full,length)
            }
            return false
        }
        fun transfer(uri:URI, duration:Long?):ByteArray? {
            writing = false
            val attempts = if (duration==null && last!=null && onGap!=null) 4 else 2
            for (attempt in 0..attempts) {
                if (stop()) return null
                try {
                    open(uri).use { input ->
                        if (duration==null) {
                            base = (input as? Response)?.source ?: uri
                            return readPlaylist(input)
                        }
                        val complete = if (init==null) transport(input)
                            else Fragmented.copy(input,duration==0L,block,stop,::write)
                        if (writing) {
                            output.flush()
                            progress(total)
                            if (complete) onSegment?.invoke(duration)
                        }
                    }
                    return null
                } catch (e:IOException) {
                    if (writing || attempt == attempts) throw e
                    pause(400L shl attempt)
                }
            }
            return null
        }
        while (!stop()) {
            val bytes = transfer(playlist,null) ?: break
            if (stop()) break
            val index = parse(base,bytes,maxBitrate)
            if (index.variant != null) {
                require(++depth <= 2 && last == null)
                playlist = index.variant
                continue
            }
            val previous = last
            val first = previous?.plus(1) ?: index.segments.last().number
            for (item in index.segments) {
                if (item.number < first || item.number < missing) continue
                if (stop()) return total
                if (item.gap || item.number != (last?.plus(1) ?: first) || (item.boundary && last!=null)) {
                    if (last==null || onGap==null) throw IOException("HLS timeline gap")
                    gapPending = true
                    if (item.gap) continue
                }
                if (last==null) {
                    init = item.init
                    onFormat(init!=null)
                    item.init?.let { transfer(it,0) }
                } else require(item.init==init)
                if (gapPending) {
                    onGap?.invoke()
                    gapPending=false
                }
                try {
                    transfer(item.url,item.duration)
                } catch (e:IOException) {
                    // An expired segment may disappear before we can fetch it. Never retry output writes.
                    if (writing || last==null || onGap==null) throw e
                    gapPending=true
                    missing=item.number+1
                    break
                }
                last = item.number
            }
            if (index.end) {
                if (gapPending) throw IOException("Unfinished HLS window")
                break
            }
            idle = if (previous == last) idle+1 else 0
            if (idle >= 8) throw IOException("HLS feed stalled")
            pause(index.poll)
        }
        return total
    }

    /** Check bounded MP4 metadata before streaming mdat. One initialization section per file. */
    private object Fragmented {
        private const val META = 256 * 1024
        private val protected = listOf("pssh","encv","enca","sinf","tenc","senc","saiz","saio")
        fun copy(input:InputStream, init:Boolean, block:ByteArray, stop:()->Boolean,
                 write:(ByteArray,Int)->Unit):Boolean {
            val header = ByteArray(8)
            var total = 0
            var movie = false
            var data = false
            var waiting = false
            val meta = ByteArrayOutputStream()
            fun readExact(bytes:ByteArray, length:Int, eof:Boolean=false):Boolean {
                var offset = 0
                while (offset<length) {
                    if (stop()) return false
                    val n = input.read(bytes,offset,length-offset)
                    if (n<0 && offset==0 && eof) return false
                    if (n<=0) throw EOFException()
                    offset += n
                }
                return true
            }
            while (readExact(header,8,true)) {
                var size = 0
                for (i in 0..3) size = size*256 + (header[i].toInt() and 255)
                require(size in 8..(MAX_SEGMENT-total))
                total += size
                val tag = String(header,4,4,Charsets.US_ASCII)
                var remaining = size-8
                if (tag=="mdat") {
                    require(!init && waiting && remaining>0)
                    write(header,8)
                    waiting=false
                    data=true
                    while (remaining>0) {
                        val n = minOf(block.size,remaining)
                        if (!readExact(block,n)) return false
                        write(block,n)
                        remaining-=n
                    }
                    continue
                }
                require(!waiting && meta.size()+size<=META)
                meta.write(header)
                while (remaining>0) {
                    val n = minOf(block.size,remaining)
                    if (!readExact(block,n)) return false
                    meta.write(block,0,n)
                    remaining-=n
                }
                when (tag) {
                    "ftyp" -> require(init && total==size)
                    "moov" -> {
                        require(init && !movie)
                        movie=true
                    }
                    "moof" -> {
                        require(!init)
                        val bytes = meta.toByteArray()
                        checkClear(bytes,"traf")
                        write(bytes,bytes.size)
                        meta.reset()
                        waiting=true
                    }
                    "sidx","styp","emsg","prft" -> require(!init)
                    "free","skip" -> Unit
                    else -> throw IllegalArgumentException("Unsupported MP4 box")
                }
            }
            if (stop()) return false
            if (init) {
                require(movie)
                val bytes = meta.toByteArray()
                checkClear(bytes,"mvex")
                write(bytes,bytes.size)
            } else require(data && !waiting && meta.size()==0)
            return true
        }
        private fun checkClear(bytes:ByteArray, required:String) {
            val text = String(bytes,Charsets.ISO_8859_1)
            require(required in text && protected.none { it in text })
        }
    }
}
