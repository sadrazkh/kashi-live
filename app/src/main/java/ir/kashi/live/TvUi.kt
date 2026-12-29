package ir.kashi.live

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.min
import kotlin.math.roundToInt

internal const val BG = 0xff251c35.toInt()
internal const val CARD = 0xff392c4e.toInt()
internal const val ACTIVE = 0xff574271.toInt()
internal const val TEXT = 0xfffff1d7.toInt()
internal const val MUTED = 0xffd5c9e6.toInt()
internal const val GOLD = 0xffffbf66.toInt()
internal const val DARK = 0xff291d33.toInt()
internal const val GREEN = 0xff90e6c6.toInt()
internal const val FILL = ViewGroup.LayoutParams.MATCH_PARENT
internal const val FIT = ViewGroup.LayoutParams.WRAP_CONTENT

/** A phone tap may put the box in touch mode just before a remote focus action.
 * Give focus on DOWN so the first UP still activates the selected item. */
internal fun View.remoteTarget() {
    isFocusable = true
    isFocusableInTouchMode = true
    setOnTouchListener { view, event ->
        if (event.actionMasked == MotionEvent.ACTION_DOWN) view.requestFocus()
        false
    }
}

internal fun String.faDigits() = if (LiveLanguage.english) this else map { if (it in '0'..'9') '۰' + (it - '0') else it }.joinToString("")

internal fun LinearLayout.put(v: View, w: Int, h: Int, weight: Float = 0f, gap: Int = 0) {
    addView(v, LinearLayout.LayoutParams(w, h, weight).also {
        if (orientation == LinearLayout.VERTICAL) it.topMargin = gap else it.marginStart = gap
    })
}

/** Kashi's 960 × 540 design grid, sized against the actual window rather than its density bucket. */
internal class TvUi(val activity: Activity) {
    private val metrics = activity.resources.displayMetrics
    private val scale = min(metrics.widthPixels / 960f, metrics.heightPixels / 540f)
    val regular = activity.resources.getFont(R.font.vazirmatn_500)
    val heavy = activity.resources.getFont(R.font.vazirmatn_800)
    fun d(n: Int) = (n * scale).roundToInt()
    fun shape(color: Int, radius: Int = 14, stroke: Int = Color.TRANSPARENT) =
        GradientDrawable().apply {
            cornerRadius = d(radius).toFloat()
            setColor(color)
            if (stroke != Color.TRANSPARENT) setStroke(d(2), stroke)
        }
    fun line(vertical: Boolean = false) = LinearLayout(activity).apply {
        orientation = if (vertical) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        layoutDirection = LiveLanguage.direction
        gravity = Gravity.CENTER_VERTICAL
    }
    fun label(value: String, size: Int = 16, bold: Boolean = false, color: Int = TEXT) =
        TextView(activity).apply {
            text = value
            typeface = if (bold) heavy else regular
            setTextSize(TypedValue.COMPLEX_UNIT_PX, d(size).toFloat())
            setTextColor(color)
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            textDirection = LiveLanguage.textDirection
            setSingleLine()
            ellipsize = TextUtils.TruncateAt.END
            includeFontPadding = false
        }

    fun action(title: String, size: Int = 15, run: () -> Unit) = label(title, size, true).apply {
        id = View.generateViewId()
        gravity = Gravity.CENTER
        setPadding(d(6),0,d(6),0)
        remoteTarget()
        setOnClickListener { run() }
        onFocusChangeListener = View.OnFocusChangeListener { _, _ -> style(this) }
        style(this)
    }

    fun style(button: TextView, selected: Boolean = button.isSelected) {
        button.isSelected = selected
        button.background = shape(when {
            button.hasFocus() -> GOLD
            selected -> ACTIVE
            else -> CARD
        }, 12)
        button.setTextColor(if (button.hasFocus()) DARK else if (selected) GOLD else TEXT)
    }

    fun floatFocus(view: View, focused: Boolean) {
        if (DeviceProfile.of(activity) == DeviceProfile.LOW) return
        val s = if (focused) 1.025f else 1f
        view.animate().scaleX(s).scaleY(s).setDuration(100).start()
    }
}
