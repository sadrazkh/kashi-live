package ir.kashi.live

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.InputStream
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

private const val MAX_BYTES = 128 * 1024
private const val TTL = 7L * 24 * 60 * 60 * 1000

internal object LogoIndex {
    private val imgur = Regex("[a-zA-Z0-9]{7}")
    private val jio = Regex("[A-Za-z0-9_-]{1,96}")
    private val wiki = Regex("[a-zA-Z0-9_.,()/-]{1,220}")

    fun url(ref: String): String? {
        val path = ref.drop(1)
        val prefix = when (ref.firstOrNull()) {
            'i' -> if (imgur.matches(path)) "https://i.imgur.com/" else null
            'j' -> if (jio.matches(path)) "https://jiotvimages.cdn.jio.com/dare_images/images/" else null
            'w' -> if (wiki.matches(path) && ".." !in path && "//" !in path && !path.startsWith('/'))
                "https://upload.wikimedia.org/wikipedia/" else null
            else -> null
        }
        return prefix?.let { it + path + ".png" }
    }
}

/** Single-worker store. No file enumeration, one verified entry per bucket. */
internal class LogoCache(
    context: Context,
    private val fetch: ((String) -> ByteArray?)? = null
) {
    private val app = context.applicationContext
    private var imgurRetryAt = 0L
    private val directory by lazy { File(app.cacheDir, "logos1").apply { mkdirs() } }
    private val rows by lazy { app.assets.open("logos.tsv").bufferedReader().use { it.readLines() } }

    fun address(id: String): String? {
        val index = rows.binarySearch { it.substringBefore('\t').compareTo(id) }
        return if (index < 0) null else LogoIndex.url(rows[index].substringAfter('\t'))
    }

    fun load(id: String): Bitmap? {
        val url = address(id) ?: return null
        val key = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        val file = File(directory, (key[0].toInt() and 63).toString())
        if (file.length() in 33L..(MAX_BYTES + 32L) && System.currentTimeMillis() - file.lastModified() in 0..TTL) {
            val hit = runCatching {
                file.inputStream().use { stream ->
                    val actual = ByteArray(key.size)
                    if (stream.read(actual) == key.size && actual.contentEquals(key))
                        readLimited(stream)?.let(::decode) else null
                }
            }.getOrNull()
            if (hit != null) return hit
        }
        if (Thread.currentThread().isInterrupted) return null
        val data = (if (fetch == null) download(url) else fetch.invoke(url)) ?: return null
        val bitmap = decode(data) ?: return null
        if (!Thread.currentThread().isInterrupted) runCatching {
            val tmp = File.createTempFile("logo", ".part", directory)
            try {
                tmp.outputStream().use { it.write(key); it.write(data) }
                tmp.renameTo(file)
            } finally {
                tmp.delete()
            }
        }
        return bitmap
    }

    private fun download(url: String): ByteArray? {
        val imgur = url.startsWith("https://i.imgur.com/")
        if (imgur && android.os.SystemClock.elapsedRealtime() < imgurRetryAt) return null
        val conn = URL(url).openConnection() as HttpsURLConnection
        try {
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 3000
            conn.readTimeout = 3000
            conn.useCaches = false
            conn.setRequestProperty("Accept", "image/png")
            conn.setRequestProperty("Accept-Encoding", "identity")
            if (conn.responseCode != 200 || conn.contentLengthLong > MAX_BYTES ||
                conn.contentType?.substringBefore(';')?.trim()?.lowercase() != "image/png") return null
            if (imgur && regionNotice(conn.responseMessage,conn.contentLengthLong)) {
                imgurRetryAt = android.os.SystemClock.elapsedRealtime() + 15 * 60_000L
                return null
            }
            return conn.inputStream.use(::readLimited)
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        // Some Imgur edges reply 200 with the regional notice PNG. HTTP/2 can omit the reason.
        internal fun regionNotice(reason: String?, length: Long): Boolean =
            reason.orEmpty().contains("not available in your country", ignoreCase=true) ||
                (reason.isNullOrBlank() && length == 34_641L)

        internal fun readLimited(input: InputStream): ByteArray? {
            val buffer = ByteArray(MAX_BYTES + 1)
            val deadline = System.nanoTime() + 4_000_000_000L
            var offset = 0
            while (offset < buffer.size) {
                if (Thread.currentThread().isInterrupted || System.nanoTime() > deadline) return null
                val n = input.read(buffer, offset, buffer.size - offset)
                if (n < 0) return buffer.copyOf(offset)
                if (n == 0) return null
                offset += n
            }
            return null
        }

        private fun decode(data: ByteArray): Bitmap? {
            if (data.size !in 33..MAX_BYTES) return null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(data, 0, data.size, opts)
            val edge = maxOf(opts.outHeight, opts.outWidth)
            if (opts.outMimeType != "image/png" || edge !in 16..2048 ||
                minOf(opts.outHeight, opts.outWidth) < 4) return null
            opts.inJustDecodeBounds = false
            while (edge > 128 * opts.inSampleSize.coerceAtLeast(1)) {
                opts.inSampleSize = opts.inSampleSize.coerceAtLeast(1) * 2
            }
            return BitmapFactory.decodeByteArray(data, 0, data.size, opts)
        }
    }
}
