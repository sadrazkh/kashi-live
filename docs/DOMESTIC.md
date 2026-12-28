# Official domestic schedules

## Scheduled export in 0.10.0

The standard-library [collector](../tools/domestic10.py) requests 15 fixed station keys from the [national timetable](https://iribtv.ir/conductor) and two dates from [Persian iFilm](https://www.ifilmtv.ir/Schedule). The export runner makes these requests. It sends no viewer data. Each page is limited to 768 KiB before and after decompression. Redirects are rejected. A missing or malformed response leaves other stations available.

The portal sometimes returns Channel One for an unknown key. The collector checks both the station heading and the Gregorian date in Tehran. It combines published minute starts with explicit durations, keeps the longest programme at a duplicate start and clips overlaps. Persian iFilm uses a different edition from iFilm 2. Each iFilm epoch must agree with the requested day, the Tehran clock and the GMT clock. The next published start supplies the end, up to a three-hour interval. The last entry is omitted until another confirmed start is available.

At 2026-12-28 15:59:15 UTC a live run returned 337 unexpired entries on 13 distinct stations, each with both current and later listings. This count overlaps the on-device guide. The next-day iFilm request returned the current day and was rejected. The current-day response supplied four usable remaining intervals. The portal had no remaining Channel Three entries and no usable Pooya or Omid entries. Run `python -B tools/test_domestic10.py` for the offline checks.

### Provincial coverage

The [community export](https://github.com/kgkaku/IRIB-Live-Channels-Playlist/blob/main/epg.xml) collected at 15:56 UTC on December 28 contained 399 entries. The [official Channel One table](https://iribtv.ir/conductor?ch=tv1) placed کتاب یک at 17:34 in Tehran. The export labelled it 17:34:48 UTC. Twenty-seven news titles gave times matching the supposed UTC clock to within a minute. For example, the 17:00 Khuzestan bulletin started at 16:59:49 +0000. The latest end was 19:02:49, earlier than the 19:26 Tehran collection time when interpreted as local time. The scheduled export excludes this source. HTTPS handshakes for the Fars, Isfahan and Tabriz regional portals timed out. None of these checks established future provincial schedules.

## On-device sources

Version 0.8.0 also checks the national portal for [Namayesh](https://iribtv.ir/conductor?ch=namayeshtv) and [Tamasha](https://iribtv.ir/conductor?ch=tamashatv). A valid response must carry the requested station in its page title and the correct Tehran calendar date. The December 27 snapshot supplied Namayesh listings. Tamasha had a dated heading and an empty timetable. To replay these extra responses, add files named `guide8-namayeshtv` and `guide8-tamashatv` under `KASHI_DOMESTIC_DIR`.

The [Telewebion archive client](https://github.com/sepehr071/telewebion-mcp) describes an episode log with a delay. Reusing previous broadcasts as future programmes would introduce incorrect recording times. The [community IRIB export](https://github.com/kgkaku/IRIB-Live-Channels-Playlist) included 27 distinct station keys on December 27, including past entries. The Sepehr community export contained no programmes. Reachability checks for provincial broadcaster pages timed out from the development network. Only successfully parsed, unexpired titles contribute to coverage.

Personal XMLTV imports now recognize explicit Telewebion channel IDs such as `telewebion:abadan`, regional names such as `شبکه استانی سهند HD` and unique broadcaster-prefixed display names. Conflicting names are skipped. A bare key like `tv3` is only mapped by the broadcaster-specific importer or its recognized XMLTV generator. This prevents accidental matches to similarly named channels worldwide.

The domestic adapter requests the dated programme pages from [One](https://tv1.ir/conductor), [Two](https://tv2.ir/conductor), [Three](https://tv3.ir/conductor), [Four](https://tv4.ir/conductor), [Tehran](https://tv5.ir/conductor), [Education](https://tv7.ir/conductor), [Sports](https://varzeshtv.ir/conductor), [Nasim](https://tvnasim.ir/conductor), [Documentary](https://doctv.ir/conductor), [Health](https://salamattv.ir/conductor) and [Quran](https://qurantv.ir/conductor). Each has a fixed local catalog ID. These sites can see the network address. All requests use the same public page paths regardless of the viewer's queries, history or favorites.

The network reader uses sequential HTTPS, no redirects, a 640 KiB decoded limit per page and a cooperative 35-second download budget. Timeouts may extend an in-flight read. After a successful batch, automatic checks resume at 00:05 in Tehran. Failures wait two hours. Manual refresh bypasses the timer. The client reads only dates, start times, durations and programme names. It never renders a page or downloads page assets. There is no new runtime dependency.

The calendar marker must match the current Gregorian date in Asia/Tehran. Persian display labels are not used to infer the day. The adapter handles the documentary site's separate markup. It limits table or list rows, drops invalid times, keeps the longer entry at duplicate minute starts, clips overlaps and aligns sub-minute rounding gaps. A page must have a closing HTML tag and at least two valid rows. Changes to provider markup, regional availability, incomplete pages or stale dates can reduce coverage. A successful import can keep still-valid data for missing stations through the shared guide store.

## Replay

To repeat the December 27, 2026 noon UTC measurement, set `KASHI_DOMESTIC_DIR` to a local directory containing the eleven archived UTF-8 pages named `dom6-<host>`, for example `dom6-tv1.ir`. Run `DomesticGuideTest`. The test counts stations with future or current programmes separately from stations broadcasting a listed programme at that instant. These dated fixtures are local verification inputs and are excluded from distribution. Review provider terms before distributing data.
