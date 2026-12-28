package ir.kashi.live

import org.junit.Assert.*
import org.junit.Test
import java.nio.charset.MalformedInputException

class LocalCaptionsTest {
    private fun parse(value: String) = LocalCaptions.parse(value.byteInputStream())
    private val timing = "00:00:01,100 --> 00:00:02,500"
    private val one = "1\n$timing\nسلام"

    @Test fun persianAndEnglishAcrossBoundariesAndSeeks() {
        val source = "\uFEFF$one\n<i>Second line</i>\n\n2\n00:00:02,500 --> 00:00:03,000\nآخر"
        val file = parse(source.replace("\n", "\r\n"))
        assertNull(file.textAt(-1))
        assertNull(file.textAt(1099))
        assertEquals("سلام\nSecond line", file.textAt(1100))
        assertEquals("آخر", file.textAt(2500))
        assertNull(file.textAt(3000))
        assertEquals("سلام\nSecond line", file.textAt(2499))
    }

    @Test fun webVttBlocksSettingsAndEscapes() {
        val file = parse("""
            WEBVTT sample
            Language: fa

            NOTE do not show
            00:00.000 --> 00:08.000
            ignored

            STYLE
            ::cue { color: red }

            scene-10
            01:02.010 --> 01:05.200 align:start line:30%
            <v Narrator><c.blue>با هم</c></v> &amp; &lt;hello&gt;

            00:02:00.001 --> 00:02:01.500
            <00:02:00.100>بعدی
        """.trimIndent())
        assertNull(file.textAt(2000))
        assertEquals("با هم & <hello>",file.textAt(62010))
        assertNull(file.textAt(65200))
        assertEquals("بعدی",file.textAt(120001))
    }

    @Test fun independentOverlappingCuesMayArriveOutOfOrder() {
        val file = parse("00:02.000 --> 00:02.300\nshort\n\n$one\n\n00:02.300 --> 00:02.400\nlater")
        assertEquals("سلام\nshort",file.textAt(2100))
        assertEquals("سلام\nlater",file.textAt(2300))
        assertEquals("سلام",file.textAt(2400))
        assertNull(file.textAt(2500))
    }

    @Test fun invalidBlocksDoNotAffectLaterEntries() {
        val file = parse("junk\n\n00:02.000 --> 00:01.000\nbad\n\n00:00.000 --> 00:60.000\nbad\n\n$one")
        assertNull(file.textAt(10))
        assertEquals("سلام",file.textAt(1250))
    }

    @Test fun enforceFileAndCueLimits() {
        for (value in listOf("", "WEBVTT\n\n", "$one\u0000", one+"a".repeat(513),
                "a".repeat(2049)+"\n\n$one", "$one\n\n".repeat(5),
                "$one\n\n".repeat(5001), "$one\n\n" + (" ".repeat(1023)+"\n").repeat(1024))) {
            assertThrows(IllegalArgumentException::class.java) { parse(value) }
        }
        assertThrows(MalformedInputException::class.java) {
            LocalCaptions.parse((one.toByteArray()+0xFF.toByte()).inputStream())
        }
    }
}
