package ir.kashi.live

import android.content.Context
import android.os.SystemClock
import java.net.URI
import java.net.URL

/** One opt-in public list. Keep the address and its rows in the same private snapshot. */
internal object OnlineList {
    private val path=Regex("""/[A-Za-z0-9_./~-]+[.]m3u8?""",RegexOption.IGNORE_CASE)
    private val sensitive=Regex("token|secret|auth|password|signature|[a-z0-9]{64,}",RegexOption.IGNORE_CASE)
    fun canonical(text:String):String {
        val uri=URI(text.trim())
        val host=requireNotNull(uri.host).lowercase(java.util.Locale.ROOT)
        require(text.length<=768 && uri.scheme.equals("https",true) && Names.validHost(host))
        require(uri.rawQuery==null && uri.rawFragment==null && uri.rawUserInfo==null && uri.port in setOf(-1,443))
        require(path.matches(uri.rawPath) && !sensitive.containsMatchIn(uri.rawPath))
        require(uri.rawPath.drop(1).split('/').none { it.isEmpty() || it=="." || it==".." })
        return "https://$host"+uri.rawPath
    }
    fun refresh(app:Context,address:String?,cancel:()->Boolean):Int {
        val prefs=app.getSharedPreferences("online-list",0)
        val now=System.currentTimeMillis()
        if(address==null && prefs.getLong("due",0)-now in 1..6*HOUR_MS) return 0
        val store=Playlist(app)
        val previous=store.online()
        val raw=address ?: previous.ifEmpty { return 0 }
        if(raw.isBlank()) return store.importOnline("".byteInputStream(),"",previous,cancel)
        val url=canonical(raw)
        val deadline=SystemClock.elapsedRealtime()+20000
        fun stop()=cancel() || SystemClock.elapsedRealtime()>deadline
        val tmp=java.io.File.createTempFile("live-list-", ".tmp",app.cacheDir)
        try {
            val conn=Names.open(URL(url))
            try {
                conn.instanceFollowRedirects=false
                conn.connectTimeout=4000
                conn.readTimeout=6000
                conn.useCaches=false
                conn.setRequestProperty("Accept-Encoding","identity")
                require(conn.responseCode==200 && conn.contentLengthLong<=4194304)
                tmp.outputStream().use { out ->
                    LimitedInput(conn.inputStream,{check(!stop())},mib=4).use { it.copyTo(out) }
                }
            } finally { conn.disconnect() }
            val count=tmp.inputStream().use { store.importOnline(it,url,previous,::stop) }
            prefs.edit().putLong("due",now+6*HOUR_MS).apply()
            return count
        } catch(e:Exception) {
            if(!cancel()) prefs.edit().putLong("due",now+HOUR_MS).apply()
            throw e
        } finally { tmp.delete() }
    }
}
