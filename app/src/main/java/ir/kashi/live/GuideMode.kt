package ir.kashi.live

import java.time.Instant
import java.time.ZoneId

internal enum class GuideMode(private val faLabel: String, private val enLabel: String) {
    ALL("همه", "All"), NOW("در حال پخش", "On now"), TODAY("امروز", "Today"), TONIGHT("امشب", "Tonight"), TOMORROW("فردا", "Tomorrow"), FILMS("شروع فیلم‌ها", "Movies starting"),
    SPORTS("مسابقات امروز", "Sports today"), LIVE_SPORTS("ورزش اکنون", "Live sports"), SAVED("بعدیِ علاقه‌ها", "Favorites next"), SPORT_NEXT("ورزش فردا", "Sports tomorrow");

    val label get() = liveText(faLabel, enLabel)

    fun until(now:Long,zone:ZoneId=ZoneId.systemDefault()):Long = when (this) {
        NOW, LIVE_SPORTS -> now+1
        FILMS -> now + 30*60_000
        SAVED, ALL -> now + 24*HOUR_MS
        else -> Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            .plusDays(if (this == TOMORROW) 2 else 1).atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun accept(p:Programme,now:Long):Boolean = when(this) {
        NOW -> now in p.start until p.end
        TONIGHT -> p.end > evening(now)
        TODAY, TOMORROW, ALL -> true
        SAVED -> p.start > now
        LIVE_SPORTS -> now in p.start until p.end && isSport(p.title)
        SPORTS, SPORT_NEXT -> isSport(p.title)
        FILMS -> (movie.matches(p.title) || "سینمایی" in p.title) && p.start >= now-10*60_000
    }

    fun evening(now:Long,zone:ZoneId=ZoneId.systemDefault()):Long =
        maxOf(now,Instant.ofEpochMilli(now).atZone(zone).toLocalDate().atTime(18,0).atZone(zone).toInstant().toEpochMilli())

    private companion object {
        private val sport = ProgrammeQuery.parse("ورزش الان")
        private val abbreviation = Regex("""(?i)\b(?:f1|mma|atp|wta|nfl|uefa|fifa)\b""")
        private fun isSport(title:String) = sport.matches(title.replace("مسابقه","")) ||
            abbreviation.containsMatchIn(title)
        val movie = ProgrammeQuery.parse("فیلم")
    }
}
