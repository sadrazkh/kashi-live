package ir.kashi.live

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.util.Base64
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.io.InterruptedIOException
import java.net.URI
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale

/** Call on a worker. A reader always sees a complete private snapshot. */
internal class Playlist(context: Context) {
    private val dir = context.applicationContext.noBackupFilesDir
    private val file = File(dir, "playlist-v1.db")
    private val prefs = context.applicationContext.getSharedPreferences("playlist", Context.MODE_PRIVATE)

    var alternativesEnabled: Boolean
        get() = prefs.getBoolean("alternatives", false)
        set(value) { prefs.edit().putBoolean("alternatives", value).apply() }

    fun installed() = file.isFile
    fun clear() {
        synchronized(writer) {
            Files.deleteIfExists(file.toPath())
            prefs.edit().remove("approved").apply()
        }
    }

    private fun <T> read(block: (SQLiteDatabase) -> T): T? {
        if (!installed()) return null
        return SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY).use(block)
    }

    fun search(query: String, limit: Int, offset: Int): List<Channel> {
        require(limit >= 0 && offset >= 0)
        val key = SearchKey.normalize(query)
        if (limit == 0 || (key.isEmpty() && query.isNotBlank())) return emptyList()
        return read { db ->
            db.rawQuery("SELECT id,name,category FROM item WHERE instr(n,?)>0 OR instr(g,?)>0 " +
                " ORDER BY rowid LIMIT ? OFFSET ?", arrayOf(key,key,limit.toString(),offset.toString())).use { rows ->
                buildList {
                    while (rows.moveToNext()) add(Channel(rows.getString(0), rows.getString(1),
                        "", "", "", rows.getString(2)))
                }
            }
        }.orEmpty()
    }

    fun matchingCount(query:String):Int {
        val key=SearchKey.normalize(query)
        if(key.isEmpty()) return 0
        return read { db ->
            db.rawQuery("SELECT count(*) FROM item WHERE instr(n,?)>0 OR instr(g,?)>0",arrayOf(key,key))
                .use { it.moveToFirst(); it.getInt(0) }
        } ?: 0
    }

    fun personal(ids: List<String>, query: String): List<Channel> {
        val local = ids.filter { it.startsWith("m3u:") }
        val key = SearchKey.normalize(query)
        if (local.isEmpty() || (key.isEmpty() && query.isNotBlank())) return emptyList()
        return read { db ->
            val found = mutableMapOf<String, Channel>()
            for (chunk in local.chunked(128)) {
                val marks = chunk.joinToString(",") { "?" }
                db.rawQuery("SELECT id,name,category FROM item WHERE id IN ($marks) AND " +
                    "(instr(n,?)>0 OR instr(g,?)>0)", (chunk + key + key).toTypedArray()).use { rows ->
                    while (rows.moveToNext()) {
                        val id = rows.getString(0)
                        found[id] = Channel(id, rows.getString(1), "", "", "", rows.getString(2))
                    }
                }
            }
            local.mapNotNull(found::get)
        }.orEmpty()
    }

    fun channel(id: String): Channel? = personal(listOf(id), "").firstOrNull()

    private fun lookup(id: String, column: String): String? = read { db ->
        db.rawQuery("SELECT $column FROM item WHERE id=?", arrayOf(id)).use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }

    fun collectGuideIds(ids: MutableSet<String>) {
        read { db ->
            db.rawQuery("SELECT guide FROM item WHERE guide <> ''", null).use { cursor ->
                while (cursor.moveToNext()) ids.add(cursor.getString(0))
            }
        }
    }

    fun byGuide(key: String): Channel? {
        val local = read { db ->
            db.rawQuery("SELECT id FROM item WHERE guide=? LIMIT 1", arrayOf(key)).use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }
        return local?.let(::channel)
    }

    fun guideId(id: String): String? = lookup(id, "guide")?.takeIf { it.isNotBlank() }
    fun sources(id: String): List<Source> = lookup(id, "url")?.let {
        listOf(Source(it, "Main", "", ""))
    }.orEmpty()

    data class Suggestion(val item:String,val title:String,val host:String,val channel:Channel) {
        val key get() = channel.id+" "+item
    }

    fun approved():Set<String> = prefs.getStringSet("approved",emptySet()).orEmpty().toSet()

    fun suggestions(channels:List<Channel>):List<Suggestion> {
        val names=linkedMapOf<String,MutableSet<Channel>>()
        for (c in channels) {
            for (label in listOf(c.name,c.fa)) {
                val key=matchKey(label)
                if (key.length>=3) names.getOrPut(key) { linkedSetOf() }.add(c)
            }
        }
        val result=ArrayList<Suggestion>()
        val known=channels.mapTo(hashSetOf()) { it.id }
        read { db ->
            db.rawQuery("SELECT id,name,url,guide FROM item WHERE (url LIKE '%.m3u8' OR url LIKE '%.mpd') ORDER BY rowid",null).use { rows ->
                while(rows.moveToNext() && result.size<200) {
                    val name=rows.getString(1)
                    if(rows.getString(3) in known) continue
                    val hits=names[matchKey(name)] ?: continue
                    val host=publicHost(rows.getString(2)) ?: continue
                    for(c in hits) {
                        if(result.size>=200) break
                        result.add(Suggestion(rows.getString(0),name,host,c))
                    }
                }
            }
        }
        return result
    }

    fun approve(choices:Collection<Suggestion>) {
        require(choices.size<=200 && choices.distinctBy { it.item }.size==choices.size)
        prefs.edit().putStringSet("approved",choices.mapTo(hashSetOf()) { it.key }).apply()
    }

    private fun matchKey(label:String):String {
        var key=SearchKey.normalize(label)
        for (i in 0..2) {
            val suffix=listOf("1080p","720p","2160p","fullhd","fhd","uhd","hd","sd","4k","tv","تیوی")
                .firstOrNull { key.endsWith(it) && key.length>it.length+2 } ?: break
            key=key.dropLast(suffix.length)
        }
        // These forms can only suggest a match. Name-based routing still requires approval.
        val gem = when {
            key.startsWith("jem") -> "gem" + key.drop(3)
            key.startsWith("جم") -> "gem" + key.drop(2)
            else -> key
        }
        return when(gem) {
            "gemفیتنس","gemورزشوسلامت","gemfit","gemfitness","gemفیت","gemfittv","gemfitnes" -> "gemfit"
            "gemاشپزی","gemغذا","gemfood","gemفود","gemفود1","gemfood1","gemfoodone","gemفودیک" -> "gemfood"
            "gemفوددو","gemاشپزی2","gemfoodtwo","gemfood2","gemفود2" -> "gemfood2"
            "gemفیلم" -> "gemfilm"
            "gemکیدز","gemکودک" -> "gemkids"
            "gemجونیور" -> "gemjunior"
            "gemکمدی" -> "gemcomedy"
            "gemپیکسل" -> "gempixel"
            "gemکلاسیک" -> "gemclassic"
            "gemنیچر","gemطبیعت" -> "gemnature"
            else -> gem
        }
    }

    /** Resolve against the current snapshot only, after catalog refresh. */
    fun alternativeIds():Set<String> {
        if(!alternativesEnabled) return emptySet()
        val ids=approved().mapTo(mutableSetOf()) { it.substringBefore(' ') }
        runCatching {
            read { db ->
                db.rawQuery("SELECT DISTINCT guide FROM item WHERE guide<>'' LIMIT 10000",null).use { rows ->
                    while(rows.moveToNext()) ids.add(rows.getString(0))
                }
            }
        }
        return ids
    }

    fun alternatives(channel: String, original: List<Source>): List<Source> {
        if (!alternativesEnabled || channel.isBlank() || channel.startsWith("m3u:") ||
            original.isEmpty() || original.size >= MAX_SOURCES) return original
        val edition = original.first()
        // A guide ID cannot distinguish multiple editions of the same station.
        if (original.any { it.feed != edition.feed || it.lang != edition.lang }) return original
        return try {
            read { db ->
                val result = original.toMutableList()
                db.rawQuery("SELECT url FROM item WHERE guide=? AND (url LIKE '%.m3u8' OR url LIKE '%.mpd') " +
                    "ORDER BY rowid LIMIT $MAX_SOURCES", arrayOf(channel)).use { rows ->
                    while (result.size < MAX_SOURCES && rows.moveToNext()) {
                        val url = rows.getString(0)
                        if (result.none { it.url == url } && publicHost(url) != null) {
                            result.add(Source(url, edition.feed, edition.lang, ""))
                        }
                    }
                }
                if (result.size < MAX_SOURCES) {
                    val prefix="$channel "
                    for (pair in approved()) {
                        if (!pair.startsWith(prefix)) continue
                        val id=pair.removePrefix(prefix)
                        db.rawQuery("SELECT url FROM item WHERE id=?",arrayOf(id)).use { row ->
                            if(row.moveToFirst()) {
                                val url=row.getString(0)
                                if(result.none { it.url==url } && publicHost(url)!=null)
                                    result.add(Source(url,edition.feed,edition.lang,""))
                            }
                        }
                        if(result.size==MAX_SOURCES) break
                    }
                }
                result
            } ?: original
        } catch (_: SQLiteException) {
            // A removed or unreadable personal list must never block catalog playback.
            original
        }
    }

    fun replace(input: InputStream, cancelled: () -> Boolean = { false }): Int =
        write(input, false, cancelled)

    /** Return the number of newly inserted URLs. An all-duplicate file is a successful no-op. */
    fun merge(input: InputStream, cancelled: () -> Boolean = { false }): Int =
        write(input, true, cancelled)

    fun online():String = read { db ->
        val found=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name='subscription'",null)
            .use { it.moveToFirst() }
        if(!found) "" else db.rawQuery("SELECT address FROM subscription",null)
            .use { if(it.moveToFirst()) it.getString(0) else "" }
    }.orEmpty()

    fun importOnline(input:InputStream,url:String,expected:String,cancelled:()->Boolean):Int =
        synchronized(writer) {
            check(online()==expected)
            write(input,true,cancelled,url)
        }

    private fun write(input: InputStream, merge: Boolean, cancelled: () -> Boolean, online:String?=null): Int = synchronized(writer) {
        fun checkActive() {
            if (cancelled() || Thread.currentThread().isInterrupted) throw InterruptedIOException()
        }
        val tmp = File(dir, "playlist-staging.db")
        try {
            val count = input.use {
                checkActive()
                SQLiteDatabase.deleteDatabase(tmp)
                // Published snapshots are closed before publication, read-only and never use WAL.
                val append = merge && installed()
                if (append) Files.copy(file.toPath(), tmp.toPath())
                SQLiteDatabase.openOrCreateDatabase(tmp, null).use { db ->
                    db.disableWriteAheadLogging()
                    if (!append) db.execSQL("CREATE TABLE item(id TEXT PRIMARY KEY,name TEXT,category TEXT,guide TEXT," +
                        "url TEXT,n TEXT,g TEXT)")
                    db.execSQL("CREATE INDEX IF NOT EXISTS item_guide ON item(guide)")
                    fun size() = db.compileStatement("SELECT count(*) FROM item").use { it.simpleQueryForLong() }
                    db.execSQL("CREATE TABLE IF NOT EXISTS managed(id TEXT PRIMARY KEY)")
                    if(online!=null) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS subscription(address TEXT)")
                        db.execSQL("DELETE FROM subscription")
                        if(online.isNotEmpty()) db.execSQL("INSERT INTO subscription VALUES(?)",arrayOf(online))
                        db.execSQL("DELETE FROM item WHERE id IN (SELECT id FROM managed)")
                        db.execSQL("DELETE FROM managed")
                    }
                    val previous = if (append) size() else 0L
                    val boundary=db.compileStatement("SELECT coalesce(max(rowid),0) FROM item").use { it.simpleQueryForLong() }
                    db.beginTransaction()
                    try {
                        var valid = false
                        val digest = MessageDigest.getInstance("SHA-256")
                        db.compileStatement("INSERT OR IGNORE INTO item VALUES(?,?,?,?,?,?,?)").use { insert ->
                            parse(input, ::checkActive) { name, group, guide, url ->
                                valid = true
                                val bytes = digest.digest(url.toByteArray())
                                val id = "m3u:" + Base64.encodeToString(bytes, 0, 16,
                                    Base64.NO_WRAP or Base64.NO_PADDING or Base64.URL_SAFE)
                                insert.bindString(1, id)
                                insert.bindString(2, name)
                                insert.bindString(3, group)
                                // Never infer a region from "Nat Geo" alone or override a supplied guide ID.
                                val normalized = SearchKey.normalize(name)
                                val geo = normalized.replace("nationalgeographic","natgeo")
                                    .replace("نشنالجئوگرافیک","natgeo").replace("نشنالجیوگرافیک","natgeo")
                                    .replace("نشنالجغرافی","natgeo").replace("نشنالژئوگرافیک","natgeo")
                                val edition = if (guide.isNotBlank()) guide else when (geo) {
                                    "natgeouk","natgeoukhd" -> "NationalGeographic.uk"
                                    "natgeowilduk","natgeowildukhd" -> "NationalGeographicWild.uk"
                                    else -> ""
                                }
                                insert.bindString(4, edition)
                                insert.bindString(5, url)
                                val aliases = if (geo.startsWith("natgeo") || edition.startsWith("NationalGeographic.") ||
                                    edition.startsWith("NationalGeographicWild.")) {
                                    val wild = "wild" in geo || "وایلد" in geo || edition.startsWith("NationalGeographicWild.")
                                    if (wild) " natgeowild nationalgeographicwild نشنالجئوگرافیکوایلد نشنالجیوگرافیکوایلد نشنالجغرافیوایلد نشنالژئوگرافیکوایلد"
                                    else " natgeo nationalgeographic نشنالجئوگرافیک نشنالجیوگرافیک نشنالجغرافی نشنالژئوگرافیک"
                                } else ""
                                insert.bindString(6, normalized + aliases)
                                insert.bindString(7, SearchKey.normalize(group))
                                val row=insert.executeInsert()
                                if(row<0 && online==null && append)
                                    db.execSQL("DELETE FROM managed WHERE id=?",arrayOf(id))
                            }
                        }
                        require(valid || online=="")
                        if(online!=null) db.execSQL("INSERT INTO managed SELECT id FROM item WHERE rowid>?",arrayOf(boundary))
                        val total = size()
                        if (total > MAX_CHANNELS) throw TooManyChannels()
                        db.setTransactionSuccessful()
                        (total - previous).toInt()
                    } finally {
                        db.endTransaction()
                    }
                }
            }
            checkActive()
            if (count > 0 || online!=null || merge) {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                if(!merge) prefs.edit().remove("approved").apply()
            }
            count
        } finally {
            SQLiteDatabase.deleteDatabase(tmp)
        }
    }

    private companion object {
        val writer = Any()
    }
}

private const val MAX_CHANNELS = 10_000
private const val MAX_SOURCES = 5
internal class TooManyChannels : IllegalArgumentException()

private val attribute = Regex("""(?:^|\s)([\w-]+)\s*=\s*"([^"]*)"""")
private val unsafeText = Regex("""[\p{Cc}\u202a-\u202e\u2066-\u2069]|://""")
private val hostName = Regex("""(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}""")
private val unsafeZones = setOf("localhost", "local", "internal", "lan", "home", "onion", "arpa", "invalid")
private val manifestPath = Regex("""/[a-z0-9_./~-]+\.(?:m3u8|mpd)""")
private val privatePath = Regex("""token|secret|password|signature|auth|hdnts|hdnea|[a-z0-9]{64,}|^/live/[^/]+/[^/]+/[0-9]+\.""")
private val privateAttributes = Regex("""(?i)(?:user-?agent|referr?er|cookie|header|authorization|password|token)\s*=""")

private fun publicHost(url: String): String? {
    if (url.length !in 10..1024 || !url.startsWith("https://")) return null
    val uri = runCatching { URI(url) }.getOrNull() ?: return null
    val host = uri.host?.lowercase(Locale.ROOT) ?: return null
    if (host.length > 253 || !hostName.matches(host) || host.substringAfterLast('.') in unsafeZones ||
        uri.port !in setOf(-1,443) || uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) return null
    val path = uri.rawPath.lowercase(Locale.ROOT)
    if (!manifestPath.matches(path) || privatePath.containsMatchIn(path) ||
        path.split('/').any { it == "." || it == ".." }) return null
    return host
}

private fun parse(input: InputStream, checkActive: () -> Unit,
                  emit: (String, String, String, String) -> Unit) {
    val limited = object : FilterInputStream(input) {
        private var remaining = 4 * 1024 * 1024
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            checkActive()
            val n = super.read(b, off, len)
            if (n > 0) remaining -= n
            require(remaining >= 0)
            return n
        }
    }
    val reader = java.io.InputStreamReader(limited, Charsets.UTF_8.newDecoder()).buffered()
    var title: String? = null
    var group = ""
    var guide = ""
    var skip = false
    var entries = 0
    var lines = 0
    val buffer = StringBuilder()
    while (true) {
        checkActive()
        buffer.setLength(0)
        var c: Int
        while (true) {
            c = reader.read()
            if (c == -1 || c == 10 || c == 13) break
            require(buffer.length < 4096)
            buffer.append(c.toChar())
        }
        val line = buffer.toString().removePrefix("\uFEFF").trim()
        if (line.isEmpty()) {
            if (c == -1) break
            continue
        }
        require(++lines <= 40_000)
        when {
            line.startsWith("#EXT-X-", true) -> error("HLS media manifests are not playlists of channels")
            line.startsWith("#EXTM3U", true) -> require(lines == 1)
            line.startsWith("#EXTINF:", true) -> {
                require(title == null)
                var quoted = false
                val comma = line.indexOfFirst {
                    if (it == '"') quoted = !quoted
                    it == ',' && !quoted
                }
                require(comma > 0)
                val fields = line.substring(0, comma)
                val attrs = attribute.findAll(fields).associate {
                    it.groupValues[1].lowercase(Locale.ROOT) to it.groupValues[2].trim()
                }
                title = line.substring(comma + 1).trim().ifBlank { attrs["tvg-name"].orEmpty() }
                group = attrs["group-title"].orEmpty()
                guide = attrs["tvg-id"].orEmpty()
                skip = skip || privateAttributes.containsMatchIn(fields)
            }
            line.startsWith("#EXTGRP:", true) -> group = line.substringAfter(':').trim()
            line.startsWith("#") -> {
                if (line.startsWith("#EXT", true) || line.startsWith("#KODI", true) ||
                    privateAttributes.containsMatchIn(line)) skip = true
            }
            else -> {
                if (++entries > MAX_CHANNELS) throw TooManyChannels()
                val host = publicHost(line)
                if (!skip && host != null) {
                    val name = title?.ifBlank { host } ?: host
                    if (name.length <= 160 && group.length <= 100 && guide.length <= 160 &&
                        !unsafeText.containsMatchIn(name + group + guide)) emit(name, group, guide, line)
                }
                title = null
                group = ""
                guide = ""
                skip = false
            }
        }
    }
    require(title == null)
}
