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
            now in start until end -> liveText("اکنون", "Now")
            today == local.toLocalDate() -> liveText("امروز", "Today")
            today.plusDays(1) == local.toLocalDate() -> liveText("فردا", "Tomorrow")
            else -> local.format(day)
        }
        return "$prefix ${local.format(time)}  ·  $title"
    }

    private companion object {
        val time = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
        val day get() = DateTimeFormatter.ofPattern("EEEE", LiveLanguage.locale)
    }
}

/** All file access belongs on a worker. An import never holds the catalog open during parsing. */
internal class Guide(context: Context, private val region: String? = null) {
    private val app = context.applicationContext
    init { require(region == null || region in setOf("persiana","domestic","satellite","bundle","regional","extra0","extra1","extra2") || Regex("[a-z]{2}").matches(region)) }
    private val file get() = File(app.noBackupFilesDir, if (region == null) "guide-v1.db" else "auto-guide-$region.db")

    fun installed(): Boolean = file.isFile

    /** One grouped query after a successful bundle check, never on a UI tick. */
    fun bundleInterval(now:Long):Long = runCatching {
        SQLiteDatabase.openDatabase(file.path,null,SQLiteDatabase.OPEN_READONLY).use { db ->
            db.rawQuery("""SELECT count(*),sum(CASE WHEN last<=? THEN 1 ELSE 0 END)
                FROM (SELECT max(stop) AS last FROM guide GROUP BY id)""",
                arrayOf((now+4*HOUR_MS).toString())).use { row ->
                check(row.moveToFirst())
                guideInterval(row.getInt(0),row.getInt(1))
            }
        }
    }.getOrDefault(4*HOUR_MS)
    fun available() = installed() || autoFiles(app).isNotEmpty()
    fun updatedAt() = maxOf(file.lastModified(),autoFiles(app).firstOrNull()?.lastModified() ?: 0L)

    /** Last local import that actually supplied this station. Retained rows keep their original stamp. */
    fun receivedAt(id:String):Long {
        var latest=0L
        readAll { db ->
            if (db.version>=1) {
                db.rawQuery("SELECT received FROM arrivals WHERE id=?",arrayOf(id)).use { cursor ->
                    if(cursor.moveToFirst()) latest=maxOf(latest,cursor.getLong(0))
                }
            }
            false
        }
        return latest
    }

    fun clear() {
        synchronized(writer) { Files.deleteIfExists(file.toPath()) }
    }

    private fun readAll(read: (SQLiteDatabase) -> Boolean) {
        // Old automatic IRIB exports contain delayed archive rows with unreliable offsets.
        val extra = autoFiles(app).filterNot { it.name == "auto-guide-rb.db" }.sortedBy { when (it.name) {
            "auto-guide-ii.db","auto-guide-persiana.db","auto-guide-domestic.db" -> 0
            "auto-guide-satellite.db" -> 1
            "auto-guide-bundle.db" -> 2
            "auto-guide-fa.db" -> 3
            else -> 4
        } }
        for (source in (listOf(file) + extra).distinct()) {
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
                val prior = result[channelId].orEmpty()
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
                val merged = mergeGuide(prior,programmes,size)
                if (merged.isNotEmpty()) result[channelId] = merged
            }
            false
        }
        return result
    }

    internal fun mergeGuide(first:List<Programme>, second:List<Programme>, size:Int):List<Programme> {
        if (second.isEmpty()) return first
        val accepted = first.toMutableList()
        second.forEach { item ->
            if (first.none { it.start < item.end && item.start < it.end }) accepted.add(item)
        }
        return accepted.sortedBy { it.start }.take(size)
    }

    // The station list should not disappear behind hundreds of short programmes on a single channel.
    /** Count by stable ID across local tables, without network probes or per-channel guide queries. */
    fun coverage(catalog: Catalog, links: Refresh, now: Long): String {
        val stations = catalog.search("", "fas", 2048)
        val ids = stations.mapTo(hashSetOf()) { it.id }
        val fresh = hashSetOf<String>()
        val expired = hashSetOf<String>()
        val live = hashSetOf<String>()
        val next = hashSetOf<String>()
        readAll { db ->
            db.rawQuery("""SELECT id,max(stop),
                max(CASE WHEN start<=? AND stop>? THEN 1 ELSE 0 END),
                max(CASE WHEN start>? THEN 1 ELSE 0 END)
                FROM guide GROUP BY id""",Array(3){now.toString()}).use { rows ->
                while (rows.moveToNext()) {
                    val id = rows.getString(0)
                    if (id in ids) {
                        if (rows.getLong(1) > now) fresh.add(id) else expired.add(id)
                        if (rows.getInt(2)>0) live.add(id)
                        if (rows.getInt(3)>0) next.add(id)
                    }
                }
            }
            false
        }
        expired.removeAll(fresh)
        val backups = stations.count { c ->
            links.sources(c.id,catalog.sources(c.id))
                .groupBy { it.lang to it.feed }.values.any { group -> group.distinctBy { it.url }.size > 1 }
        }
        return liveText("فارسی ", "Persian ") + ids.size + liveText("   ·   دارای جدول ", "   ·   With guide ") + fresh.size + liveText("   ·   اکنون ", "   ·   Now ") + live.size +
            liveText("   ·   اکنون و بعدی ", "   ·   Now & next ") + live.count { it in next } + liveText("   ·   منقضی ", "   ·   Expired ") + expired.size +
            liveText("   ·   پشتیبان عمومی ", "   ·   Backups ") + backups
    }

    fun stations(now:Long, until:Long=Long.MAX_VALUE):List<String> {
        val found = linkedMapOf<String,Long>()
        readAll { db ->
            db.rawQuery("SELECT id,min(start) FROM guide WHERE stop>? AND start<? GROUP BY id ORDER BY 2,id LIMIT 2048",
                arrayOf(now.toString(),until.toString())).use { rows ->
                while (rows.moveToNext()) {
                    val id = rows.getString(0)
                    found[id] = minOf(found[id] ?: Long.MAX_VALUE,rows.getLong(1))
                }
            }
            false
        }
        return found.keys.sortedBy { found[it] }
    }

    fun picks(mode:GuideMode, intent:ProgrammeQuery, now:Long, keys:Set<String>? = null):Map<String,List<Programme>> {
        val until = mode.until(now)
        val after=if(mode==GuideMode.TONIGHT) mode.evening(now) else now
        val results = linkedMapOf<String,MutableList<Programme>>()
        val limit = if (mode == GuideMode.FILMS) now - 10*60_000 else now - 24*HOUR_MS
        readAll { db ->
            db.rawQuery("""SELECT id,title,start,stop FROM guide WHERE stop>? AND start>=? AND start<?
                ORDER BY start,id LIMIT 8192""",arrayOf(after.toString(),limit.toString(),until.toString())).use { rows ->
                while (rows.moveToNext()) {
                    val id = rows.getString(0)
                    if (keys != null && id !in keys) continue
                    val existing = results[id]
                    if (existing == null && results.size >= 512) continue
                    val event = Programme(rows.getString(1),rows.getLong(2),rows.getLong(3))
                    if ((mode!=GuideMode.TONIGHT && !mode.accept(event,now)) ||
                        ((intent.terms.isNotEmpty() || intent.period!=null || intent.liveOnly) && !intent.matches(event,now))) continue
                    val entries = results.getOrPut(id) { mutableListOf() }
                    if (entries.none { event.start < it.end && event.end > it.start }) {
                        entries.add(event)
                        entries.sortBy { it.start }
                        if (entries.size > 3) entries.removeAt(3)
                    }
                }
            }
            false
        }
        return results.entries.sortedBy { it.value.first().start }.associate { it.key to it.value }
    }

    fun discover(intent: ProgrammeQuery, now:Long):List<Pair<String,Programme>> {
        if (intent.liveOnly) {
            // Read current titles once per file. The viewer's own schedule wins even
            // when the competing automatic title would have matched the keyword.
            val seen = HashSet<String>()
            val hits = ArrayList<Pair<String,Programme>>()
            readAll { db ->
                db.rawQuery("SELECT id,title,start,stop FROM guide WHERE start<=? AND stop>? ORDER BY id,start DESC LIMIT 2048",
                    arrayOf(now.toString(),now.toString())).use { rows ->
                    while (hits.size < 256 && rows.moveToNext()) {
                        val id = rows.getString(0)
                        if (!seen.add(id)) continue
                        val title = rows.getString(1)
                        val p = Programme(title,rows.getLong(2),rows.getLong(3))
                        if (intent.matches(p,now)) hits.add(id to p)
                    }
                }
                hits.size >= 256
            }
            return hits
        }
        val seeds = intent.terms.ifEmpty { listOf("") }
        val range = intent.window(now)
        return seeds.asSequence().flatMap { search(it,256,now,intent.liveOnly,range).asSequence() }
            .filter { intent.matches(it.second,now) }
            .distinctBy { it.first to it.second.start }.sortedBy { it.second.start }.take(256).toList()
    }

    fun search(query: String, limit: Int = 48, now: Long = System.currentTimeMillis(), liveOnly:Boolean=false,
               range:LongRange = now..Long.MAX_VALUE): List<Pair<String,Programme>> {
        val cap = limit.coerceIn(0,256)
        if (cap == 0) return emptyList()
        val result = mutableListOf<Pair<String,Programme>>()
        val key = query.trim().take(96).replace('ي','ی').replace('ك','ک')
        readAll { db ->
            db.rawQuery(
                """SELECT id,title,start,stop FROM guide WHERE stop>? AND start<=? AND
                   (?='' OR instr(lower(replace(replace(title,'ي','ی'),'ك','ک')), lower(?)) > 0)
                   ORDER BY start,id LIMIT ?""",
                arrayOf(maxOf(now,range.first).toString(),(if(liveOnly) minOf(now,range.last) else range.last).toString(),
                    key,key,cap.toString())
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
            val horizon = now + DeviceProfile.of(app).guideHours * HOUR_MS
            val count = input.use {
                checkActive()
                SQLiteDatabase.deleteDatabase(tmp)
                val channels = GuideChannels(app, ::checkActive, region)
                SQLiteDatabase.openOrCreateDatabase(tmp, null).use { db ->
                    db.disableWriteAheadLogging()
                    db.execSQL("CREATE TABLE guide(id TEXT, start INTEGER, stop INTEGER, title TEXT, PRIMARY KEY(id,start)) WITHOUT ROWID")
                    val retain = region in setOf("rb","domestic","satellite","persiana","fa","bundle","regional") && file.isFile
                    if (retain) db.execSQL("ATTACH DATABASE ? AS previous",arrayOf(file.absolutePath))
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
                                    if (region != null && start >= horizon) return@readGuide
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
                        db.execSQL("CREATE TABLE arrivals(id TEXT PRIMARY KEY,received INTEGER) WITHOUT ROWID")
                        db.execSQL("INSERT INTO arrivals SELECT DISTINCT id,? FROM guide",arrayOf(now))
                        db.version=1
                        // Preserve gaps in partial day feeds. No expired or conflicting row may return.
                        if (retain && size < 50_000) {
                            checkActive()
                            db.execSQL("""INSERT OR IGNORE INTO main.guide(id,start,stop,title)
                                SELECT old.id, old.start, old.stop, old.title FROM previous.guide old
                                WHERE old.stop>? AND old.start<? AND NOT EXISTS (
                                    SELECT 1 FROM main.guide fresh WHERE fresh.id=old.id
                                    AND fresh.start < old.stop AND fresh.stop > old.start)
                                ORDER BY old.start LIMIT ?""",arrayOf(now,horizon,50_000L-size))
                            val stamped=db.rawQuery("PRAGMA previous.user_version",null).use { it.moveToFirst() && it.getInt(0)>=1 }
                            if(stamped) db.execSQL("""INSERT OR IGNORE INTO main.arrivals
                                SELECT id,received FROM previous.arrivals WHERE id IN (SELECT id FROM main.guide)""")
                        }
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
                val budget = 20 * 1024 * 1024L
                require(tmp.length() <= budget)
                var bytes = tmp.length()
                var files = 1
                val keep = autoFiles(app).filter { it != file }.sortedByDescending { it.name in setOf("auto-guide-bundle.db","auto-guide-regional.db","auto-guide-fa.db","auto-guide-ii.db","auto-guide-persiana.db","auto-guide-rb.db","auto-guide-domestic.db","auto-guide-satellite.db","auto-guide-extra0.db","auto-guide-extra1.db","auto-guide-extra2.db") }
                for (other in keep) {
                    if (files >= 12 || bytes + other.length() > budget || now - other.lastModified() > 96*HOUR_MS)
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
            // No accepted event can end later than 72 hours plus one day after import.
            if (autoFiles(app).none { now-it.lastModified() > 96*HOUR_MS }) return
            synchronized(writer) {
                autoFiles(app).filter { now-it.lastModified() > 96*HOUR_MS }.forEach { it.delete() }
            }
        }
    }
}

internal class LimitedInput(input: InputStream, val checkActive: () -> Unit, mib: Int = 16, bytes: Int = mib * 1024 * 1024) : FilterInputStream(input) {
    private var remaining = bytes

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
    private var domestic = emptyMap<String,String>()

    init {
        Playlist(context).collectGuideIds(ids)
        if (region in setOf("domestic","satellite","persiana","ii","bundle")) {
            Catalog(context).use { catalog -> ids.addAll(catalog.guideKeys()) }
        } else if (region == "rb") {
            mapped.putAll(RadioTelevision.ids(context))
        } else Catalog(context).use { catalog ->
            if (region == null || region in setOf("fa","regional","extra0","extra1","extra2")) {
                domestic = catalog.broadcastKeys()
                for ((slug,id) in domestic) {
                    index("IRIB $slug",id)
                    index("Telewebion $slug",id)
                }
            }
            for (offset in 0 until catalog.count() step 256) {
                checkActive()
                for (row in catalog.search("", "", 256, offset)) {
                    ids.add(row.id)
                    if (region != null && region != "fa" && region !in setOf("regional","extra0","extra1","extra2") && !row.country.equals(region,true)) continue
                    index(row.name, row.id)
                    if (row.fa.isNotEmpty()) index(row.fa, row.id)
                    if (row.country=="IR" && row.fa.startsWith("شبکه ") && domestic.isNotEmpty()) {
                        val name = row.fa.removePrefix("شبکه ")
                        index("شبکه استانی $name",row.id)
                        index("سیمای $name",row.id)
                    }
                }
            }
        }
    }

    var broadcastNames = region == "rb"
        private set

    // Raw broadcaster keys (like tv3) are ambiguous in a worldwide guide. Trust them only
    // for the known export or when the user-supplied file names the broadcaster explicitly.
    fun source(generator:String?) {
        if (domestic.isNotEmpty() && generator=="IRIB Extractor by @kgkaku") {
            broadcastNames = true
            mapped.putAll(domestic)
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
        if (broadcastNames) return
        val normalized = keyOf(name)
        if (normalized in genericNames) return
        val found = names[normalized] ?: run {
            if (domestic.isEmpty()) return
            val stripped = name.trim().replace(qualitySuffix,"")
            val id = names[keyOf(stripped)] ?: return
            if (id !in domestic.values) return
            id
        }
        val old = mapped[key]
        mapped[key] = if (old == null || old == found) found else ""
    }

    fun match(key: String): String? {
        if (key in ids) return key
        val slug = if (domestic.isNotEmpty() && key.startsWith("telewebion:",true))
            domestic[key.substringAfter(':').lowercase(Locale.ROOT)] else null
        val named = mapped[key] ?: return slug
        return named.takeIf { it.isNotEmpty() && (slug==null || slug==it) }
    }

    private companion object {
        val qualitySuffix = Regex("""\s+(?:FHD|HD|SD|1080p|720p|576p)$""",RegexOption.IGNORE_CASE)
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
    val preferred = LiveLanguage.locale.language
    var preferredTitle = false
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
                        channels.source(attr("generator-info-name"))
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
                        preferredTitle = attr("lang")?.substringBefore('-')?.lowercase(Locale.ROOT) == preferred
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
                    "title","sub-title" -> if (id != null && text.isNotBlank() &&
                        (if (channels.broadcastNames) parser.name == "sub-title" else parser.name == "title" && (title.isEmpty() || preferredTitle))) {
                        for (i in text.indices) {
                            val c = text[i]
                            if (c.isISOControl() || c in '\u202a'..'\u202e' || c in '\u2066'..'\u2069') text[i] = ' '
                        }
                        title = text.toString().trim().ifBlank { title }
                    }
                }
                2 -> if (id != null && title.isNotBlank()) save(id, start, end, title)
            }
        }
    }
    require(root && complete)
}
