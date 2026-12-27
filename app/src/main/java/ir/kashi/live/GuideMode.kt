package ir.kashi.live

import java.time.Instant
import java.time.ZoneId

internal enum class GuideMode(val label:String) {
    ALL("همه"), TODAY("امروز"), TOMORROW("فردا"), FILMS("شروع فیلم‌ها"),
    SPORTS("مسابقات امروز"), SAVED("بعدیِ علاقه‌ها");

    fun until(now:Long,zone:ZoneId=ZoneId.systemDefault()):Long = when (this) {
        FILMS -> now + 30*60_000
        SAVED, ALL -> now + 24*HOUR_MS
        else -> Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
            .plusDays(if (this == TOMORROW) 2 else 1).atStartOfDay(zone).toInstant().toEpochMilli()
    }

    fun accept(p:Programme,now:Long):Boolean = when(this) {
        TODAY, TOMORROW, ALL -> true
        SAVED -> p.start > now
        SPORTS -> sport.matches(p.title)
        FILMS -> (movie.matches(p.title) || "سینمایی" in p.title) && p.start >= now-10*60_000
    }

    private companion object {
        val sport = ProgrammeQuery.parse("ورزش الان")
        val movie = ProgrammeQuery.parse("فیلم")
    }
}
