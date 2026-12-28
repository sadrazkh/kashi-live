package ir.kashi.live

import java.time.Instant
import java.time.ZoneId

internal enum class GuideMode(val label:String) {
    ALL("همه"), NOW("در حال پخش"), TODAY("امروز"), TONIGHT("امشب"), TOMORROW("فردا"), FILMS("شروع فیلم‌ها"),
    SPORTS("مسابقات امروز"), SAVED("بعدیِ علاقه‌ها");

    fun until(now:Long,zone:ZoneId=ZoneId.systemDefault()):Long = when (this) {
        NOW -> now+1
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
        SPORTS -> sport.matches(p.title)
        FILMS -> (movie.matches(p.title) || "سینمایی" in p.title) && p.start >= now-10*60_000
    }

    fun evening(now:Long,zone:ZoneId=ZoneId.systemDefault()):Long =
        maxOf(now,Instant.ofEpochMilli(now).atZone(zone).toLocalDate().atTime(18,0).atZone(zone).toInstant().toEpochMilli())

    private companion object {
        val sport = ProgrammeQuery.parse("ورزش الان")
        val movie = ProgrammeQuery.parse("فیلم")
    }
}
