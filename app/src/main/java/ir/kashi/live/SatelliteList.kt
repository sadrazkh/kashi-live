package ir.kashi.live

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

/** Small, independently cached companion to the public path directory. */
internal class SatelliteList(private val app: Context) {
    private val state = app.getSharedPreferences("satellite-list-v1", 0)

    fun selected(): Set<String> = state.getStringSet("packs",emptySet()).orEmpty().toSet()

    fun select(keys: Set<String>) {
        require(keys.all { it in ChannelPacks.keys })
        state.edit().putStringSet("packs",keys.toSet()).remove("etag").remove("next").apply()
    }

    fun reset() {
        select(emptySet())
        Catalog.resetCatalog(app)
        state.edit().remove("etag").remove("checked").remove("attempt").putLong("next", System.currentTimeMillis() + 24 * HOUR_MS).apply()
    }

    // An APK upgrade replaces the local catalog even when the remote edition is unchanged.
    internal fun beginCheck(now: Long, current: String?, force: Boolean): Boolean {
        val previous = state.getString("attempt", state.getString("checked", null))
        if (!force && (previous == null || previous == current) &&
            state.getLong("next", 0) - now in 1..24 * HOUR_MS) return false
        state.edit().putString("attempt", current).putLong("next", now + HOUR_MS).apply()
        return true
    }

    fun update(force: Boolean, stop: () -> Boolean): Boolean {
        if (stop()) return false
        val now = System.currentTimeMillis()
        val current = Catalog.installedGeneration(app)
        if (!beginCheck(now, current, force)) return false
        val tag = if (!force && current != null && current == state.getString("checked", null))
            state.getString("etag", null) else null
        val choices = selected()
        val conn = URL(ROOT+"edition.json").openConnection() as HttpsURLConnection
        try {
            conn.connectTimeout = 5000
            conn.readTimeout = 6000
            conn.instanceFollowRedirects = false
            conn.useCaches = false
            if (tag != null) conn.setRequestProperty("If-None-Match", tag)
            if (conn.responseCode == 304 && tag != null) {
                if (!stop()) state.edit().putLong("next", now + 24 * HOUR_MS).apply()
                return false
            }
            check(conn.responseCode == 200 && conn.contentLengthLong <= LIMIT)
            val changed = conn.inputStream.use { input ->
                installEdition(input,choices,stop) { key ->
                    val pack = URL(ROOT + key + ".json").openConnection() as HttpsURLConnection
                    try {
                        pack.instanceFollowRedirects = false
                        pack.connectTimeout = 4000
                        pack.readTimeout = 5000
                        pack.useCaches = false
                        check(pack.responseCode == 200 && pack.contentLengthLong <= LIMIT)
                        pack.inputStream.use { bounded(it,stop) }
                    } finally { pack.disconnect() }
                }
            }
            if (!stop()) {
                val etag = conn.getHeaderField("ETag")?.takeIf { v -> v.length in 1..128 && v.all { it.code in 32..126 } }
                state.edit().putLong("next", now + 24 * HOUR_MS).putString("etag", etag)
                    .remove("attempt").putString("checked", Catalog.installedGeneration(app)).apply()
            }
            return changed
        } finally { conn.disconnect() }
    }

    private fun bounded(input: InputStream, stop: () -> Boolean): ByteArray {
        val out = ByteArrayOutputStream()
        val chunk = ByteArray(4096)
        while (true) {
            check(!stop())
            val n = input.read(chunk)
            if (n < 0) break
            require(n > 0 && out.size() + n <= LIMIT)
            out.write(chunk, 0, n)
        }
        return out.toByteArray()
    }

    private fun digest(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    internal fun install(input: InputStream, stop: () -> Boolean): Boolean {
        val bytes = bounded(input,stop)
        return applyRows(JSONArray(bytes.decodeToString(throwOnInvalidSequence=true)),digest(bytes),stop)
    }

    internal fun installEdition(input: InputStream, choices: Set<String>, stop: () -> Boolean,
                                fetch: (String) -> ByteArray): Boolean {
        val root = JSONObject(bounded(input,stop).decodeToString(throwOnInvalidSequence=true))
        require(root.getInt("version")==1 && choices.all { it in ChannelPacks.keys })
        val base = root.getJSONArray("base")
        val packs = root.getJSONObject("packs")
        require(base.length() in 1..200)
        var total = 0
        for (key in choices.sorted()) {
            check(!stop())
            val expected = packs.getString(key)
            val data = fetch(key)
            total += data.size
            require(data.size in 2..LIMIT && total <= 4*LIMIT && digest(data)==expected)
            val extra = JSONArray(data.decodeToString(throwOnInvalidSequence=true))
            require(extra.length() in 1..200 && base.length()+extra.length()<=800)
            for (j in 0 until extra.length()) base.put(extra.getJSONObject(j))
        }
        check(!stop())
        return applyRows(base,digest(base.toString().toByteArray()),stop)
    }

    private fun applyRows(rows: JSONArray, digest: String, stop: () -> Boolean): Boolean {
        return Catalog.supplement(app, digest, stop) { db ->
            require(rows.length() in 1..800)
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
                require(row.length() == if (row.has("lang")) 7 else 6)
                val lang = if (row.has("lang")) row.getString("lang") else "fas"
                require(lang.matches(LANGUAGE) && urls.add(url))
                require(if (row.has("lang")) pathAllowed(url) else PATH.matches(url))
                append(db, id, name, fa, country, cats, url, lang, index)
            }
        }
    }

    private val packHosts by lazy {
        app.assets.open("pack-hosts.txt").bufferedReader().use { it.readLines().toSet() }
    }

    private fun pathAllowed(url: String): Boolean {
        if (url.length > 512 || !DIRECT.matches(url) || ".." in url || "//" in url.drop(8)) return false
        val host = url.substringAfter("https://").substringBefore('/')
        return PATH.matches(url) || PROVIDER.matches(host) || host in packHosts
    }

    private fun append(db: SQLiteDatabase, id: String, name: String, fa: String,
                       country: String, cats: String, url: String, lang: String, position: Int) {
        db.rawQuery("SELECT id FROM stream WHERE url=?",arrayOf(url)).use {
            if (it.moveToFirst()) {
                require(it.getString(0) == id)
                return
            }
        }
        // An existing service may gain a preferred path on its own provider only.
        val feed = db.rawQuery("SELECT url,feed,lang FROM stream WHERE id=? ORDER BY rank", arrayOf(id)).use {
            if (!it.moveToFirst()) null else {
                require(lang == "fas" && PATH.matches(url) && it.getString(2) == "fas" && it.getString(0).substringBefore("/hls/") == url.substringBefore("/hls/"))
                it.getString(1)
            }
        }
        if (feed == null) {
            db.execSQL("INSERT INTO channel VALUES(?,?,?,?,?,?,?)",
                arrayOf<Any>(id,name,fa,country,lang,cats,if (lang=="fas") 1000 else 0))
            db.execSQL("INSERT INTO provenance VALUES(?,?)",arrayOf("arrival/"+id,position.toString()))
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
        db.execSQL("INSERT INTO stream VALUES(?,?,?,?,'',-1)", arrayOf(id,url,feed ?: "Main",lang))
    }

    private companion object {
        const val ROOT = "https://raw.githubusercontent.com/sadrazkh/kashi-live/lineup-v1/"
        const val LIMIT = 65536
        val ID = Regex("[A-Za-z0-9+_-]{1,64}[.][a-z]{2}")
        val LABEL = Regex("""[\p{L}\p{M}\p{N} .+&()!,’'\u200c-]{1,80}""")
        val LANGUAGE = Regex("fas|eng|ara|tur|aze|fra|deu|ita|spa|prd|por|hin|urd|tgk|ind|fin|kor|kur")
        val DIRECT = Regex("""https://[a-z0-9.-]+/[A-Za-z0-9_./+-]+\.m3u8""")
        val PROVIDER = Regex("""(?:live-[a-z0-9]{1,32}\.telewebion\.ir|[a-z0-9-]{1,63}\.(?:[a-z0-9-]{1,63}\.){0,3}(?:amagi\.tv|wurl\.com|wurl\.tv)|streams2\.sofast\.tv|[a-z0-9-]{1,40}\.(?:wns|persiana)\.live)""")
        val CATEGORY = Regex("[a-z]{2,24}(,[a-z]{2,24}){0,3}")
        val PATH = Regex("""https://(ib\.abntv\.live/hls/gem[a-z0-9]{1,32}|((derakhtz|nour|irw|ifilm)hls\.wns\.live|(china|pod|setmix|voy)hls\.persiana\.live|familyhls\.4utv\.live)/hls/stream|live\.ontodaytv\.com/hls/ontoday|stream\.novin\.live/hls/playlist)\.m3u8""")
    }
}
