package ir.kashi.live

import java.net.InetAddress
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** Shared destination checks for HLS recording and personal XMLTV feeds. */
object Names {
    /** Enable only when the host routes these connections through a proxy that resolves and filters destinations. */
    @Volatile var elsewhere: () -> Boolean = { false }

    private val domain = Regex("""(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}""")
    private val blocked = setOf("localhost","local","internal","lan","home","onion","arpa","invalid","test")

    internal fun validHost(host:String):Boolean =
        host.length <= 253 && domain.matches(host) && host.substringAfterLast('.') !in blocked

    internal fun open(url:URL, lookup:(String)->Array<InetAddress> = InetAddress::getAllByName):HttpsURLConnection {
        val host = url.host.lowercase(java.util.Locale.ROOT)
        require(validHost(host))
        if (!elsewhere()) {
            val addresses = lookup(host)
            require(addresses.isNotEmpty() && addresses.all(::publicAddress))
        }
        return url.openConnection() as HttpsURLConnection
    }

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
}
