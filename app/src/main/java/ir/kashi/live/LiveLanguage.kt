package ir.kashi.live

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.view.View
import java.util.Locale

/** Only Live activities receive the override. Never change process or host locales. */
internal object LiveLanguage {
    private val persian = Locale("fa")
    private val choices = listOf("fa", "en", "system")
    @Volatile var english = false
        private set
    val locale: Locale get() = if (english) Locale.ENGLISH else persian
    val direction get() = if (english) View.LAYOUT_DIRECTION_LTR else View.LAYOUT_DIRECTION_RTL
    val textDirection get() = if (english) View.TEXT_DIRECTION_FIRST_STRONG_LTR else View.TEXT_DIRECTION_FIRST_STRONG_RTL
    private fun prefs(context: Context) = context.getSharedPreferences("kashi-live-ui", Context.MODE_PRIVATE)

    fun load(context: Context) {
        english = when (prefs(context).getString("language", "fa")) {
            "system" -> Resources.getSystem().configuration.locales[0].language != "fa"
            "en" -> true
            else -> false
        }
    }

    fun localized(context: Context): Context {
        load(context)
        return context.createConfigurationContext(Configuration().apply { setLocale(LiveLanguage.locale) })
    }

    fun choose(activity: Activity) {
        val settings = prefs(activity)
        val current = choices.indexOf(settings.getString("language", "fa")).coerceAtLeast(0)
        AlertDialog.Builder(activity)
            .setTitle(liveText("زبان برنامه", "App language"))
            .setSingleChoiceItems(arrayOf("فارسی", "English", liveText("زبان دستگاه", "Device language")), current) { dialog, index ->
                dialog.dismiss()
                if (index != current) {
                    settings.edit().putString("language", choices[index]).apply()
                    load(activity)
                    RecordService.updateLanguage?.invoke()
                    activity.recreate()
                }
            }
            .setNegativeButton(liveText("بازگشت", "Back"), null).show()
    }
}

internal fun liveText(fa: String, en: String) = if (LiveLanguage.english) en else fa
internal val Channel.displayName get() = if (LiveLanguage.english) name.ifBlank { fa } else fa.ifBlank { name }

internal var View.focusStart: Int
    get() = if (LiveLanguage.english) nextFocusLeftId else nextFocusRightId
    set(value) {
        if (LiveLanguage.english) nextFocusLeftId = value else nextFocusRightId = value
    }

internal var View.focusEnd: Int
    get() = if (LiveLanguage.english) nextFocusRightId else nextFocusLeftId
    set(value) {
        if (LiveLanguage.english) nextFocusRightId = value else nextFocusLeftId = value
    }
