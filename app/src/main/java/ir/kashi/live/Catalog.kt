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

    fun count(): Int = db.compileStatement("SELECT count(*) FROM channel").use {
        it.simpleQueryForLong().toInt()
    }

    fun channel(id: String): Channel? =
        db.rawQuery("SELECT $COLUMNS FROM channel c WHERE c.id=?", arrayOf(id)).use {
            if (it.moveToFirst()) it.channel() else null
        }

    fun sources(id: String): List<Source> = db.rawQuery(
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
        val key = SearchKey.normalize(query)
        if (key.isEmpty() && query.isNotBlank()) return emptyList()
        val hits = hashSetOf<String>()
        if (key.isNotEmpty()) {
            val wanted = ids.toHashSet()
            db.rawQuery("SELECT id FROM term WHERE k >= ? AND k < ?", arrayOf(key, key + END)).use {
                while (it.moveToNext() && hits.size < wanted.size) {
                    val id = it.getString(0)
                    if (id in wanted) hits.add(id)
                }
            }
            if (hits.isEmpty() && key.length in 5..96) {
                search(query, "", limit = 256).forEach { if (it.id in wanted) hits.add(it.id) }
            }
        }
        return ids.asSequence().filter { key.isEmpty() || it in hits }
            .mapNotNull(::channel).drop(offset).take(limit).toList()
    }

    fun search(query: String, filter: String, limit: Int = 60, offset: Int = 0): List<Channel> {
        require(offset >= 0 && limit >= 0)
        if (limit == 0) return emptyList()
        val key = SearchKey.normalize(query)
        val scope = when (filter) {
            "" -> ""
            "fas", "ara", "tur", "eng" -> " AND instr(',' || c.langs || ',', ',' || ? || ',') > 0"
            else -> " AND instr(',' || c.cats || ',', ',' || ? || ',') > 0"
        }
        val filters = if (filter.isEmpty()) emptyArray() else arrayOf(filter)
        val page = arrayOf(limit.toString(), offset.toString())
        if (key.isEmpty()) {
            if (query.isNotBlank()) return emptyList()
            return rows(
                "SELECT $COLUMNS FROM channel c WHERE 1$scope ORDER BY c.priority DESC, c.id LIMIT ? OFFSET ?",
                filters + page
            )
        }

        // The composite term primary key supports a bounded range even for non-Latin prefixes.
        // One channel can match several spellings. Rank its best spelling before paging.
        val matches = rows(
            """SELECT $COLUMNS FROM term t CROSS JOIN channel c ON c.id=t.id
               WHERE t.k>=? AND t.k<?$scope GROUP BY c.id
               ORDER BY min(2*t.kind + CASE WHEN t.k=? THEN 0 ELSE 1 END),
                        c.priority DESC, min(length(t.k)), c.id LIMIT ? OFFSET ?""",
            arrayOf(key, key + END) + filters + arrayOf(key) + page
        )
        if (matches.isNotEmpty() || key.length !in 5..96) return matches
        if (offset > 0 && db.rawQuery(
                "SELECT 1 FROM term t CROSS JOIN channel c ON c.id=t.id WHERE t.k>=? AND t.k<?$scope LIMIT 1",
                arrayOf(key, key + END) + filters
            ).use { it.moveToFirst() }) return emptyList()

        // Run typo correction only after a miss. Never walk the entire dictionary on a TV box.
        val prefix = key.take(3)
        val args = arrayOf(prefix, prefix + END, key) + filters
        return db.rawQuery(
            """SELECT $COLUMNS, t.k FROM term t CROSS JOIN channel c ON c.id=t.id
               WHERE t.k>=? AND t.k<? AND abs(length(t.k)-length(?))<=1$scope
               ORDER BY t.kind, c.priority DESC, c.id LIMIT 256""", args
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

    private companion object {
        const val COLUMNS = "c.id, c.name, c.fa, c.country, c.langs, c.cats"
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

        @Suppress("DEPRECATION")
        private fun install(context: Context): SQLiteDatabase {
            val info = context.packageManager.getPackageInfo(context.packageName, 0)
            val dir = File(context.noBackupFilesDir, "catalog").apply { mkdirs() }
            val destination = File(dir, "channels-${info.versionCode}-${info.lastUpdateTime}.db")
            if (destination.isFile) {
                try {
                    return open(destination)
                } catch (_: SQLiteException) {
                    // Recover a damaged disposable copy from the original packaged asset.
                }
            }
            val tmp = File.createTempFile("install-", ".tmp", dir)
            try {
                context.assets.open("catalog.db").use { input ->
                    tmp.outputStream().use { output ->
                        input.copyTo(output, 64 * 1024)
                        output.fd.sync()
                    }
                }
                Files.move(tmp.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING)
            } finally {
                tmp.delete()
            }
            val database = open(destination)
            dir.listFiles()?.filter { it != destination && it.name.startsWith("channels-") && it.extension == "db" }
                ?.forEach { it.delete() }
            return database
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
