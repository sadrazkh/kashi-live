# Automatic schedules

## Version 0.16.0

The publisher now also checks at 21:12 and 02:12 UTC (00:42 and 05:42 Tehran). It reads the [regional export](REGIONAL16.md) and [four satellite layouts](GEM16.md) after existing providers. The same four-hour history slots still apply. Duplicate samples retain the lowest observed automatic station total.

After a successful default bundle request the foreground client schedules the next eligible conditional check in four hours. If any station runs out within four hours the delay drops to two hours, or one hour when at least a quarter are at risk. This uses one grouped query on the local bundle. Manual checks remain available. Other feeds retain their own timers. No periodic service or guide-history download runs on the box.

## Version 0.15.0

The existing four-hour GitHub Actions schedule now produces a [coverage history](https://github.com/sadrazkh/kashi-live/blob/guide-v1/coverage.json) alongside the gzip guide. Android downloads only the guide. The [history job](../tools/history15.py) measures the same responses twice. Automatic excludes the previous file and manually dated GEM and Persiana entries. It can use reviewed templates when current publication checks pass. Delivered also includes unexpired fallback listings.

Each sample counts distinct catalog IDs with a programme overlapping the next 24 hours. Current, current plus later and total listings in 72 hours are separate. A sustained result requires at least 81 automatic IDs in each of 42 consecutive four-hour UTC slots. Repeated checks retain the lowest count in the slot. Missing slots prevent a pass. The history tracks successful exports, so it cannot guarantee uninterrupted delivery between checks.

The [Persiana reader](CARDS15.md) links adjacent pages within a verified bulletin. The [GEM reader](GEM15.md) also accepts reviewed Pixel and Bollywood layouts. The Mohabat reader requires seven days in order starting with the current Tehran weekday and a matching render date. It no longer requires a Monday start.

## Version 0.14.0

The public guide job is scheduled at minute 23 every four hours UTC. A read-only job checks dated feeds, [ICC Plus](https://t.me/iccplustv/4388) and the [image readers](CARDS14.md). The ICC Plus adapter uses only the current Tehran day with publication, station URL and calendar checks. The December 28 bulletin supplied six bounded daytime intervals, all expired by the evening test.

Persiana and GEM automatic readers run after reviewed sources. The runner installs its OCR dependencies separately. If installation fails, the other adapters still run. If the prior snapshot cannot be fetched from Git, publishing stops. The [comparison](../tools/coverage14.py) evaluates both snapshots at the same instant, reports 24-hour and 72-hour station counts, and blocks publication if a previously covered station with unexpired programmes disappears. A separate job publishes only the bounded gzip file. The draft OCR report remains available by manual dispatch.

The box checks the existing feed while browsing with automatic updates enabled. Successful imports are normally eligible after six hours. Failures retry after an hour. The app uses cached data during playback. No periodic Android service was added. The station detail sheet displays the last local receipt time. Older files without station timestamps leave that field blank. A partial update does not refresh an absent station's receipt. A receipt timestamp is not a broadcaster revision date.

## Version 0.12.0

The [Iran-e Farda adapter](../tools/farda12.py) uses the Tehran column of the seven recurring charts on the [official weekly schedule](https://iranefardalive.com/schedule), transcribed on December 28, 2026. Only programme names and times are stored. The first repeat is shown 510 minutes later on each chart. The second repeat has its own times. Adjacent starts bound each slot. No end is guessed for the final item. Each export verifies the original image URL on the page and compares the file against the reviewed SHA-256 digest. A new or inaccessible chart yields no fresh entries for that day. The previous import may retain unexpired rows. Special broadcasts may depart from the weekly plan. No image or OCR engine ships in the app.

The compact Persian guide accepts starts within 72 hours. The existing low, normal and high memory profiles still retain at most 24, 48 and 72 hours respectively. The static mirror default remains 48 hours. Only published intervals are retained. The independent GEM monitoring job cannot block guide publication.

## Version 0.11.0

The existing export adds [Mohabat and Nour](EXTRA11.md), the official [weekly Shabakeh 7 schedule](FOREIGN11.md) and [independent broadcaster retrieval](../tools/broadcast11.py) for BBC Persian, SAT-7 Pars, VOA Persian, Iran International and iFilm 2. The same facts may arrive on the box through existing direct readers. The export uses dated UTC intervals for BBC and Iran International. SAT-7 requires the selected UTC day and a bounded next start. VOA requires the selected Tehran date and skips ambiguous midnight rows. For iFilm 2 the displayed GMT_Time field uses a different clock and is ignored. The epoch and Tehran date and time must agree. The original iFilm Persian checks remain strict.

The [audit](guide-0.11.csv) counts only unexpired rows from one local compressed export. The host, runner and box can reach different providers. The current guide is never bundled into the APK.

## Version 0.10.0

[Persian programme guide](../.github/workflows/persian-guide.yml) builds a UTC XMLTV file on the public `guide-v1` branch every six hours. It collects public [station timetables](DOMESTIC.md) and [satellite schedules](SATELLITE.md). It exports station IDs, times and titles, with no images or streams. Only Persian-tagged catalog IDs and events ending in the future and starting within 48 hours qualify. The tool takes the first valid non-overlapping slot in provider priority order. It fills remaining gaps with still-valid previous entries. A total failure leaves the last publication alone. Only the publishing job has write access. A scheduled GitHub runner is required, with no dedicated service on a box.

The app requests the compressed file while browsing with automatic updates enabled or during manual refresh. GitHub can see the request address. Maximum file size is 500,000 bytes. A cached ETag allows unchanged automatic responses to skip parsing. A custom mirror takes the bundle slot instead. The community XMLTV and regional sources have separate cooldowns, storage and retries, so a partial success cannot silence another source. Direct station data takes precedence and the user's own guide remains first. The older delayed IRIB archive is excluded from the automatic guide, including surviving cached copies.

Run `python -B tools/persian_feed.py --out build/fa.xml.gz` to build a fresh snapshot. Optional `--previous path/to/fa.xml.gz` supplies gap fills. Set the workflow to disabled in GitHub Actions to pause publication.

## Earlier releases

Version 0.6.0 also checks [eleven domestic schedules](DOMESTIC.md) and [two satellite schedules](SATELLITE.md). Manual XMLTV takes priority for overlapping intervals, then direct sources, then community or regional feeds in the merged now/next data. A partial refresh of a domestic, satellite, Persiana or IRIB file retains non-overlapping unexpired entries from the same provider within the device horizon. A replacement must contribute fresh data. The retained automatic database budget is 20 MiB in 0.8.0.

On unmetered high-memory boxes two schedule tasks may run together. Other devices use a single schedule task. The limits exclude independent visible artwork requests. Browsing can show successful batches before the refresh completes. Closing the app or starting a stream requests cancellation. Timeout and incomplete data handling are provider-specific.

Foreground requests use a two-letter region code. Iran maps to the Persian feed (`fa`) and UK maps to `gb`. A configured HTTPS mirror has priority at `epg/<code>.xml.gz`. The Persian fallback checks [the community feed](https://github.com/Samhouston010/persiana-tv-epg) at `final.xml.gz`. Turkey uses the [EPGShare regional export](https://epgshare01.online/epgshare01/epg_ripper_TR1.xml.gz). The final fallback for all regions is [the regional XMLTV directory](https://github.com/dearbulut/iptv) at `https://dearbulut.github.io/iptv/epg/<country>.xml.gz`, using `ir` for Iran. Coverage depends on upstream schedules. Hosts can observe the network address and requested region.

A second, independent request reads the structured schedule fields embedded in the [Iran International TV schedule](https://www.iranintl.com/en/tvschedule). The app uses no browser and executes no website code. It caps the page at 480 KiB, validates item IDs and durations and sends the resulting entries through the same local XMLTV importer. The broadcaster can see the network address. If the page format changes or the request fails, the last usable snapshot stays in place. This source occupies one automatic cache slot.

On a favorites or recent page the first visible channel with a known country and no Persian audio can trigger one additional regional check. Only the country is used to form the schedule URL. A request for the Turkish filter selects Turkey. Controls for automatic data and logo downloads are independent. The timeline refresh button allows an explicit schedule request even with automatic updates off.

Version 0.5 adds two independent adapters. The domestic reader requests [community XMLTV](https://github.com/kgkaku/IRIB-Live-Channels-Playlist) from raw.githubusercontent.com and reads only schedules. The host receives the IP address. To avoid false matches the adapter uses existing Telewebion catalog path keys, ignoring unrecognized stations. This feed places dates in title and programme names in sub-title. Its checks wait two hours after success or one hour after failure and have a 20-second cooperative deadline. The [Persiana adapter](PERSIANA.md) requests JSON from the broadcaster. Either source may be incomplete. Manual data wins when automatic events overlap.

Each successful regional check defers refresh for six hours. Failure defers another attempt for an hour. A foreground request can force a check. HTTPS redirects are disabled. The [XMLTV parser limits](GUIDE.md) apply with a 4 MiB transfer cap, 16 MiB expanded cap and a cooperative 45-second budget per region. Only programmes in progress or starting in the next 24, 48 or 72 hours according to the device profile are retained automatically. A stale, cancelled or empty import leaves the previous region intact. Expired shows disappear from queries and are reclaimed upon replacement. Foreground refresh removes snapshots older than 96 hours, including the maximum event duration.

Exact channel identifiers have priority. For regional files excluding the multilingual Persian feed, display-name matching only considers stations registered in the chosen country. The Turkish matcher folds accents, dotless i and common HD/SD suffixes while excluding ambiguous names.

The automatic store keeps up to twelve snapshots including [additional XMLTV sources](EXTRA-GUIDE.md) and 20 MiB total, with preference for Persian and newer regions. Temporary staging files and the separate user-supplied guide are outside that budget. Opening a channel prioritizes its unexpired manual schedule. Title search merges available snapshots, deduplicating equal channel IDs and start times, with a maximum of 256 results. Clearing the manual guide leaves automatic snapshots in place.

## Source checks on December 27, 2026

Both checked Persian community exports had expired by June 10, 2026. The regional Iran fallback contained 157 programme rows with three matching IDs (`GoldStar.ir`, `HispanTV.ir` and `T2TV.ir`) through December 29. This regional sample provided no current IRIB schedule. A separate KASHI_IRIB_EXPORT replay of the domestic file at noon UTC produced 78 entries for 21 channels on the host test profile. The Turkish export contained 14,931 rows across all channels through December 31. These counts describe the input before filtering. No schedule is bundled with the app.

The offline tests inject fixtures to check fallback, retention, expiry, query normalization and manual override. For the optional historical replay, set `KASHI_IRAN_EXPORT` and `KASHI_TURKEY_EXPORT` to the matching local regional XMLTV files. Using a fixed clock of December 27, 2026 at 12:00 UTC, the Android parser stored 115 programme rows from the Iran fallback and 912 from the Turkish export. Validate matching and content rights for each provider before distribution.
