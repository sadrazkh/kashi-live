package ir.kashi.live

import android.content.Context

/** Match only the last advertised supported tracks. A station tag alone proves no subtitle availability. */
internal data class TrackQuery(val rest:String,val kind:String,val language:String) {
    fun matches(value:String):Boolean = value.split(',').any {
        if(language.isEmpty()) it.startsWith(kind) else it==kind+language
    }

    fun ids(context:Context,scope:List<String>?):List<String> {
        val prefs=context.getSharedPreferences("tracks-v1",0)
        val ordered=scope ?: prefs.getString("history","").orEmpty().split('\n').asReversed()
        return ordered.filter { it.isNotEmpty() && matches(prefs.getString("s:$it","").orEmpty()) }
    }

    companion object {
        private val terms=mapOf("زیرنویس" to "t","زیرنویسدار" to "t","subtitle" to "t","subtitles" to "t",
            "دوبله" to "a","صدا" to "a","audio" to "a")
        fun parse(raw:String):TrackQuery? {
            val words=raw.trim().split(Regex("\\s+"))
            val keys=words.map(SearchKey::normalize)
            val index=keys.indexOfFirst { it in terms }
            if(index<0) return null
            val next=keys.getOrNull(index+1)
            val language=next?.let(QueryParser.languages::get)
            val rest=words.filterIndexed { i,_ -> i!=index && !(i==index+1 && language!=null) &&
                keys[i] !in setOf("با","دارای","with","شبکه","کانال") }.joinToString(" ")
            return TrackQuery(rest,terms.getValue(keys[index]),trackCode(language))
        }
    }
}

/** Require an explicit quality phrase so that channel names containing HD still work. */
private val highQuality=Regex("""(?:^|\s+)(?:(?:با\s+)?کیفیت\s+بالا|high\s+(?:quality|definition))$""",RegexOption.IGNORE_CASE)
internal fun qualitySearch(text:String):String? {
    val value=text.trim()
    val match=highQuality.find(value) ?: return null
    return value.take(match.range.first).trim()
}

private val withBackups = Regex("""(?:^|\s+)(?:(?:دارای|با)\s+(?:لینک\s+)?پشتیبان|with\s+(?:backup(?:s)?|multiple\s+sources))$""", RegexOption.IGNORE_CASE)
internal fun backupSearch(text:String):String? {
    val value = text.trim()
    val match = withBackups.find(value) ?: return null
    return value.take(match.range.first).trim()
}
