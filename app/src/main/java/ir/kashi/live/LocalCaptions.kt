package ir.kashi.live

import java.io.FilterInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.InterruptedIOException

/** Immutable, seekable plain text. Each lane holds non-overlapping cues sorted by start. */
internal class LocalCaptions private constructor(private val lanes: List<List<Cue>>) {
    private class Cue(val start: Long, val end: Long, val text: String)

    fun textAt(positionMs: Long): String? {
        var result: String? = null
        for (i in lanes.indices) {
            val lane = lanes[i]
            var low = 0
            var high = lane.size
            while (low < high) {
                val mid = (low + high) ushr 1
                if (lane[mid].start <= positionMs) low = mid + 1 else high = mid
            }
            if (low == 0) continue
            val cue = lane[low - 1]
            if (positionMs < cue.end)
                result = if (result == null) cue.text else result + "\n" + cue.text
        }
        return result
    }

    companion object {
        private const val MAX_BYTES = 1024 * 1024
        private const val MAX_CUES = 5000
        private val timestamp = Regex("""(?:([0-9]{1,3}):)?([0-5][0-9]):([0-5][0-9])[.,]([0-9]{3})""")
        private val tags = Regex("""</?[a-zA-Z][^<>]{0,120}>|<[0-9:.]{1,20}>""")

        private fun millis(value: String): Long? {
            val match = timestamp.matchEntire(value) ?: return null
            val (h, m, s, ms) = match.destructured
            return (h.toLongOrNull() ?: 0L) * 3600000L + m.toLong() * 60000L +
                s.toLong() * 1000L + ms.toLong()
        }

        private fun plain(value: String): String {
            return tags.replace(value, "").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&nbsp;", " ").replace("&amp;", "&").trim()
        }

        /** The caller keeps ownership of the stream. Run on a worker before replacing any active file. */
        fun parse(input: InputStream): LocalCaptions {
            val bounded = object : FilterInputStream(input) {
                var left = MAX_BYTES
                override fun read(b: ByteArray, off: Int, len: Int): Int {
                    if (Thread.currentThread().isInterrupted) throw InterruptedIOException()
                    val n = super.read(b, off, minOf(len, left + 1))
                    if (n > 0) left -= n
                    require(left >= 0)
                    return n
                }
            }
            val reader = InputStreamReader(bounded, Charsets.UTF_8.newDecoder()).buffered()
            fun line(): String? = reader.readLine()?.also {
                require(it.length <= 2048 && '\u0000' !in it)
            }
            var first = line()?.removePrefix("\uFEFF")
            val cues = ArrayList<Cue>()
            while (first != null) {
                val label = first.trim()
                if (label.isEmpty()) {
                    first = line()
                    continue
                }
                // Consume VTT metadata blocks and tolerate optional cue identifiers.
                val metadata = label == "WEBVTT" || label.startsWith("WEBVTT ") ||
                    label == "STYLE" || label == "REGION" || label == "NOTE" ||
                    label.startsWith("NOTE ") || label.startsWith("NOTE\t")
                val timing = when {
                    metadata -> ""
                    "-->" in label -> label
                    else -> line()?.trim() ?: break
                }
                if (!metadata && timing.isEmpty()) {
                    first = line()
                    continue
                }
                val start = millis(timing.substringBefore("-->", "").trim())
                val end = millis(timing.substringAfter("-->", "").trim()
                    .substringBefore(' ').substringBefore('\t'))
                val valid = start != null && end != null && start < end
                val text = StringBuilder()
                while (true) {
                    val part = line() ?: break
                    if (part.isBlank()) break
                    if (valid) {
                        val cleaned = plain(part)
                        if (cleaned.isNotEmpty()) {
                            if (text.isNotEmpty()) text.append('\n')
                            text.append(cleaned)
                            require(text.length <= 512)
                        }
                    }
                }
                if (start != null && end != null && text.isNotEmpty()) {
                    require(cues.size < MAX_CUES)
                    cues.add(Cue(start, end, text.toString()))
                }
                first = line()
            }
            require(cues.isNotEmpty())
            cues.sortBy { it.start }
            val lanes = ArrayList<MutableList<Cue>>()
            for (cue in cues) {
                val lane = lanes.firstOrNull { it.last().end <= cue.start }
                if (lane == null) {
                    require(lanes.size < 4)
                    lanes.add(arrayListOf(cue))
                } else lane.add(cue)
            }
            return LocalCaptions(lanes)
        }
    }
}
