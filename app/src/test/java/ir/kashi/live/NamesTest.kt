package ir.kashi.live

import java.net.InetAddress
import java.net.URL
import java.net.URLConnection
import java.net.URLStreamHandler
import java.net.UnknownHostException
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class NamesTest {
    private val previous = Names.elsewhere
    private val local = InetAddress.getByAddress(byteArrayOf(10,0,0,1))
    private val externalIp = InetAddress.getByAddress(byteArrayOf(8,8,8,8))

    // Observe entry into the URL handler without using the network or an actual proxy.
    private class OpenAttempt : RuntimeException()
    private fun endpoint(host:String) = URL(null,"https://$host/guide.xml",object:URLStreamHandler() {
        override fun openConnection(url:URL):URLConnection = throw OpenAttempt()
    })

    @After fun resetHook() { Names.elsewhere = previous }

    @Test fun defaultRejectsPrivateEmptyOrMixedAnswers() {
        assertFalse(Names.elsewhere())
        val address = endpoint("guide.example.org")
        for (answers in listOf(arrayOf(local),emptyArray(),arrayOf(externalIp,local))) {
            assertThrows(IllegalArgumentException::class.java) { Names.open(address) { answers } }
        }
        assertThrows(OpenAttempt::class.java) { Names.open(address) { arrayOf(externalIp) } }
    }

    @Test fun remoteResolutionDoesNotAskTheDeviceAndIsCheckedOnEachRequest() {
        val url = endpoint("unresolved.example.org")
        var proxied = true
        Names.elsewhere = { proxied }
        var calls = 0
        val unresolved:(String)->Array<InetAddress> = { calls++; throw UnknownHostException(it) }
        assertThrows(OpenAttempt::class.java) { Names.open(url,unresolved) }
        assertEquals(0,calls)
        proxied = false
        assertThrows(UnknownHostException::class.java) { Names.open(url,unresolved) }
        assertEquals(1,calls)
    }

    @Test fun literalsAndLocalNamesNeverReachLookupOrConnection() {
        for (remote in listOf(false,true)) {
            Names.elsewhere = { remote }
            for (host in listOf("127.0.0.1","192.168.1.1","[::1]","localhost","router.local","box.lan")) {
                assertThrows(IllegalArgumentException::class.java) {
                    Names.open(endpoint(host)) { error("No lookup expected") }
                }
                assertFalse(HlsRecorder.accepts("https://$host/live.m3u8"))
                assertThrows(IllegalArgumentException::class.java) {
                    ExtraGuide.parse("https://$host/list.xml")
                }
            }
        }
    }
}
