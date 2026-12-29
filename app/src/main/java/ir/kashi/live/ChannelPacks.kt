package ir.kashi.live

import android.app.Activity
import android.app.AlertDialog

/** Extra regional channels are opt-in. The bundled catalog is always available. */
internal object ChannelPacks {
    val keys = listOf("europe","america","world","caucasus")
    fun choose(activity: Activity, refresh: () -> Unit) {
        val list = SatelliteList(activity.applicationContext)
        val current = list.selected()
        val checked = BooleanArray(keys.size) { keys[it] in current }
        val labels = arrayOf(liveText("اروپا", "Europe"), liveText("آمریکای شمالی", "North America"),
            liveText("سایر کشورها", "More countries"),liveText("آذربایجان","Azerbaijan"))
        AlertDialog.Builder(activity)
            .setTitle(liveText("بسته‌های تکمیلی شبکه‌ها", "Additional channel packs"))
            .setMultiChoiceItems(labels,checked) { _,index,on -> checked[index] = on }
            .setNegativeButton(liveText("لغو","Cancel"),null)
            .setPositiveButton(liveText("ذخیره و دریافت","Save and download")) { _,_ ->
                list.select(keys.filterIndexed { i,_ -> checked[i] }.toSet())
                refresh()
            }.show()
    }
}
