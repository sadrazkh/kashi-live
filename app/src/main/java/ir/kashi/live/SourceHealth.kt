package ir.kashi.live

import android.content.Context
import android.util.Base64
import androidx.media3.common.PlaybackException
import java.security.MessageDigest
import kotlin.math.abs

/** The catalog worker reads a snapshot. Only the visible player and settings write on main. */
internal class SourceHealth(context: Context, private val now: () -> Long = System::currentTimeMillis) {
    private val prefs = context.getSharedPreferences("source_health", Context.MODE_PRIVATE)
    private val library = context.getSharedPreferences("library", Context.MODE_PRIVATE)
    private val enabled get() = library.getBoolean("remember", true)

    private fun key(source: Source): String {
        val identity = source.lang + "\u0000" + source.feed + "\u0000" + source.url
        val digest = MessageDigest.getInstance("SHA-256").digest(identity.toByteArray())
        return Base64.encodeToString(digest, 0, 16, Base64.NO_WRAP or Base64.NO_PADDING)
    }

    // Positive values are sustained starts, negative values are endpoint errors.
    private fun score(value: Any?, time: Long): Long {
        if (value !is Long || value == Long.MIN_VALUE) return 0L
        val age = time - abs(value)
        return when {
            age < 0 -> 0L
            value > 0 && age < 24 * 60 * 60_000L -> value
            value < 0 && age < 5 * 60_000L -> value
            else -> 0L
        }
    }

    /** Rank before binding the source picker. Never reorder an explicit choice or an active retry. */
    fun order(input: List<Source>): List<Source> {
        if (input.size < 2 || !enabled) return input
        val first = input.first()
        val slots = input.indices.filter { input[it].feed == first.feed && input[it].lang == first.lang }
        if (slots.size < 2) return input
        val state = prefs.all
        if (state.isEmpty()) return input
        val time = now()
        val ranked = slots.map { input[it] to score(state[key(input[it])], time) }
            .sortedByDescending { it.second }
        return input.toMutableList().apply {
            slots.forEachIndexed { i, index -> this[index] = ranked[i].first }
        }
    }

    fun stable(source: Source) = record(source, true)

    fun failed(source: Source, code: Int) {
        when (code) {
            PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED -> record(source, false)
        }
    }

    private fun record(source: Source, success: Boolean) {
        if (!enabled) return
        val time = now()
        if (time <= 0) return
        val id = key(source)
        val edit = prefs.edit()
        val retained = prefs.all.mapNotNull { (name, value) ->
            val stamp = score(value, time)
            when {
                name == id -> null
                stamp == 0L -> { edit.remove(name); null }
                else -> name to abs(stamp)
            }
        }
        if (retained.size >= CAPACITY) {
            retained.sortedByDescending { it.second }.drop(CAPACITY - 1).forEach { edit.remove(it.first) }
        }
        edit.putLong(id, if (success) time else -time).apply()
    }

    fun clear() = prefs.edit().clear().apply()

    private companion object {
        const val CAPACITY = 96
    }
}
