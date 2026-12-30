package ir.kashi.live

import android.content.Context
import android.content.Intent

/** Kashi Film, for films and series. It is another app: Live only opens it, and offers that only where it is there. */
internal object Films {
    const val PACKAGE = "ir.kashi.vod"
    /** A host that has Kashi Film built in answers this with an activity of its own. While that one is disabled it is not there. */
    const val OPEN = "ir.kashi.vod.OPEN"

    /** What opens it, the host's own first. Null: it is not there. */
    fun find(context: Context): Intent? = runCatching { hosted(context) ?: installed(context) }.getOrNull()

    // By its name: the activity is found the same with or without the DEFAULT category in the host's manifest.
    private fun hosted(context: Context): Intent? {
        val intent = Intent(OPEN).setPackage(context.packageName)
        val activity = context.packageManager.resolveActivity(intent,0)?.activityInfo ?: return null
        return intent.setClassName(activity.packageName,activity.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun installed(context: Context): Intent? = with(context.packageManager) {
        getLeanbackLaunchIntentForPackage(PACKAGE) ?: getLaunchIntentForPackage(PACKAGE)
    }?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
