package ir.kashi.live

import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import java.io.Closeable
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.text.Normalizer
import java.util.Locale

data class Channel(
    val id: String,
    val name: String,
    val fa: String,
    val country: String,
    val langs: String,
    val cats: String
)

/** Create, query and close on the same background executor. User selections live outside this file. */
class Catalog(context: Context) : Closeable {
    private val db = install(context)
    // Load this small APK-only table on the catalog worker, never for a guide-only lookup.
    private val backups by lazy {
        context.applicationContext.assets.open("backups.tsv").bufferedReader().use { input ->
            BackupSources(input)
        }
    }
    private val codes by lazy {
        db.rawQuery("SELECT DISTINCT country FROM channel WHERE country<>'' ORDER BY country", null).use {
            buildList { while (it.moveToNext()) add(it.getString(0)) }
        }
    }
    private val parser by lazy { QueryParser(codes) }

    // Read only on demand. Optional catalog mirrors retain the original SQLite schema.
    internal val arrivals by lazy {
        val added = db.rawQuery("SELECT substr(source,9) FROM provenance WHERE source LIKE 'arrival/%' ORDER BY CAST(sha256 AS INTEGER)",null).use {
            buildList { while (it.moveToNext()) add(it.getString(0)) }
        }
        added + context.applicationContext.assets.open("arrivals.txt").bufferedReader().use { it.readLines() }
    }

    internal fun guideKeys(): List<String> = db.rawQuery("SELECT id FROM channel", null).use {
        buildList { while (it.moveToNext()) add(it.getString(0)) }
    }

    internal fun broadcastKeys(): Map<String,String> {
        val prefix = "https://ncdn.telewebion.ir/"
        val items = mutableMapOf<String,String>()
        val regional = Regex("""https://live-[a-z0-9]+\.telewebion\.ir/ek/([a-z0-9]+)/live/playlist\.m3u8""")
        db.rawQuery("SELECT id,url FROM stream WHERE url LIKE ? OR url LIKE ?",
            arrayOf(prefix+"%", "https://live-%.telewebion.ir/ek/%")).use {
            while (it.moveToNext()) {
                val id = it.getString(0)
                val url = it.getString(1)
                val key = if (url.startsWith(prefix)) url.removePrefix(prefix).substringBefore('/')
                          else regional.matchEntire(url)?.groupValues?.get(1) ?: continue
                val old = items[key]
                items[key] = if(old == null || old == id) id else ""
            }
        }
        return items.filterValues { it.isNotEmpty() }
    }

    fun countries(): List<String> = codes.toList()

    fun preferredLanguage(query: String): String? = parser.parse(query).language

    private fun interpret(query: String): Query {
        val raw = SearchKey.normalize(query)
        if (raw.length < 2) return Query(raw)
        val parsed = parser.parse(query)
        if (raw == "مستند") return parsed
        if (raw in setOf("مستندحیاتوحش","حیاتوحش","wildlifedocumentary","wildlifedocumentaries","wildlife"))
            return Query("",category="wild")
        ChannelGroups.sportSearch(raw)?.let { return Query("",category=it) }
        if (raw in setOf("فیلمایرانی","سینمایایران","iranianmovies")) return Query("",category="iran_movies")
        if (raw in setOf("سریالایرانی","iranianseries")) return Query("",category="iran_series")
        // Whole aliases outrank inferred facets. For example the channel "شبکه ورزش" is an exact name.
        if (parsed.name != raw && db.rawQuery(
                "SELECT 1 FROM term WHERE k=? AND kind=0 LIMIT 1", arrayOf(raw)
            ).use { it.moveToFirst() }) return Query(raw)
        return parsed
    }

    fun count(): Int = db.compileStatement("SELECT count(*) FROM channel").use {
        it.simpleQueryForLong().toInt()
    }

    fun channel(id: String): Channel? =
        db.rawQuery("SELECT $COLUMNS FROM channel c WHERE c.id=?", arrayOf(id)).use {
            if (it.moveToFirst()) it.channel() else null
        }

    // Only the small set of overlay candidates requires an individual lookup.
    internal fun multiple(changed:Set<String>, resolve:(String)->List<Source>):List<String> {
        val ids=linkedSetOf<String>()
        db.rawQuery("SELECT id FROM stream GROUP BY id,feed,lang HAVING count(DISTINCT url)>1 ORDER BY id",null).use {
            while(it.moveToNext()) ids.add(it.getString(0))
        }
        for (id in backups.keys()+changed) {
            if(id !in ids && resolve(id).groupBy { it.feed to it.lang }.values.any { sources ->
                sources.distinctBy { it.url }.size>1
            }) ids.add(id)
        }
        return ids.toList()
    }

    internal fun highDefinition():Set<String> = db.rawQuery(
        "SELECT DISTINCT id FROM stream WHERE CAST(quality AS INTEGER)>=720",null).use { cursor ->
        buildSet { while(cursor.moveToNext()) add(cursor.getString(0)) }
    }

    fun sources(id: String): List<Source> = backups.append(id,primarySources(id))

    internal fun primarySources(id: String): List<Source> = db.rawQuery(
        "SELECT url, feed, lang, quality FROM stream WHERE id=? ORDER BY rank",
        arrayOf(id)
    ).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(Source(cursor.getString(0), cursor.getString(1), cursor.getString(2), cursor.getString(3)))
            }
        }
    }

    /** Keep the saved ordering without materializing thousands of Channel objects for one letter. */
    fun personal(ids: List<String>, query: String, limit: Int, offset: Int): List<Channel> {
        if (ids.isEmpty()) return emptyList()
        if (query.isBlank()) return ids.asSequence().mapNotNull(::channel).drop(offset).take(limit).toList()
        if (SearchKey.normalize(query).isEmpty()) return emptyList()
        val parsed = interpret(query)
        // Bound both SQLite bind parameters and in-memory matches for large lists of saved channels.
        return ids.asSequence().chunked(128).flatMap { chunk ->
            val hits = find(parsed, "", chunk.size, 0, chunk).associateBy { it.id }
            chunk.asSequence().mapNotNull(hits::get)
        }.drop(offset).take(limit).toList()
    }

    fun search(query: String, filter: String, limit: Int = 60, offset: Int = 0): List<Channel> {
        require(offset >= 0 && limit >= 0)
        if (limit == 0) return emptyList()
        if (query.isNotBlank() && SearchKey.normalize(query).isEmpty()) return emptyList()
        return find(interpret(query), filter, limit, offset)
    }

    private var preferred = emptyList<String>()
    internal fun prefer(ids:List<String>) { preferred = ids.distinct().take(32) }

    private fun find(query: Query, filter: String, limit: Int, offset: Int, saved: List<String> = emptyList(),
                     correctAlias: Boolean = true): List<Channel> {
        val key = query.name
        val args = mutableListOf<String>()
        val scope = buildString {
            fun member(field: String, value: String) {
                append(" AND instr(',' || c.$field || ',', ',' || ? || ',') > 0")
                args.add(value)
            }
            fun scopeMember(value:String) {
                if (value=="persianFamily") {
                    append(" AND (instr(','||c.langs||',',',fas,')>0 OR instr(','||c.langs||',',',prd,')>0 OR instr(','||c.langs||',',',tgk,')>0)")
                    return
                }
                val ids = ChannelGroups.ids(value)
                if (ids.isEmpty()) {
                    member(if (value in QueryParser.languages.values) "langs" else "cats",value)
                    return
                }
                append(" AND (c.id IN (" + ids.joinToString(",") { "?" } + ")")
                args.addAll(ids)
                if (value == "aze" || value == "documentary") {
                    val field = if (value == "aze") "langs" else "cats"
                    append(" OR instr(',' || c.$field || ',', ',' || ? || ',') > 0")
                    args.add(value)
                }
                append(")")
            }
            if (saved.isNotEmpty()) {
                append(" AND c.id IN (" + saved.joinToString(",") { "?" } + ")")
                args.addAll(saved)
            }
            if (filter.startsWith("country:")) {
                append(" AND c.country=?")
                args.add(filter.substringAfter(':').uppercase(Locale.ROOT))
            } else if (filter.isNotEmpty()) {
                scopeMember(filter)
            }
            query.language?.let(::scopeMember)
            query.category?.let(::scopeMember)
            query.country?.let { country ->
                append(" AND (c.country=?")
                args.add(country)
                // A bare country name can also start a station name based elsewhere (Iran International).
                query.countryName?.let {
                    append(" OR c.id IN (SELECT id FROM term WHERE kind=0 AND k>=? AND k<?)")
                    args.add(it)
                    args.add(it + END)
                }
                append(")")
            }
        }
        val filters = args.toTypedArray()
        val fav = if (saved.isEmpty()) preferred.toTypedArray() else emptyArray()
        val boost = if (fav.isEmpty()) "" else {
            "CASE WHEN c.id IN (" + preferred.joinToString(",") { "?" } + ") THEN 0 ELSE 1 END, "
        }
        val page = arrayOf(limit.toString(), offset.toString())
        if (key.isEmpty()) {
            return rows(
                "SELECT $COLUMNS FROM channel c WHERE 1$scope ORDER BY ${boost}c.priority DESC, c.id LIMIT ? OFFSET ?",
                filters + fav + page
            )
        }

        // The composite term primary key supports a bounded range even for non-Latin prefixes.
        // One channel can match several spellings. Rank its best spelling before paging.
        val matches = rows(
            """SELECT $COLUMNS FROM term t CROSS JOIN channel c ON c.id=t.id
               WHERE t.k>=? AND t.k<?$scope GROUP BY c.id
               ORDER BY min(2*t.kind + CASE WHEN t.k=? THEN 0 ELSE 1 END),
                        ${boost}c.priority DESC, min(length(t.k)), c.id LIMIT ? OFFSET ?""",
            arrayOf(key, key + END) + filters + arrayOf(key) + fav + page
        )
        if (matches.isNotEmpty() || key.length !in 5..96) return matches
        if (offset > 0 && db.rawQuery(
                "SELECT 1 FROM term t CROSS JOIN channel c ON c.id=t.id WHERE t.k>=? AND t.k<?$scope LIMIT 1",
                arrayOf(key, key + END) + filters
            ).use { it.moveToFirst() }) return emptyList()

        if (correctAlias) StationAliases.correction(key)?.let { alias ->
            return find(query.copy(name = alias),filter,limit,offset,saved,false)
        }
        // Run typo correction only after a miss. Never walk the entire dictionary on a TV box.
        val prefix = key.take(2)
        val fuzzyArgs = arrayOf(prefix, prefix + END, key) + filters
        return db.rawQuery(
            """SELECT $COLUMNS, t.k FROM term t CROSS JOIN channel c ON c.id=t.id
               WHERE t.k>=? AND t.k<? AND abs(length(t.k)-length(?))<=1$scope
               ORDER BY t.kind, c.priority DESC, c.id LIMIT 256""", fuzzyArgs
        ).use { cursor ->
            val seen = hashSetOf<String>()
            buildList {
                while (size < limit && cursor.moveToNext()) {
                    if (!SearchKey.withinOneEdit(key, cursor.getString(6))) continue
                    if (seen.add(cursor.getString(0)) && seen.size > offset) add(cursor.channel())
                }
            }
        }
    }

    private fun rows(sql: String, args: Array<String>): List<Channel> = db.rawQuery(sql, args).use { cursor ->
        buildList { while (cursor.moveToNext()) add(cursor.channel()) }
    }

    private fun Cursor.channel() = Channel(getString(0), getString(1), getString(2), getString(3), getString(4), getString(5))

    override fun close() = db.close()

    internal companion object {
        private const val COLUMNS = "c.id, c.name, c.fa, c.country, c.langs, c.cats"
        const val END = "\uDBFF\uDFFF" // Above every character accepted by the key normalizer.

        private fun open(file: File): SQLiteDatabase {
            val flags = SQLiteDatabase.OPEN_READONLY or SQLiteDatabase.NO_LOCALIZED_COLLATORS
            val database = SQLiteDatabase.openDatabase(file.path, null, flags)
            try {
                database.rawQuery("SELECT id FROM channel LIMIT 1", null).use {
                    if (!it.moveToFirst()) throw SQLiteException("Empty channel catalog")
                }
                return database
            } catch (e: Exception) {
                database.close()
                throw e
            }
        }

        @Synchronized
        private fun install(context: Context): SQLiteDatabase {
            val snapshot = StaticData.snapshot(context)
            if (snapshot.isFile && context.getString(R.string.mirror_url).startsWith("https://")) {
                try {
                    val candidate = open(snapshot)
                    try {
                        candidate.rawQuery(
                            "SELECT c.id,c.name,c.fa,c.country,c.langs,c.cats,c.priority,t.k,t.kind,s.url,s.feed,s.lang,s.quality,s.rank " +
                                "FROM channel c JOIN term t ON c.id=t.id JOIN stream s ON s.id=c.id LIMIT 1", null
                        ).use { if (!it.moveToFirst()) throw SQLiteException("Incomplete snapshot") }
                        return candidate
                    } catch (error: Exception) {
                        candidate.close()
                        throw error
                    }
                } catch (_: SQLiteException) {
                    snapshot.delete()
                }
            }
            val destination = location(context)
            val dir = destination.parentFile!!
            dir.listFiles()?.filter { it != destination && it.name.startsWith("channels-") && it.extension == "db" }
                ?.forEach { it.delete() }
            if (destination.isFile) {
                try {
                    return open(destination)
                } catch (_: SQLiteException) {
                    // Recover a damaged disposable copy from the original packaged asset.
                }
            }
            replace(context, destination) {}
            return open(destination)
        }

        private fun catalogState(context: Context) = context.getSharedPreferences("satellite-list-v1", 0)

        private fun location(context: Context, generation: Int = catalogState(context).getInt("generation",0)): File {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val dir = File(context.noBackupFilesDir, "catalog").apply { mkdirs() }
            val version = context.getString(R.string.live_version).filter { it.isDigit() || it == '.' }
            return File(dir, "channels-$version-" + info.lastUpdateTime + "-$generation.db")
        }

        @Synchronized
        internal fun installedGeneration(context: Context): String? = location(context).takeIf { it.isFile }?.name

        @Synchronized
        internal fun resetCatalog(context: Context) {
            val old = location(context)
            check(catalogState(context).edit().remove("generation").commit())
            if (old != location(context)) old.delete()
        }

        /** Always stage from the APK so retired supplemental entries cannot accumulate. */
        @Synchronized
        internal fun supplement(context: Context, digest: String, stop: () -> Boolean,
                                populate: (SQLiteDatabase) -> Unit): Boolean {
            check(!context.getString(R.string.mirror_url).startsWith("https://"))
            val destination = location(context)
            if (destination.isFile && open(destination).use {
                it.rawQuery("SELECT 1 FROM provenance WHERE source='supplement' AND sha256=?", arrayOf(digest))
                    .use { rows -> rows.moveToFirst() }
            }) return false
            // A reader can keep the old SQLite file open until the next idle grid.
            val generation = catalogState(context).getInt("generation",0) + 1
            val next = location(context, generation)
            replace(context, next) { tmp ->
                val flags = SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS
                SQLiteDatabase.openDatabase(tmp.path, null, flags).use { db ->
                    db.beginTransaction()
                    try {
                        populate(db)
                        db.execSQL("INSERT OR REPLACE INTO provenance VALUES('supplement',?)", arrayOf(digest))
                        db.setTransactionSuccessful()
                    } finally { db.endTransaction() }
                }
                check(!stop())
            }
            check(catalogState(context).edit().putInt("generation",generation).commit())
            destination.delete()
            return true
        }

        private fun replace(context: Context, destination: File, prepare: (File) -> Unit) {
            val dir = destination.parentFile!!
            val tmp = File.createTempFile("install-", ".tmp", dir)
            try {
                context.assets.open("catalog.db").use { input ->
                    tmp.outputStream().use { output ->
                        input.copyTo(output, 64 * 1024)
                        output.fd.sync()
                    }
                }
                prepare(tmp)
                Files.move(tmp.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING)
            } finally {
                SQLiteDatabase.deleteDatabase(tmp)
            }
        }
    }
}

internal object SearchKey {
    // Keep in sync with the Python catalog builder. The original spelling remains available for display.
    fun normalize(input: String): String = buildString {
        val text = Normalizer.normalize(input, Normalizer.Form.NFKC).lowercase(Locale.ROOT)
        var index = 0
        while (index < text.length) {
            val code = text.codePointAt(index)
            index += Character.charCount(code)
            when (code) {
                'ـ'.code -> continue
                'ي'.code, 'ى'.code -> append('ی')
                'ك'.code -> append('ک')
                'آ'.code, 'أ'.code, 'إ'.code -> append('ا')
                in '۰'.code..'۹'.code -> append(code - '۰'.code)
                in '٠'.code..'٩'.code -> append(code - '٠'.code)
                else -> if (code == '+'.code || Character.isLetterOrDigit(code)) appendCodePoint(code)
            }
        }
    }

    /** One insertion, deletion, substitution or adjacent swap. Digits and '+' distinguish services. */
    fun withinOneEdit(a: String, b: String): Boolean {
        if (a.length > b.length) return withinOneEdit(b, a)
        if (b.length - a.length > 1) return false
        var i = 0
        while (i < a.length && a[i] == b[i]) i++
        if (i == b.length) return true
        if (b[i].isDigit() || b[i] == '+') return false
        if (a.length < b.length) return a.regionMatches(i, b, i + 1, a.length - i)
        if (a[i].isDigit() || a[i] == '+') return false
        if (a.regionMatches(i + 1, b, i + 1, a.length - i - 1)) return true
        return i + 1 < a.length && a[i] == b[i + 1] && a[i + 1] == b[i] &&
            a.regionMatches(i + 2, b, i + 2, a.length - i - 2)
    }
}
