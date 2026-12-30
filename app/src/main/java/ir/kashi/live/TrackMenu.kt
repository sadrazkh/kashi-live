package ir.kashi.live

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import java.util.Locale

internal fun trackCode(value:String?):String {
    val code=value.orEmpty().lowercase(Locale.ROOT).substringBefore('-').substringBefore('_')
    return when(code) {
        "und","mul","zxx" -> ""
        "per","fas","far","pes" -> "fa"
        "eng" -> "en"
        "tur" -> "tr"
        "aze" -> "az"
        "ara" -> "ar"
        "fra","fre" -> "fr"
        "deu","ger" -> "de"
        "spa" -> "es"
        "rus" -> "ru"
        "ita" -> "it"
        "kur" -> "ku"
        "hin" -> "hi"
        "urd" -> "ur"
        "por" -> "pt"
        "zho","chi" -> "zh"
        else -> code.takeIf { it.length in 2..3 && it.all { c -> c in 'a'..'z' } }.orEmpty()
    }
}

/** Persist language and provider label, never track indices across manifests. */
internal class TrackMenu(context:Context, private val player:Player, private val learn:Boolean=true) {
    private val app=context.applicationContext
    private val prefs=context.getSharedPreferences("tracks-v1",0)
    private var key=""
    private var generation=0
    private var audio=""
    private var text=""
    private var choices=emptyList<Choice>()
    private var priority=emptyList<String>()
    private var adaptive=false
    private fun languages()=(listOf(audio.substringBefore('|'))+priority).filter { it.isNotBlank() }.distinct().toTypedArray()
    fun description():String {
        fun language(type:Int)=choices.firstOrNull { it.type==type && it.active }?.language
            ?.takeIf { it.isNotEmpty() }?.let(LanguageSettings::name)
        return listOfNotNull(language(C.TRACK_TYPE_AUDIO)?.let { (if (LiveLanguage.english) "Audio $it" else "صدا $it") },
            language(C.TRACK_TYPE_TEXT)?.let { (if (LiveLanguage.english) "Subtitles $it" else "زیرنویس $it") }).joinToString("  ·  ")
    }
    private data class Choice(val type:Int,val language:String,val label:String,val role:Int,
                              val track:TrackSelectionOverride,val active:Boolean) {
        val token get() = "$language|$role|$label"
        fun title(index:Int):String {
            val name=when(language) {
                "fa" -> liveText("فارسی", "Persian")
                "en" -> liveText("انگلیسی", "English")
                "tr" -> liveText("ترکی", "Turkish")
                "" -> ""
                else -> Locale.forLanguageTag(language).getDisplayLanguage(LiveLanguage.locale)
            }
            val original=if (role and C.ROLE_FLAG_MAIN != 0) liveText("پیش‌فرض", "Default") else ""
            return listOf(name,label,original).filter { it.isNotBlank() }.distinct().joinToString(" · ")
                .ifBlank { liveText("مسیر", "Track") } + "  " + index.toString().faDigits()
        }
    }

    fun reset(station:String) {
        generation++
        key=station
        choices=emptyList()
        priority=LanguageSettings.order(app)
        adaptive=prefs.getBoolean("autoFa",false) && !prefs.contains("t:$key")
        audio=prefs.getString("a:$key","").orEmpty()
        text=prefs.getString("t:$key","").orEmpty()
        player.trackSelectionParameters=player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_AUDIO).clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .setPreferredAudioLanguages(*languages())
            .setPreferredTextLanguage(text.substringBefore('|').ifEmpty { "fa" })
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT,text.isEmpty()).build()
    }

    private fun paramsFor(type:Int)=player.trackSelectionParameters.overrides.values.firstOrNull { it.type==type }

    fun changed(tracks:Tracks) {
        val list=ArrayList<Choice>()
        for (group in tracks.groups) {
            if (group.type!=C.TRACK_TYPE_AUDIO && group.type!=C.TRACK_TYPE_TEXT) continue
            for (i in 0 until group.length) {
                if (!group.isTrackSupported(i)) continue
                val fmt=group.getTrackFormat(i)
                if (group.type==C.TRACK_TYPE_TEXT && fmt.sampleMimeType in
                    setOf("application/dvbsubs","application/pgs","application/vobsub")) continue
                list.add(Choice(group.type,trackCode(fmt.language),fmt.label.orEmpty().trim().take(48),
                    fmt.roleFlags,TrackSelectionOverride(group.mediaTrackGroup,i),group.isTrackSelected(i)))
            }
        }
        choices=list
        if (list.isEmpty()) return
        if (learn && key.isNotEmpty()) {
            val info=list.map { (if(it.type==C.TRACK_TYPE_AUDIO) "a" else "t")+it.language }
                .distinct().take(32).joinToString(",")
            if (prefs.getString("s:$key",null)!=info) {
                val edit=prefs.edit()
                if (!prefs.contains("s:$key")) {
                    val history=prefs.getString("history","").orEmpty().split('\n').filter { it.isNotBlank() }
                    if (history.size>=256) edit.remove("s:"+history.first())
                    edit.putString("history",(history.takeLast(255)+key).joinToString("\n"))
                }
                edit.putString("s:$key",info).apply()
            }
        }
        val playing=list.firstOrNull { it.type==C.TRACK_TYPE_AUDIO && it.active }?.language.orEmpty()
        val desired=if(adaptive && playing.isNotEmpty() && playing!="fa") "fa" else text
        for ((type,token) in listOf(C.TRACK_TYPE_AUDIO to audio,C.TRACK_TYPE_TEXT to desired)) {
            if (type==C.TRACK_TYPE_TEXT && adaptive && desired.isEmpty() &&
                type !in player.trackSelectionParameters.disabledTrackTypes) {
                player.trackSelectionParameters=player.trackSelectionParameters.buildUpon()
                    .clearOverridesOfType(type).setTrackTypeDisabled(type,true).build()
            }
            if (token.isBlank()) continue
            val language=token.substringBefore('|')
            val candidates=list.filter { it.type==type }
            val previous=paramsFor(type)
            val pick=candidates.firstOrNull { it.token==token && it.track==previous }
                ?: candidates.firstOrNull { it.token==token }
                // A backup can rename a track. Preserve role (main, commentary, etc.) first.
                ?: candidates.firstOrNull { language.isNotEmpty() && it.language==language &&
                    it.role.toString()==token.substringAfter('|',"").substringBefore('|') }
                ?: candidates.firstOrNull { language.isNotEmpty() && it.language==language }
            val params=player.trackSelectionParameters
            val disabled=type==C.TRACK_TYPE_TEXT && pick==null
            if (previous!=pick?.track || disabled!=(type in params.disabledTrackTypes)) {
                player.trackSelectionParameters=params.buildUpon().clearOverridesOfType(type)
                    .setTrackTypeDisabled(type,disabled)
                    .apply { if (pick!=null) setOverrideForType(pick.track) }.build()
            }
        }
    }

    fun options(subtitles:Boolean,clear:()->Unit):List<StreamOption> {
        val version=generation
        val type=if(subtitles) C.TRACK_TYPE_TEXT else C.TRACK_TYPE_AUDIO
        val items=choices.filter { it.type==type }
        if (!subtitles && items.isEmpty()) return emptyList()
        val stored=if(subtitles) text else audio
        fun pick(token:String,choice:Choice?=null) {
            if (generation!=version || (choice!=null && choices.none { it.track==choice.track })) return
            if (subtitles) { adaptive=false; text=token; clear() } else audio=token
            if (key.isNotEmpty()) prefs.edit().putString((if(subtitles) "t:" else "a:")+key,token).apply()
            val lang=token.substringBefore('|').ifEmpty { "fa" }
            player.trackSelectionParameters=player.trackSelectionParameters.buildUpon()
                .clearOverridesOfType(type)
                .setTrackTypeDisabled(type,subtitles && token.isEmpty())
                .apply {
                    if(subtitles) setPreferredTextLanguage(lang) else setPreferredAudioLanguages(*languages())
                    if(choice!=null) setOverrideForType(choice.track)
                }.build()
            if (token=="fa") changed(player.currentTracks)
        }
        val first=priority.firstOrNull()?.let { liveText("خودکار · ", "Auto · ")+LanguageSettings.name(it) } ?: liveText("خودکار", "Automatic")
        val options=mutableListOf(StreamOption(if(subtitles)liveText("خاموش", "Off") else first,stored.isEmpty() && !(subtitles && adaptive)){ pick("") })
        if(subtitles) options.add(StreamOption(liveText("فارسی خودکار", "Auto Persian"),stored=="fa"){ pick("fa") })
        for ((i,item) in items.withIndex()) {
            options.add(StreamOption(item.title(i+1),item.active && stored.isNotEmpty() && stored!="fa") {
                pick(item.token,item)
            })
        }
        if(subtitles && prefs.getBoolean("autoFa",false)) {
            options.add(StreamOption(liveText("طبق تنظیمات زبان", "Use language settings"),adaptive) {
                if(generation==version) {
                    prefs.edit().remove("t:$key").apply()
                    adaptive=true
                    text=""
                    clear()
                    changed(player.currentTracks)
                }
            })
        }
        return options
    }
}
