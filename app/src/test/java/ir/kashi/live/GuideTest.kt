package ir.kashi.live

import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InterruptedIOException
import java.time.Instant
import java.util.zip.GZIPOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class GuideTest {
    private val guide by lazy { Guide(RuntimeEnvironment.getApplication()) }
    private val now = Instant.parse("2026-06-07T08:15:00Z").toEpochMilli()
    private val id = "IRIB1.ir"
    private val sample = """
        <tv>
          <channel id="external"><display-name>BBC-Persian</display-name></channel>
          <channel id="duplicate"><display-name>ABC News</display-name></channel>
          <programme channel="$id" start="202606071200 +0330" stop="202606071300 +0330">
            <title>Next</title>
          </programme>
          <programme channel="$id" start="20260607080000 +0000" stop="20260607083000 +0000">
            <title>News</title><title lang="fa">خبر &amp; ورزش</title>
          </programme>
          <programme channel="external" start="20260607030000 -0500" stop="20260607040000 -0500">
            <title><![CDATA[News]]></title>
          </programme>
          <programme channel="duplicate" start="20260607080000" stop="20260607090000"><title>Ambiguous</title></programme>
          <programme channel="$id" start="20260607070000" stop="20260607080000"><title>Expired</title></programme>
          <programme channel="$id" start="20260607081000" stop="20260607080000"><title>Reverse</title></programme>
          <programme channel="$id" start="20260617080000" stop="20260617090000"><title>Distant</title></programme>
          <programme channel="$id" start="garbage" stop="20260607090000"><title>Bad</title></programme>
        </tv>
    """.trimIndent()

    @Before fun reset() = guide.clear()

    @Test fun gzipMatchesNamesAndIdsAndSortsByLocalInstant() {
        val bytes = ByteArrayOutputStream()
        GZIPOutputStream(bytes).use { it.write(sample.toByteArray()) }
        assertEquals(3, guide.replace(bytes.toByteArray().inputStream(), now))
        val reader = Guide(RuntimeEnvironment.getApplication())
        assertTrue(reader.installed())
        val result = reader.schedule(id, now)
        assertEquals(listOf("خبر & ورزش", "Next"), result.map { it.title })
        assertTrue(result.first().label(now).startsWith("اکنون"))
        assertEquals("News", reader.schedule("BBCPersian.uk", now).single().title)
        assertEquals("Next", reader.schedule(id, now + 15 * 60_000L).single().title)
        guide.clear()
        assertFalse(reader.installed())
        assertTrue(reader.schedule(id, now).isEmpty())
    }

    @Test fun nextDayFilterAndBilingualTitles() {
        val app=RuntimeEnvironment.getApplication()
        val prefs=app.getSharedPreferences("kashi-live-ui",0)
        try {
            prefs.edit().putString("language","en").apply()
            LiveLanguage.load(app)
            guide.replace(sample.replace("<title>News</title>","<title lang='en'>News</title>").byteInputStream(), now)
            assertEquals("News",guide.schedule(id,now).first().title)
            assertTrue(id in guide.stations(now,now+24*HOUR_MS))
            assertFalse(id in guide.stations(now,now-15*60_000L))
            assertTrue(id in guide.stations(now+HOUR_MS))
            assertFalse(id in guide.stations(now+75*60_000L))
        } finally {
            prefs.edit().clear().apply()
            LiveLanguage.load(app)
        }
    }

    @Test fun badOrCancelledImportsPreserveLastGoodSchedule() {
        assertEquals(3, guide.replace(sample.byteInputStream(), now))
        for (xml in listOf(
            "<tv/>",
            sample.substringBefore("</tv>") + "<bad>",
            "<!DOCTYPE tv [<!ENTITY xx SYSTEM \"file:///missing\">]>" + sample
        )) {
            assertThrows(xml.take(48), Exception::class.java) { guide.replace(xml.byteInputStream(), now) }
            assertEquals(2, guide.schedule(id, now).size)
        }
        assertThrows(InterruptedIOException::class.java) {
            guide.replace(sample.byteInputStream(), now) { true }
        }
        assertEquals(2, guide.schedule(id, now).size)
    }

    @Test fun exactIdWinsAndMostRecentStartLeadsBoundedSchedule() {
        val xml = buildString {
            append("<tv><channel id='$id'><display-name>BBC Persian</display-name></channel>")
            for (minute in 13..32) {
                append("<programme channel='$id' start='2026060708$minute' stop='2026060709$minute'>")
                append("<title>Show $minute</title></programme>")
            }
            append("</tv>")
        }
        assertEquals(20, guide.replace(xml.byteInputStream(), now))
        val items = guide.schedule(id, now)
        assertEquals(12, items.size)
        assertEquals("Show 15", items.first().title)
        assertEquals("Show 26", items.last().title)
        assertTrue(guide.schedule("BBCPersian.uk", now).isEmpty())
    }

    @Test fun replayOptionalLocalGuide() {
        val path = System.getenv("KASHI_GUIDE_EXPORT")
        assumeTrue("Provide KASHI_GUIDE_EXPORT for the June 2026 XMLTV sample", !path.isNullOrBlank())
        val count = guide.replace(File(requireNotNull(path)).inputStream(), now)
        assertTrue(guide.schedule(id, now).isNotEmpty())
        println("XMLTV replay: $count imported programmes")
    }
}
