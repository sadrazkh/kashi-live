# Automatic schedules

Foreground requests use a two-letter region code. Iran maps to the Persian feed. A configured HTTPS mirror has priority at `epg/<code>.xml.gz`. The Persian fallback checks [the community feed](https://github.com/Samhouston010/persiana-tv-epg) in the order `final.xml.gz`, then `irib.xml.gz`. Turkey uses the [EPGShare regional export](https://epgshare01.online/epgshare01/epg_ripper_TR1.xml.gz). Other regions require a mirror. Both Persian fallback files share one upstream. A past export was stale. Current coverage and regional availability are unverified. Hosts can observe the network address and requested region.

Each successful check defers refresh for six hours. Failure defers another attempt for an hour. A foreground request can force a check. HTTPS redirects are disabled. The [XMLTV parser limits](GUIDE.md) apply. Only programmes in progress or starting in the next 48 hours are retained automatically. A stale, cancelled or empty import leaves the previous region intact. Expired shows disappear from queries and are reclaimed upon replacement.

The automatic store keeps up to four snapshots and 15 MiB total, with preference for Persian and newer regions. Temporary staging files and the separate user-supplied guide are outside that budget. Opening a channel prioritizes its unexpired manual schedule. Title search merges available snapshots, deduplicating equal channel IDs and start times, with a maximum of 256 results. Clearing the manual guide leaves automatic snapshots in place.

The offline test injects fixtures to check fallback, retention, expiry, query normalization and manual override. Validate matching and content rights for each provider before distribution.
