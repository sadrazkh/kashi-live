package ir.kashi.live

internal val folders get() = listOf(liveText("همهٔ علاقه‌ها", "All favorites"), liveText("گروه ۱", "Group 1"), liveText("گروه ۲", "Group 2"), liveText("گروه ۳", "Group 3"))

/** Preserve the global order across groups. Reordering retains the other channels in their original relative order. */
internal class FavoritePanel(
    private val ui: TvUi, private val library: Library, private val channel: Channel,
    private val folder: Int, private val done: () -> Unit
) : Panel {
    private val position = ui.label("",17,true,GREEN)
    private val up = ui.action(liveText("یک ردیف بالاتر", "Move up"),16) { move(-1) }
    private val down = ui.action(liveText("یک ردیف پایین‌تر", "Move down"),16) { move(1) }
    private val first = ui.action(liveText("انتقال به اول", "Move to top"),16) { move(Int.MIN_VALUE) }
    private val groups = folders.indices.map { group ->
        ui.action(if (group == 0) liveText("بدون گروه", "No group") else folders[group],16) {
            library.group(channel.id, group)
            done()
        }
    }
    override val view = ui.line(true).apply {
        setBackgroundColor(BG)
        setPadding(ui.d(125),ui.d(34),ui.d(125),ui.d(34))
        put(ui.line().apply {
            put(ui.label(liveText("چیدمان علاقه‌مندی‌ها", "Organize favorites"),24,true),0,FILL,1f)
            put(ui.action(liveText("پایان", "Done"),16,done),ui.d(112),FILL)
        },FILL,ui.d(50))
        put(ui.label(channel.displayName,22,true,GOLD),FILL,ui.d(48),gap=ui.d(20))
        put(position,FILL,ui.d(40))
        put(ui.line().apply {
            put(first,0,FILL,1f)
            put(up,0,FILL,1f,ui.d(10))
            put(down,0,FILL,1f,ui.d(10))
        },FILL,ui.d(58),gap=ui.d(12))
        put(ui.label(liveText("انتخاب گروه", "Select group"),19,true,GOLD),FILL,ui.d(46),gap=ui.d(32))
        put(ui.line().apply {
            groups.forEachIndexed { i, button ->
                ui.style(button,library.groupOf(channel.id) == i)
                put(button,0,FILL,1f,if(i==0) 0 else ui.d(10))
            }
        },FILL,ui.d(58),gap=ui.d(6))
        put(ui.label(liveText("تغییرات روی همین دستگاه ذخیره می‌شوند.", "Changes are saved on this device."),15,color=MUTED),FILL,ui.d(46),gap=ui.d(12))
    }

    init { render() }

    private fun move(step: Int) {
        library.move(channel.id,folder,step)
        render()
        if (!view.hasFocus()) focus()
    }

    private fun render() {
        val list = library.members(folder)
        val index = list.indexOf(channel.id)
        position.text = ((if (LiveLanguage.english) "${folders[folder]}     ·     Position ${index+1} of ${list.size}" else "${folders[folder]}     ·     جایگاه ${index+1} از ${list.size}")).faDigits()
        for ((button, enabled) in listOf(first to (index > 0),up to (index > 0),down to (index in 0 until list.lastIndex))) {
            button.isEnabled = enabled
            button.isFocusable = enabled
            button.alpha = if (enabled) 1f else .4f
        }
    }

    override fun focus() { groups[library.groupOf(channel.id)].requestFocus() }
}
