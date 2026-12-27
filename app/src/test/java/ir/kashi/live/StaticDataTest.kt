package ir.kashi.live

import android.database.sqlite.SQLiteDatabase
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.GZIPOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StaticDataTest {
    private val app get() = RuntimeEnvironment.getApplication()
    private val root = "https://example.org/data"
    private val snapshot get() = StaticData.snapshot(app)
    private fun zip(data: ByteArray) = ByteArrayOutputStream().also { bytes ->
        GZIPOutputStream(bytes).use { it.write(data) }
    }.toByteArray()
    private fun fixture(name: String) = app.assets.open(name).use { zip(it.readBytes()) }
    private fun digest(data: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }
    private fun manifest(db: ByteArray, art: ByteArray, time: Long = System.currentTimeMillis()/1000) =
        JSONObject().put("schema",1).put("generated_at",time)
            .put("channels.db.gz",digest(db)).put("logos.tsv.gz",digest(art)).toString()

    @Before fun reset() { StaticData.reset(app) }

    @Test fun packagedGzipRoundTripAndRefreshCooldown() {
        val db = fixture("catalog.db")
        val art = fixture("logos.tsv")
        val calls = mutableListOf<String>()
        val data = StaticData(app,root) { path ->
            calls.add(path)
            when(path) {
                "manifest.json" -> manifest(db,art).byteInputStream()
                "channels.db.gz" -> db.inputStream()
                "logos.tsv.gz" -> art.inputStream()
                else -> error(path)
            }
        }
        assertEquals(StaticData.Result(artwork=true,catalog=true),data.refresh(true) { false })
        assertArrayEquals(app.assets.open("catalog.db").use { it.readBytes() },snapshot.readBytes())
        assertEquals(StaticData.Result(),data.refresh(true) { false })
        assertEquals(3,calls.size)
        app.getSharedPreferences("static-v1",0).edit().remove("next").apply()
        assertEquals(StaticData.Result(),data.refresh(true) { false })
        assertEquals(4,calls.size)
        StaticData.reset(app)
        assertFalse(snapshot.exists())
        assertFalse(app.noBackupFilesDir.resolve("logos.tsv").exists())
    }

    @Test fun badCatalogDoesNotBlockArtworkOrReplaceExistingSnapshot() {
        val art = fixture("logos.tsv")
        val db = fixture("catalog.db")
        val data = StaticData(app,root) { path ->
            when(path) {
                "manifest.json" -> manifest(db,art).byteInputStream()
                "channels.db.gz" -> byteArrayOf(1,2).inputStream()
                "logos.tsv.gz" -> art.inputStream()
                else -> error(path)
            }
        }
        data.install(db.inputStream()) { false }
        val original = snapshot.readBytes()
        assertEquals(StaticData.Result(artwork=true,failed=true),data.refresh(true) { false })
        val modified = app.cacheDir.resolve("unexpected.db")
        modified.writeBytes(original)
        SQLiteDatabase.openDatabase(modified.path,null,SQLiteDatabase.OPEN_READWRITE).use {
            it.execSQL("CREATE VIEW unexpected AS SELECT * FROM channel")
        }
        assertThrows(Exception::class.java) { data.install(zip(modified.readBytes()).inputStream()) { false } }
        assertThrows(Exception::class.java) { data.install(db.inputStream()) { true } }
        assertArrayEquals(original,snapshot.readBytes())
    }

    @Test fun expiredReleaseAndOversizeManifestNeverStartDownloads() {
        val empty = byteArrayOf()
        for (text in listOf(manifest(empty,empty,1L)," ".repeat(16385))) {
            reset()
            val data = StaticData(app,root) { path ->
                assertEquals("manifest.json",path)
                text.byteInputStream()
            }
            assertTrue(data.refresh(true) { false }.failed)
            assertFalse(snapshot.exists())
        }
    }
}
