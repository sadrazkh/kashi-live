package ir.kashi.live

import android.content.Context
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import java.util.concurrent.Future
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

/** Main-thread bindings for the fixed channel grid. Only one download can run at a time. */
internal class LogoLoader(context: Context, private val cache: LogoCache = LogoCache(context)) {
    private val worker = ScheduledThreadPoolExecutor(1).apply {
        removeOnCancelPolicy = true
        setKeepAliveTime(10, TimeUnit.SECONDS)
        allowCoreThreadTimeOut(true)
    }
    private val main = Handler(Looper.getMainLooper())
    private val memory = object : LruCache<String, Bitmap>(DeviceProfile.of(context).logoKiB * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }
    private val misses = LruCache<String, Long>(128)
    private class Card(val id: String, val image: ImageView, val badge: TextView) {
        var task: Future<*>? = null
        var token = 0

        fun cancel() {
            token++
            task?.cancel(true)
            task = null
        }

        fun display(bitmap: Bitmap?) {
            if (bitmap == null) image.setImageDrawable(null) else image.setImageBitmap(bitmap)
            image.visibility = if (bitmap == null) View.GONE else View.VISIBLE
            badge.visibility = if (bitmap == null) View.VISIBLE else View.GONE
        }
    }
    private val cards = mutableMapOf<ImageView, Card>()
    private var paused = false
    private var closed = false
    var enabled = false
        set(value) {
            if (closed || field == value) return
            field = value
            cards.values.forEach {
                it.cancel()
                it.display(null)
                if (value) request(it)
            }
            if (!value) memory.evictAll()
        }

    fun reload() {
        if (closed) return
        misses.evictAll()
        memory.evictAll()
        worker.execute { cache.reload() }
        cards.values.forEach { it.cancel(); it.display(null); request(it) }
    }

    fun bind(id: String, image: ImageView, badge: TextView) {
        if (closed) return
        cards[image]?.cancel()
        val card = Card(id, image, badge)
        cards[image] = card
        card.display(null)
        request(card)
    }

    fun unbind(image: ImageView) {
        cards.remove(image)?.apply {
            cancel()
            display(null)
        }
    }

    private fun request(card: Card) {
        if (closed || paused || !enabled) return
        memory.get(card.id)?.let { card.display(it); return }
        if ((misses.get(card.id) ?: 0L) > System.currentTimeMillis()) return
        val token = card.token
        card.task = worker.schedule({
            val bitmap = runCatching { cache.load(card.id) }.getOrNull()
            main.post {
                if (closed || paused || !enabled || token != card.token || cards[card.image] !== card)
                    return@post
                card.task = null
                if (bitmap != null) memory.put(card.id, bitmap)
                else misses.put(card.id, System.currentTimeMillis() + 60_000L)
                card.display(bitmap)
            }
        }, 300L, TimeUnit.MILLISECONDS)
    }

    fun pause() {
        paused = true
        cards.values.forEach { it.cancel() }
    }

    fun resume() {
        if (!paused || closed) return
        paused = false
        cards.values.forEach { request(it) }
    }

    fun close() {
        closed = true
        pause()
        cards.clear()
        worker.shutdownNow()
        memory.evictAll()
        main.removeCallbacksAndMessages(null)
    }
}
