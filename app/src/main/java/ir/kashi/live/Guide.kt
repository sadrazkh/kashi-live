package ir.kashi.live

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.io.InterruptedIOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale
import java.util.zip.GZIPInputStream

internal data class Programme(val title: String, val start: Long, val end: Long) {
    fun label(now: Long = System.currentTimeMillis()): String {
        val zone = ZoneId.systemDefault()
        val local = Instant.ofEpochMilli(start).atZone(zone)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val prefix = when {
            now in start until end -> "اکنون"
            today == local.toLocalDate() -> "امروز"
            today.plusDays(1) == local.toLocalDate() -> "فردا"
            else -> local.format(day)
        }
        return "$prefix ${local.format(time)}  ·  $title"
    }

    private companion object {
        val time = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
        val day = DateTimeFormatter.ofPattern("EEEE", Locale("fa"))
    }
}

/** All file access belongs on a worker. An import never holds the catalog open during parsing. */
internal class Guide(context: Context, private val region: String? = null) {
    private val app = context.applicationContext
    init { require(region == null || Regex("[a-z]{2}").matches(region)) }
    private val file get() = File(app.noBackupFilesDir, if (region == null) "guide-v1.db" else "auto-guide-$region.db")

    fun installed(): Boolean = file.isFile
    fun available() = installed() || autoFiles(app).isNotEmpty()

    fun clear() {
        synchronized(writer) { Files.deleteIfExists(file.toPath()) }
    }

    private fun readAll(read: (SQLiteDatabase) -> Boolean) {
        for (source in (listOf(file) + autoFiles(app)).distinct()) {
            if (!source.isFile) continue
            val done = runCatching {
                SQLiteDatabase.openDatabase(source.path,null,SQLiteDatabase.OPEN_READONLY).use(read)
            }.getOrDefault(false)
            if (done) break
        }
    }

    fun schedule(channelId: String, now: Long = System.currentTimeMillis()): List<Programme> =
        lookup(listOf(channelId),now,12)[channelId].orEmpty()

    fun nowNext(ids: List<String>, now: Long = System.currentTimeMillis()) = lookup(ids,now,2)

    private fun lookup(ids: List<String>, now: Long, size: Int): Map<String,List<Programme>> {
        if (ids.isEmpty()) return emptyMap()
        val result = mutableMapOf<String,List<Programme>>()
        val unique = ids.distinct()
        readAll { db ->
            for (channelId in unique) {
                if (channelId in result) continue
                val instant = now.toString()
                val programmes = db.rawQuery(
                    """SELECT title,start,stop FROM guide WHERE id=? AND start>=COALESCE(
                       (SELECT max(start) FROM guide WHERE id=? AND start<=? AND stop>?),?)
                       AND stop>? ORDER BY start LIMIT $size""",
                    arrayOf(channelId, channelId, instant, instant, instant, instant)
                ).use { rows ->
                    buildList {
                        while (rows.moveToNext()) add(Programme(rows.getString(0), rows.getLong(1), rows.getLong(2)))
                    }
                }
                if (programmes.isNotEmpty()) result[channelId] = programmes
            }
            result.size == unique.size
        }
        return result
    }

    fun search(query: String, limit: Int = 48, now: Long = System.currentTimeMillis()): List<Pair<String,Programme>> {
        val cap = limit.coerceIn(0,256)
        if (cap == 0) return emptyList()
        val result = mutableListOf<Pair<String,Programme>>()
        val key = query.trim().take(96).replace('ي','ی').replace('ك','ک')
        readAll { db ->
            db.rawQuery(
                """SELECT id,title,start,stop FROM guide WHERE stop>? AND
                   (?='' OR instr(lower(replace(replace(title,'ي','ی'),'ك','ک')), lower(?)) > 0)
                   ORDER BY start,id LIMIT ?""",
                arrayOf(now.toString(),key,key,cap.toString())
            ).use { cursor ->
                while (cursor.moveToNext()) result.add(cursor.getString(0) to
                    Programme(cursor.getString(1),cursor.getLong(2),cursor.getLong(3)))
            }
            false
        }
        return result.distinctBy { it.first to it.second.start }.sortedBy { it.second.start }.take(cap)
    }

    fun replace(
        input: InputStream,
        now: Long = System.currentTimeMillis(),
        cancelled: () -> Boolean = { false }
    ): Int = synchronized(writer) {
        fun checkActive() {
            if (cancelled() || Thread.currentThread().isInterrupted) throw InterruptedIOException()
        }
        val tmp = File(app.noBackupFilesDir, "guide-staging.db")
        try {
            val count = input.use {
                checkActive()
                SQLiteDatabase.deleteDatabase(tmp)
                val channels = GuideChannels(app, ::checkActive, region)
                SQLiteDatabase.openOrCreateDatabase(tmp, null).use { db ->
                    db.disableWriteAheadLogging()
                    db.execSQL("CREATE TABLE guide(id TEXT, start INTEGER, stop INTEGER, title TEXT, PRIMARY KEY(id,start)) WITHOUT ROWID")
                    db.beginTransaction()
                    try {
                        db.compileStatement("INSERT OR IGNORE INTO guide VALUES(?,?,?,?)").use { statement ->
                            val stream = LimitedInput(input, ::checkActive, if (region == null) 16 else 4).buffered()
                            stream.mark(2)
                            val gzipped = stream.read() == 0x1f && stream.read() == 0x8b
                            stream.reset()
                            val xml = if (gzipped) LimitedInput(GZIPInputStream(stream), ::checkActive) else stream
                            xml.use {
                                readGuide(it, now, channels) { id, start, stop, title ->
                                    if (region != null && start >= now + 48 * HOUR_MS) return@readGuide
                                    statement.bindString(1, id)
                                    statement.bindLong(2, start)
                                    statement.bindLong(3, stop)
                                    statement.bindString(4, title)
                                    statement.execute()
                                }
                            }
                        }
                        val size = db.compileStatement("SELECT count(*) FROM guide").use { it.simpleQueryForLong().toInt() }
                        require(size > 0)
                        db.setTransactionSuccessful()
                        size
                    } finally {
                        db.endTransaction()
                    }
                }
            }
            checkActive()
            val expired = mutableListOf<File>()
            if (region != null) {
                val budget = 15 * 1024 * 1024L
                require(tmp.length() <= budget)
                var bytes = tmp.length()
                var files = 1
                val keep = autoFiles(app).filter { it != file }.sortedByDescending { it.name == "auto-guide-fa.db" }
                for (other in keep) {
                    if (files >= 4 || bytes + other.length() > budget || now - other.lastModified() > 72*HOUR_MS)
                        expired.add(other)
                    else {
                        bytes += other.length()
                        files++
                    }
                }
            }
            checkActive()
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            expired.forEach { it.delete() }
            count
        } finally {
            SQLiteDatabase.deleteDatabase(tmp)
        }
    }

    companion object {
        private val writer = Any()
        fun prune(app: Context, now: Long) {
            // No accepted event can end later than 48 hours plus one day after import.
            if (autoFiles(app).none { now-it.lastModified() > 72*HOUR_MS }) return
            synchronized(writer) {
                autoFiles(app).filter { now-it.lastModified() > 72*HOUR_MS }.forEach { it.delete() }
            }
        }
    }
}

private class LimitedInput(input: InputStream, val checkActive: () -> Unit, mib: Int = 16) : FilterInputStream(input) {
    private var remaining = mib * 1024 * 1024

    override fun read(): Int {
        checkActive()
        return super.read().also { if (it >= 0) require(--remaining >= 0) }
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        checkActive()
        return super.read(b, off, len).also {
            if (it > 0) {
                remaining -= it
                require(remaining >= 0)
            }
        }
    }
}

private class GuideChannels(context: Context, checkActive: () -> Unit, private val region: String?) {
    private val ids = HashSet<String>()
    private val names = HashMap<String, String>()
    private val mapped = HashMap<String, String>()

    init {
        Playlist(context).collectGuideIds(ids)
        Catalog(context).use { catalog ->
            for (offset in 0 until catalog.count() step 256) {
                checkActive()
                for (row in catalog.search("", "", 256, offset)) {
                    ids.add(row.id)
                    if (region != null && region != "fa" && !row.country.equals(region,true)) continue
                    index(row.name, row.id)
                    if (row.fa.isNotEmpty()) index(row.fa, row.id)
                }
            }
        }
    }

    private fun keyOf(value: String): String {
        if (region != "tr") return SearchKey.normalize(value)
        val local = value.trim().replace(turkishSuffix, "").replace('ı', 'i')
        return SearchKey.normalize(java.text.Normalizer.normalize(local,java.text.Normalizer.Form.NFKD))
    }

    private fun index(value: String, id: String) {
        val key = keyOf(value)
        if (key.isEmpty()) return
        val existing = names[key]
        names[key] = if (existing == null || existing == id) id else ""
    }

    fun alias(key: String, name: String) {
        val normalized = keyOf(name)
        if (normalized in genericNames) return
        val found = names[normalized] ?: return
        val old = mapped[key]
        mapped[key] = if (old == null || old == found) found else ""
    }

    fun match(key: String): String? = if (key in ids) key else mapped[key]?.takeIf { it.isNotEmpty() }

    private companion object {
        val turkishSuffix = Regex("""\s+(?:F?HD|SD)$""", RegexOption.IGNORE_CASE)
        val genericNames = setOf("family", "series", "cinema", "news", "sports", "music", "kids", "movies")
    }
}

private val stampPattern = Regex("""([0-9]{12}(?:[0-9]{2})?)\s*(Z|UTC|GMT|[+-][0-9]{2}:?[0-9]{2})?""")
private val stampFormat = DateTimeFormatter.ofPattern("uuuuMMddHHmmss", Locale.ROOT)
    .withResolverStyle(ResolverStyle.STRICT)

private fun stamp(raw: String?): Long? {
    if (raw == null || raw.length > 40) return null
    val match = stampPattern.matchEntire(raw.trim()) ?: return null
    val offset = match.groupValues[2]
    return try {
        val zone = if (offset.startsWith('+') || offset.startsWith('-')) ZoneOffset.of(offset) else ZoneOffset.UTC
        LocalDateTime.parse(match.groupValues[1].padEnd(14, '0'), stampFormat).toInstant(zone).toEpochMilli()
    } catch (_: DateTimeException) {
        null
    }
}

private fun readGuide(
    input: InputStream,
    now: Long,
    channels: GuideChannels,
    save: (String, Long, Long, String) -> Unit
) {
    val parser = Xml.newPullParser()
    parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL, false)
    parser.setInput(input, null)
    var root = false
    var complete = false
    var channelCount = 0
    var entries = 0
    var key = ""
    var id: String? = null
    var start = 0L
    var end = 0L
    var title = ""
    var persian = false
    val text = StringBuilder()
    fun attr(name: String) = parser.getAttributeValue(null, name)
    fun channelKey(name: String) = attr(name)?.trim()?.takeIf { it.length in 1..160 }.orEmpty()

    while (true) {
        when (parser.nextToken()) {
            XmlPullParser.END_DOCUMENT -> break
            XmlPullParser.DOCDECL -> require(parser.text.trim() == "tv SYSTEM \"xmltv.dtd\"")
            XmlPullParser.START_TAG -> {
                require(parser.depth <= 12 && parser.attributeCount <= 48)
                when (parser.depth) {
                    1 -> {
                        require(!root && parser.name == "tv")
                        root = true
                    }
                    2 -> {
                        key = ""
                        id = null
                        when (parser.name) {
                            "channel" -> {
                                require(++channelCount <= 12_000)
                                key = channelKey("id")
                            }
                            "programme" -> {
                                require(++entries <= 50_000)
                                val channel = channels.match(channelKey("channel")) ?: continue
                                start = stamp(attr("start")) ?: continue
                                end = stamp(attr("stop")) ?: continue
                                if (end <= now || end <= start || end - start > 86_400_000L ||
                                    start >= now + 7 * 86_400_000L) continue
                                id = channel
                                title = ""
                            }
                        }
                    }
                    3 -> {
                        text.setLength(0)
                        persian = attr("lang")?.substringBefore('-')?.lowercase(Locale.ROOT) == "fa"
                    }
                }
            }
            XmlPullParser.TEXT, XmlPullParser.CDSECT, XmlPullParser.ENTITY_REF -> {
                val value = requireNotNull(parser.text)
                require(value.length <= 65_536)
                if (parser.depth == 3 && text.length < 160) text.append(value, 0, minOf(value.length, 160 - text.length))
            }
            XmlPullParser.END_TAG -> when (parser.depth) {
                1 -> complete = parser.name == "tv"
                3 -> when (parser.name) {
                    "display-name" -> if (key.isNotEmpty()) channels.alias(key, text.toString())
                    "title" -> if (id != null && (title.isEmpty() || persian) && text.isNotBlank()) {
                        for (i in text.indices) {
                            val c = text[i]
                            if (c.isISOControl() || c in '\u202a'..'\u202e' || c in '\u2066'..'\u2069') text[i] = ' '
                        }
                        title = text.toString().trim()
                    }
                }
                2 -> if (id != null && title.isNotBlank()) save(id, start, end, title)
            }
        }
    }
    require(root && complete)
}
