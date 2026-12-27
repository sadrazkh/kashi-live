package ir.kashi.live

import android.content.Context
import android.os.SystemClock
import java.io.InputStream
import java.net.InetAddress
import java.net.URI
import java.net.URL
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

/** User-selected public XMLTV supplements. All file and network work runs off main. */
internal object ExtraGuide {
    private val lock = Any()
    private val hostPattern = Regex("""(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}""")
    private val pathPattern = Regex("""/[a-zA-Z0-9_./~-]+\.(?:xml|xmltv)(?:\.gz)?""", RegexOption.IGNORE_CASE)
    private val sensitive = Regex("""token|password|secret|signature|auth|[a-z0-9]{64,}""", RegexOption.IGNORE_CASE)
    private val blocked = setOf("localhost","local","internal","lan","home","onion","arpa","invalid","test")
    private fun prefs(context:Context) = context.getSharedPreferences("supplemental-guides",0)
    private fun canonical(link:String):String {
        require(link.length in 12..768)
        val uri = URI(link)
        val host = requireNotNull(uri.host).lowercase(Locale.ROOT)
        require(uri.scheme.equals("https",true) && host.length <= 253 && hostPattern.matches(host))
        require(host.substringAfterLast('.') !in blocked && uri.port in setOf(-1,443))
        require(uri.rawUserInfo == null && uri.rawQuery == null && uri.rawFragment == null)
        val path = uri.rawPath
        require(pathPattern.matches(path) && !sensitive.containsMatchIn(path))
        require(path.substring(1).split('/').none { it == "." || it == ".." || it.isEmpty() })
        return "https://$host$path"
    }

    internal fun parse(value:String):List<String> {
        require(value.length <= 2400)
        return value.trim().split(Regex("""\s+""")).filter(String::isNotBlank).map(::canonical)
            .distinct().also { require(it.size <= 3) }
    }

    fun urls(context:Context):String = prefs(context).getString("list","").orEmpty()

    fun set(context:Context, urls:String):Boolean = synchronized(lock) {
        val next = runCatching { parse(urls) }.getOrNull() ?: return false
        val before = parse(this.urls(context))
        val edit = prefs(context).edit().putString("list",next.joinToString(" "))
        for (i in 0..2) if (before.getOrNull(i) != next.getOrNull(i)) {
            Guide(context,"extra$i").clear()
            edit.remove("due$i")
        }
        edit.commit()
    }

    private fun internet(ip:InetAddress):Boolean {
        if (ip.isAnyLocalAddress || ip.isLoopbackAddress || ip.isLinkLocalAddress ||
            ip.isSiteLocalAddress || ip.isMulticastAddress) return false
        val a = ip.address
        val first = a[0].toInt() and 255
        val second = a[1].toInt() and 255
        if (a.size == 16) return first in 32..63
        return first in 1..223 && !(first == 100 && second in 64..127) &&
            !(first == 198 && second in 18..19) && !(first == 192 && second == 0)
    }

    fun update(context:Context,force:Boolean,cancelled:()->Boolean):Int =
        refresh(context,force,cancelled) { url,store ->
            val endpoint = URL(url)
            val addresses = InetAddress.getAllByName(endpoint.host)
            require(addresses.isNotEmpty() && addresses.all(::internet))
            val conn = endpoint.openConnection() as HttpsURLConnection
            try {
                conn.instanceFollowRedirects = false
                conn.useCaches = false
                conn.connectTimeout = 3500
                conn.readTimeout = 4500
                conn.setRequestProperty("Accept-Encoding","identity")
                require(conn.responseCode == 200 && conn.contentLengthLong <= 4*1024*1024)
                conn.inputStream.use(store)
            } finally { conn.disconnect() }
        }

    internal fun refresh(context:Context,force:Boolean,cancelled:()->Boolean,
                         fetch:(String,(InputStream)->Int)->Int):Int {
        val configured = urls(context)
        val links = parse(configured)
        var total = 0
        val prefs = prefs(context)
        for ((i,url) in links.withIndex()) {
            if (cancelled() || configured != urls(context)) break
            val now = System.currentTimeMillis()
            val db = Guide(context,"extra$i")
            val wait = prefs.getLong("due$i",0)-now
            if (!force && wait in 1..6*HOUR_MS && (db.installed() || wait <= HOUR_MS)) continue
            val deadline = SystemClock.elapsedRealtime() + 15_000
            fun stop() = cancelled() || SystemClock.elapsedRealtime() >= deadline ||
                configured != urls(context)
            val count = runCatching {
                fetch(url) { input ->
                    check(!stop())
                    db.replace(input,now,::stop)
                }
            }.getOrDefault(0)
            synchronized(lock) {
                if (parse(urls(context)).getOrNull(i) != url) {
                    db.clear()
                    return total
                }
                if (cancelled()) return total
                prefs.edit().putLong("due$i",now+if(count>0) 6*HOUR_MS else HOUR_MS).apply()
                total += count
            }
        }
        return total
    }
}
