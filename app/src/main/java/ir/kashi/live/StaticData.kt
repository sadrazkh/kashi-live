package ir.kashi.live

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.io.InputStream
import java.net.URL
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject

/** Only the HTTPS root selected at build time is trusted to publish channel snapshots. */
internal class StaticData(private val app: Context, private val root: String) {
    private val state = app.getSharedPreferences("static-v1",0)
    private fun download(path: String, max: Int, stop: () -> Boolean): ByteArray {
        val conn = URL("$root/$path").openConnection() as HttpsURLConnection
        try {
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 5000
            conn.readTimeout = 8000
            conn.setRequestProperty("Accept-Encoding","identity")
            require(conn.responseCode == 200 && conn.contentLengthLong <= max)
            return conn.inputStream.use { stream ->
                val out = java.io.ByteArrayOutputStream()
                stream.copyBounded(out,max,stop)
                out.toByteArray()
            }
        } finally { conn.disconnect() }
    }
    private fun InputStream.copyBounded(out: java.io.OutputStream,max: Int,stop: () -> Boolean) {
        val chunk = ByteArray(16384)
        var size = 0
        while (true) {
            check(!stop())
            val n = read(chunk)
            if (n < 0) break
            size += n
            require(size <= max)
            out.write(chunk,0,n)
        }
    }
    fun refresh(logos: Boolean,stop: () -> Boolean): Boolean {
        val now = System.currentTimeMillis()
        if (state.getLong("next",0)-now in 1L..6*HOUR_MS) return false
        state.edit().putLong("next",now+HOUR_MS).apply()
        val manifest = JSONObject(download("manifest.json",16384,stop).toString(Charsets.UTF_8))
        require(manifest.getInt("schema")==1)
        var updated = false
        for (path in listOf("logos.tsv.gz","channels.db.gz")) {
            val art = path.startsWith("logos")
            if (art && !logos) continue
            val expected = manifest.getString(path)
            if (state.getString(path,null)==expected && (art || snapshot(app).isFile)) continue
            val data = download(path,if (art) 400000 else 2000000,stop)
            require(MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) } == expected)
            if (art) {
                LogoCache.install(app,data.inputStream())
                updated = true
            } else install(data.inputStream(),stop)
            state.edit().putString(path,expected).apply()
        }
        state.edit().putLong("next",now+6*HOUR_MS).apply()
        return updated
    }
    fun install(input: InputStream,stop: () -> Boolean) {
        val tmp = File.createTempFile("candidate",".db",app.noBackupFilesDir)
        try {
            GZIPInputStream(input).use { stream ->
                tmp.outputStream().use { stream.copyBounded(it,6000000,stop); it.fd.sync() }
            }
            SQLiteDatabase.openDatabase(tmp.path,null,SQLiteDatabase.OPEN_READONLY).use { db ->
                fun value(sql: String) = db.rawQuery(sql,null).use { check(it.moveToFirst()); it.getString(0) }
                require(value("PRAGMA quick_check")=="ok")
                require(value("SELECT count(*) FROM channel").toInt() in 4800..25000)
                require(value("SELECT count(*) FROM stream WHERE url NOT LIKE 'https://%' OR instr(url,'@')>0 OR instr(url,'?')>0")=="0")
                value("SELECT c.name,c.fa,c.country,c.langs,c.cats,c.priority,t.k,t.kind,s.feed,s.lang,s.quality,s.rank FROM channel c JOIN term t ON c.id=t.id JOIN stream s ON s.id=c.id LIMIT 1")
            }
            check(!stop())
            Files.move(tmp.toPath(),snapshot(app).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING)
        } finally { tmp.delete() }
    }
    companion object {
        fun snapshot(app: Context) = File(app.noBackupFilesDir,"channels-v1.db")
    }
}
