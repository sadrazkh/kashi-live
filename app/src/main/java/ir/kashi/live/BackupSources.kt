package ir.kashi.live

import java.io.BufferedReader

/** The signed APK contains only paths selected by the offline importer. No remote playlist parsing. */
internal class BackupSources(input: BufferedReader) {
    private data class Row(val anchor: String, val source: Source)
    private val byId = mutableMapOf<String,MutableList<Row>>()

    init {
        input.forEachLine { line ->
            val fields = line.split('\t')
            if (fields.size == 6) {
                val source = Source(fields[5],fields[2],fields[3],fields[4])
                byId.getOrPut(fields[0]) { ArrayList() }.add(Row(fields[1],source))
            }
        }
    }

    fun keys() = byId.keys.toSet()

    fun append(id: String, original: List<Source>): List<Source> {
        val rows = byId[id] ?: return original
        if (original.isEmpty() || original.size >= 5) return original
        val result = original.toMutableList()
        for ((anchor,source) in rows) {
            // A replacement catalog may retire a station, origin or edition.
            if (original.none { it.url == anchor && it.feed == source.feed && it.lang == source.lang }) continue
            if (result.none { it.url == source.url }) result.add(source)
            if (result.size == 5) break
        }
        return result
    }
}
