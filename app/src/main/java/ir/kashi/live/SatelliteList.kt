package ir.kashi.live

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

/** Small, independently cached companion to the public path directory. */
internal class SatelliteList(private val app: Context) {
    private val state = app.getSharedPreferences("satellite-list-v1", 0)

    fun reset() {
        Catalog.resetCatalog(app)
        state.edit().putLong("next", System.currentTimeMillis() + 24 * HOUR_MS).apply()
    }

    fun update(force: Boolean, stop: () -> Boolean): Boolean {
        val now = System.currentTimeMillis()
        if (stop() || (!force && state.getLong("next", 0) - now in 1..24 * HOUR_MS)) return false
        state.edit().putLong("next", now + HOUR_MS).apply()
        val conn = URL(FEED).openConnection() as HttpsURLConnection
        try {
            conn.connectTimeout = 5000
            conn.readTimeout = 6000
            conn.instanceFollowRedirects = false
            conn.useCaches = false
            check(conn.responseCode == 200 && conn.contentLengthLong <= LIMIT)
            val changed = conn.inputStream.use { install(it, stop) }
            if (!stop()) state.edit().putLong("next", now + 24 * HOUR_MS).apply()
            return changed
        } finally { conn.disconnect() }
    }

    internal fun install(input: InputStream, stop: () -> Boolean): Boolean {
        val out = ByteArrayOutputStream()
        val chunk = ByteArray(4096)
        while (true) {
            check(!stop())
            val n = input.read(chunk)
            if (n < 0) break
            require(n > 0 && out.size() + n <= LIMIT)
            out.write(chunk, 0, n)
        }
        val bytes = out.toByteArray()
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        return Catalog.supplement(app, digest, stop) { db ->
            val rows = JSONArray(bytes.decodeToString(throwOnInvalidSequence = true))
            require(rows.length() in 1..200)
            val ids = hashSetOf<String>()
            val urls = hashSetOf<String>()
            for (index in 0 until rows.length()) {
                check(!stop())
                val row = rows.getJSONObject(index)
                val id = row.getString("id")
                val name = row.getString("name")
                val fa = row.getString("fa")
                val country = row.getString("country")
                val cats = row.getString("cats")
                val url = row.getString("url")
                require(ID.matches(id) && country == id.takeLast(2).uppercase() && ids.add(id))
                require(LABEL.matches(name) && LABEL.matches(fa) && CATEGORY.matches(cats))
                require(PATH.matches(url) && urls.add(url))
                append(db, id, name, fa, country, cats, url)
            }
        }
    }

    private fun append(db: SQLiteDatabase, id: String, name: String, fa: String,
                       country: String, cats: String, url: String) {
        // An existing service may gain a preferred path on its own provider only.
        val feed = db.rawQuery("SELECT url,feed,lang FROM stream WHERE id=? ORDER BY rank", arrayOf(id)).use {
            if (!it.moveToFirst()) null else {
                if (it.getString(0) == url) return
                require(it.getString(2) == "fas" && it.getString(0).substringBefore("/hls/") == url.substringBefore("/hls/"))
                it.getString(1)
            }
        }
        if (feed == null) {
            db.execSQL("INSERT INTO channel VALUES(?,?,?,?,'fas',?,1000)", arrayOf(id,name,fa,country,cats))
            for (title in listOf(name, fa)) {
                val words = title.trim().split(' ')
                for (i in 0 until minOf(8,words.size)) {
                    val key = SearchKey.normalize(words.drop(i).joinToString(""))
                    if (i == 0) require(key.isNotEmpty())
                    if (key.isNotEmpty()) db.execSQL("INSERT OR IGNORE INTO term VALUES(?,?,?)",
                        arrayOf<Any>(key,id,if (i == 0) 0 else 1))
                }
            }
        }
        db.execSQL("INSERT INTO stream VALUES(?,?,?,'fas','',-1)", arrayOf(id,url,feed ?: "Main"))
    }

    private companion object {
        const val FEED = "https://raw.githubusercontent.com/sadrazkh/kashi-live/main/tools/reviewed9.json"
        const val LIMIT = 65536
        val ID = Regex("[A-Za-z0-9+_-]{1,64}[.][a-z]{2}")
        val LABEL = Regex("""[\p{L}\p{M}\p{N} .+&()\u200c-]{1,80}""")
        val CATEGORY = Regex("[a-z]{2,24}(,[a-z]{2,24}){0,3}")
        val PATH = Regex("""https://(ib\.abntv\.live/hls/gem[a-z0-9]{1,32}|((derakhtz|nour|irw|ifilm)hls\.wns\.live|(china|pod|setmix|voy)hls\.persiana\.live|familyhls\.4utv\.live)/hls/stream|live\.ontodaytv\.com/hls/ontoday|stream\.novin\.live/hls/playlist)\.m3u8""")
    }
}
