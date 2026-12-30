package ir.kashi.live

import android.content.Context
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.net.ssl.HttpsURLConnection

/** Optional additive updates from the same publisher as the Persian station supplement. */
internal class ReviewedLinks(context:Context) {
    private val file = File(context.noBackupFilesDir,"reviewed-links-v1.json")
    private val previous = File(context.noBackupFilesDir,"reviewed-links-previous.json")
    private val checks = context.getSharedPreferences("stream-check",0)
    private val cached by lazy {
        readLocal(file) ?: readLocal(previous) ?: emptyMap()
    }

    private fun readLocal(path: File) = runCatching {
        require(path.length() in 1..LIMIT.toLong())
        parse(path.readBytes())
    }.getOrNull()

    private fun replace(path:File, bytes:ByteArray) {
        val tmp = File.createTempFile("reviewed-",".tmp",path.parentFile)
        try {
            tmp.writeBytes(bytes)
            Files.move(tmp.toPath(),path.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING)
        } finally { tmp.delete() }
    }

    fun keys() = cached.keys.toSet()

    fun append(id:String, sources:List<Source>):List<Source> {
        if (sources.isEmpty() || sources.size >= 5) return sources
        val urls = cached[id] ?: return sources
        val base = sources.first()
        if (base.lang != "fas" || sources.any { it.lang != base.lang || it.feed != base.feed }) return sources
        val added = urls.filter { url -> sources.none { it.url == url } }.take(5-sources.size)
        if (added.isEmpty()) return sources
        return sources + added.map { base.copy(url=it,quality="") }
    }

    fun reset() {
        Files.deleteIfExists(previous.toPath())
        Files.deleteIfExists(file.toPath())
        checks.edit().putLong("reviewed",System.currentTimeMillis()+24*HOUR_MS).apply()
    }

    fun update(force:Boolean, stop:()->Boolean):Boolean {
        val now = System.currentTimeMillis()
        if (stop() || !force && checks.getLong("reviewed",0)-now in 1L..24*HOUR_MS) return false
        checks.edit().putLong("reviewed",now+HOUR_MS).apply()
        val conn = URL(FEED).openConnection() as HttpsURLConnection
        try {
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 4000
            conn.readTimeout = 4000
            conn.useCaches = false
            require(conn.responseCode == 200 && conn.contentLengthLong <= LIMIT)
            val changed = conn.inputStream.use { install(it,stop) }
            if (!stop()) checks.edit().putLong("reviewed",now+24*HOUR_MS).apply()
            return changed
        } finally { conn.disconnect() }
    }

    internal fun install(input:InputStream,stop:()->Boolean):Boolean {
        val buffer = ByteArray(2048)
        val output = ByteArrayOutputStream()
        while (true) {
            check(!stop())
            val n = input.read(buffer)
            if (n < 0) break
            require(n > 0 && output.size()+n <= LIMIT)
            output.write(buffer,0,n)
        }
        val bytes = output.toByteArray()
        val rows = parse(bytes)
        val active=readLocal(file)
        if (rows == active) return false
        if (active!=null) replace(previous,file.readBytes())
        check(!stop())
        replace(file,bytes)
        return true
    }

    private fun parse(bytes:ByteArray):Map<String,List<String>> {
        val rows = JSONArray(bytes.decodeToString(throwOnInvalidSequence=true))
        require(rows.length() in 1..160)
        val urls = hashSetOf<String>()
        val values = linkedMapOf<String,MutableList<String>>()
        for (index in 0 until rows.length()) {
            val row = rows.getJSONObject(index)
            val id = row.getString("id")
            val url = row.getString("url")
            require(row.length()==2 && ID.matches(id) && urls.add(url))
            require(PATH.matches(url) || MIRROR.matches(url))
            val links = values.getOrPut(id) { arrayListOf() }
            require(links.size < 4)
            links.add(url)
        }
        return values
    }

    private companion object {
        const val FEED = "https://raw.githubusercontent.com/sadrazkh/kashi-live/lineup-v1/links.json"
        const val LIMIT = 32768
        val ID = Regex("[A-Za-z0-9+_-]{1,64}[.][a-z]{2}")
        val MIRROR = Regex("""https://cp1[23]\.adabmedia\.com/hls/[A-Za-z0-9_-]{1,36}/stream\.m3u8""")
        val PATH = Regex("""https://(ib\.abntv\.live/hls/[a-z0-9_-]{1,48}|([a-z0-9-]{1,40}\.(wns|persiana)\.live|hls\.irantv\.live)/hls/stream|5ad386ff92705\.streamlock\.net/live_transcodermh/ngrp:mohabat\.stream_all/playlist)\.m3u8""")
    }
}
