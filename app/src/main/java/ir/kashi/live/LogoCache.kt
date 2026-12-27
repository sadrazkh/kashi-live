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
private const val TTL = 30L * 24 * 60 * 60 * 1000

internal object LogoIndex {
    private val imgur = Regex("[a-zA-Z0-9]{7}")
    private val pluto = Regex("[a-f0-9]{24}/[a-zA-Z0-9_-]{1,96}")
    private val ibb = Regex("[a-zA-Z0-9]{6,12}/[a-zA-Z0-9_-]{1,96}")
    private val jio = Regex("[A-Za-z0-9_-]{1,96}")
    private val wiki = Regex("[a-zA-Z0-9_.,()/-]{1,220}")

    fun url(ref: String): String? {
        val path = ref.drop(1)
        val prefix = when (ref.firstOrNull()) {
            'i' -> if (imgur.matches(path)) "https://i.imgur.com/" else null
            'p' -> if (pluto.matches(path)) "https://images.pluto.tv/channels/" else null
            'b' -> if (ibb.matches(path)) "https://i.ibb.co/" else null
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
    private val profile = DeviceProfile.of(context)
    private var imgurRetryAt = 0L
    private val directory by lazy { File(app.cacheDir, "logos1").apply { mkdirs() } }
    private var index: List<String>? = null

    fun reload() { index = null }

    private fun urls(id: String): List<String> {
        val rows = index ?: run {
            val local = overlay(app)
            val stream = if (local.length() in 1L..393216L) local.inputStream() else app.assets.open("logos.tsv")
            stream.bufferedReader().use { it.readLines() }.also { index = it }
        }
        val i = rows.binarySearch { it.substringBefore('\t').compareTo(id) }
        return if (i < 0) emptyList() else rows[i].split('\t').drop(1).mapNotNull(LogoIndex::url)
    }

    fun address(id: String): String? = urls(id).firstOrNull()

    fun load(id: String): Bitmap? {
        val candidates = urls(id)
        for (offline in listOf(true, false)) for (url in candidates) {
            if (Thread.currentThread().isInterrupted) return null
            runCatching { loadFrom(url, offline) }.getOrNull()?.let { return it }
        }
        return null
    }

    private fun loadFrom(url: String, offline: Boolean): Bitmap? {
        val key = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        val file = File(directory, ((key[0].toInt() and 255) % 95).toString())
        if (!offline) return fetchAndStore(url, key, file)
        if (file.length() in 33L..(MAX_BYTES + 32L) && System.currentTimeMillis() - file.lastModified() in 0..TTL) {
            val hit = runCatching {
                file.inputStream().use { stream ->
                    val actual = ByteArray(key.size)
                    if (stream.read(actual) == key.size && actual.contentEquals(key))
                        readLimited(stream)?.let { decode(it, profile.logoEdge, true) } else null
                }
            }.getOrNull()
            if (hit != null) return hit
        }
        if (Thread.currentThread().isInterrupted) return null
        return null
    }

    @Suppress("DEPRECATION")
    private fun fetchAndStore(url: String, key: ByteArray, file: File): Bitmap? {
        val data = (if (fetch == null) download(url) else fetch.invoke(url)) ?: return null
        val bitmap = decode(data,profile.logoEdge) ?: return null
        if (!Thread.currentThread().isInterrupted) runCatching {
            val tmp = File.createTempFile("logo", ".part", directory)
            try {
                val copy = if (data.size > 8192) {
                    val buffer = java.io.ByteArrayOutputStream()
                    if (bitmap.compress(Bitmap.CompressFormat.WEBP, 90, buffer) &&
                        buffer.size() in 33 until data.size) buffer.toByteArray() else data
                } else data
                tmp.outputStream().use { it.write(key); it.write(copy) }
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
            return conn.inputStream.use { readLimited(it) }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private fun overlay(context: Context) = File(context.noBackupFilesDir, "logos.tsv")

        fun reset(context: Context) { java.nio.file.Files.deleteIfExists(overlay(context).toPath()) }

        fun install(context: Context, input: InputStream) {
            val raw = input.buffered()
            raw.mark(2)
            val gzip = raw.read() == 31 && raw.read() == 139
            raw.reset()
            val decoded = if (gzip) java.util.zip.GZIPInputStream(raw) else raw
            val data = decoded.use { requireNotNull(readLimited(it, 384 * 1024)) }
            var previous = ""
            var count = 0
            data.inputStream().bufferedReader().forEachLine { row ->
                require(row.length in 3..850 && ++count <= 12000)
                val fields = row.split('\t')
                require(fields.size in 2..4 && fields.first() > previous && fields.first().length <= 160)
                require(fields.drop(1).all { LogoIndex.url(it) != null })
                previous = fields.first()
            }
            require(count >= 4000)
            val tmp = File.createTempFile("logo", ".tmp", context.noBackupFilesDir)
            try {
                tmp.outputStream().use { it.write(data); it.fd.sync() }
                java.nio.file.Files.move(tmp.toPath(), overlay(context).toPath(),
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE, java.nio.file.StandardCopyOption.REPLACE_EXISTING)
            } finally { tmp.delete() }
        }

        // Some Imgur edges reply 200 with the regional notice PNG. HTTP/2 can omit the reason.
        internal fun regionNotice(reason: String?, length: Long): Boolean =
            reason.orEmpty().contains("not available in your country", ignoreCase=true) ||
                (reason.isNullOrBlank() && length == 34_641L)

        internal fun readLimited(input: InputStream, max: Int = MAX_BYTES): ByteArray? {
            val buffer = ByteArray(max + 1)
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

        private fun decode(data: ByteArray, maxEdge:Int, disk: Boolean = false): Bitmap? {
            if (data.size !in 33..MAX_BYTES) return null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(data, 0, data.size, opts)
            val edge = maxOf(opts.outHeight, opts.outWidth)
            if ((opts.outMimeType != "image/png" && !(disk && opts.outMimeType == "image/webp")) || edge !in 16..2048 ||
                minOf(opts.outHeight, opts.outWidth) < 4) return null
            opts.inJustDecodeBounds = false
            while (edge > maxEdge * opts.inSampleSize.coerceAtLeast(1)) {
                opts.inSampleSize = opts.inSampleSize.coerceAtLeast(1) * 2
            }
            return BitmapFactory.decodeByteArray(data, 0, data.size, opts)
        }
    }
}
