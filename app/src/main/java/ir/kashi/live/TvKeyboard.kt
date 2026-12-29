package ir.kashi.live

import android.text.Editable
import android.text.TextWatcher
import android.text.InputFilter
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.EditText

/** A remote-friendly keyboard for devices without a usable Persian IME. */
internal class TvKeyboard(
    private val ui: TvUi, private val target: EditText,
    private val onPick: ((Int) -> Unit)? = null,
    private val finish: (Boolean) -> Unit
) {
    private val fa = listOf("۱۲۳۴۵۶۷۸۹۰","ضصثقفغعهخحجچ","شسیبلاتنمکگ","ظطزرذدپوژآء+")
    private val urlMode = target.inputType and android.text.InputType.TYPE_MASK_VARIATION == android.text.InputType.TYPE_TEXT_VARIATION_URI
    private val en = if(urlMode) listOf("1234567890","qwertyuiop","asdfghjkl.","zxcvbnm-_/~:")
        else listOf("1234567890","qwertyuiop","asdfghjkl","zxcvbnm+-")
    private var uppercase=false
    private var latin = urlMode || (LiveLanguage.english && target.text.isEmpty()) || target.text.any { it in 'a'..'z' || it in 'A'..'Z' }
    val view = ui.line(true).apply {
        setBackgroundColor(BG)
        setPadding(ui.d(72),ui.d(12),ui.d(72),ui.d(12))
        gravity = Gravity.CENTER
    }
    private val keys = ui.line(true)
    private val field = EditText(ui.activity).apply {
        setSingleLine()
        typeface = ui.heavy
        setTextSize(TypedValue.COMPLEX_UNIT_PX, ui.d(23).toFloat())
        setTextColor(TEXT)
        setHintTextColor(MUTED)
        setPadding(ui.d(20),0,ui.d(20),0)
        background = ui.shape(CARD)
        setOnFocusChangeListener { _, focus -> background = ui.shape(CARD,14,if(focus) GOLD else ACTIVE) }
        hint = target.hint
        showSoftInputOnFocus = false
        filters = arrayOf(InputFilter.LengthFilter(if(urlMode) 768 else 96))
        setText(target.text.toString())
        setSelection(length())
        addTextChangedListener(object: TextWatcher {
            override fun afterTextChanged(value: Editable?) {
                target.setText(value.toString())
                target.setSelection(target.length())
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
        })
        setOnEditorActionListener { _, _, _ -> finish(true); true }
    }
    private val switch = ui.action(if (latin) "فارسی" else "English",17) {
        if(urlMode) uppercase=!uppercase else latin = !latin
        makeKeys()
    }
    private val submit = ui.action(if(urlMode) liveText("تأیید", "Confirm") else liveText("دیدن نتایج", "Show results"),18) { finish(true) }.also { ui.style(it,true) }

    private val picks = List(3) { i ->
        ui.action("", 16) { onPick?.invoke(i) }.apply { visibility = View.INVISIBLE }
    }
    private val notice = ui.label(liveText("برای پیشنهاد شبکه، نام آن را بنویسید", "Type a name to see suggestions"), 15, color = MUTED)
        .apply { gravity = Gravity.CENTER }

    fun suggest(channels: List<Channel>?) {
        if (onPick == null) return
        val rows = if (field.text.isBlank()) emptyList() else channels
        notice.text = when {
            field.text.isBlank() -> liveText("برای پیشنهاد شبکه، نام آن را بنویسید", "Type a name to see suggestions")
            rows == null -> liveText("در حال جست‌وجو…", "Searching…")
            else -> liveText("شبکه‌ای پیدا نشد", "No channels found")
        }
        notice.visibility = if (rows.isNullOrEmpty()) View.VISIBLE else View.GONE
        picks.forEachIndexed { i, key ->
            val c = rows?.getOrNull(i)
            key.visibility = if (c == null) View.INVISIBLE else View.VISIBLE
            key.text = c?.let { it.displayName }.orEmpty()
            key.contentDescription = liveText("پخش ", "Play ") + key.text
        }
    }

    init {
        view.put(ui.label(if (onPick == null) target.hint.toString() else liveText("جست‌وجوی شبکه", "Channel search"),23,true),FILL,ui.d(46))
        view.put(field,FILL,ui.d(60),gap=ui.d(6))
        if (onPick != null) {
            val row = ui.line()
            picks.forEachIndexed { i, button -> row.put(button, 0, FILL, 1f, if (i == 0) 0 else ui.d(8)) }
            view.put(android.widget.FrameLayout(ui.activity).apply {
                addView(row, FILL, FILL)
                addView(notice, FILL, FILL)
            }, FILL, ui.d(46), gap = ui.d(10))
        }
        view.put(keys,FILL,ui.d(244),gap=ui.d(10))
        val commands = ui.line()
        commands.put(switch,0,FILL,1.1f)
        commands.put(ui.action(liveText("پاک کردن", "Clear")) { field.text.clear() },0,FILL,1f,ui.d(8))
        commands.put(ui.action(liveText("فاصله", "Space"),18) { insert(" ") },0,FILL,1.6f,ui.d(8))
        commands.put(ui.action(liveText("حذف حرف", "Delete")) { erase() },0,FILL,1f,ui.d(8))
        commands.put(submit,0,FILL,1.45f,ui.d(8))
        view.put(commands,FILL,ui.d(54),gap=ui.d(10))
        makeKeys()
    }

    private fun makeKeys() {
        keys.removeAllViews()
        switch.text = if(urlMode) (if(uppercase) "abc" else "ABC") else if (latin) "فارسی" else "English"
        for (line in if (urlMode && uppercase) en.map { it.uppercase(java.util.Locale.ROOT) } else if (latin) en else fa) {
            val row = ui.line().apply { layoutDirection = View.LAYOUT_DIRECTION_LTR }
            for (letter in line) {
                row.put(ui.action(letter.toString(),21) { insert(letter.toString()) },
                    0,FILL,1f,if (row.childCount > 0) ui.d(7) else 0)
            }
            keys.put(row,FILL,0,1f,ui.d(7))
        }
    }

    private fun insert(text: String) {
        val a = field.selectionStart.coerceAtLeast(0)
        val b = field.selectionEnd.coerceAtLeast(0)
        field.text.replace(minOf(a,b),maxOf(a,b),text)
    }

    private fun erase() {
        val a = field.selectionStart
        val b = field.selectionEnd
        if (a != b) insert("")
        else if (a > 0) field.text.delete(Character.offsetByCodePoints(field.text,a,-1),a)
    }

    fun focusFirst() {
        (keys.getChildAt(1) as android.widget.LinearLayout).getChildAt(4).requestFocus()
    }

    fun key(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN || field.isFocused) return false
        when {
            event.keyCode == KeyEvent.KEYCODE_DEL -> erase()
            event.keyCode == KeyEvent.KEYCODE_SEARCH -> finish(true)
            event.isPrintingKey && event.unicodeChar > 0 -> insert(String(Character.toChars(event.unicodeChar)))
            else -> return false
        }
        return true
    }
}
