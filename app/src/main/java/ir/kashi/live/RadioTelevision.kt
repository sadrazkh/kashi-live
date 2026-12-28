package ir.kashi.live

import android.content.Context

/** Only accept broadcast keys already mapped by the catalog. Never read third-party stream URLs. */
internal object RadioTelevision {
    fun ids(app:Context) = Catalog(app).use { it.broadcastKeys() }
}
