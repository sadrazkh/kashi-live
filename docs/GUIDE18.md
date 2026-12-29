# Persian guide evidence for 0.18.0

The existing publisher OCR job now checks [Persiana Fight bulletins](https://t.me/EPGnews/174454) alongside other satellite schedules. Only the daytime card of a three-image album qualifies. The Persian caption date, printed date, FIGHT label, clocks and a small set of reviewed titles must agree. Each interval needs an adjacent end boundary within three hours. The Android client has no new dependency or request.

A historical replay of the December 28, 2026 card yielded four intervals from 16:15 to 21:30 Tehran time. The December 29 morning bulletin check did not provide a matching Fight card. These replay results contribute **zero** current stations. Do not shift dates or infer coverage from adapter count. Run `python -B tools/test_satellite16.py` for the offline checks.

## Measurement

The [per-station audit](guide-0.18.csv) uses 05:54:29 UTC on December 29, 2026. A station counts once if at least one valid interval intersects the next 24 hours. The published format can include up to 72 hours. Totals below count all retained intervals. No additional runtime service or Android OCR is required.

| Input | Stations within 24 h | Current and later | Listings | Compressed bytes |
| --- | ---: | ---: | ---: | ---: |
| Automatic providers only | 56 | 31 | 2,454 | 35,629 |
| Local merge with dated inputs and previous snapshot | 56 | 33 | 2,488 | 39,549 |

The preceding public snapshot still covered 54 stations at this clock. The published history contained only two four-hour samples when inspected. Its counts were 47 and 54. The 81-station goal needs 25 more eligible services at this local measurement. Changes in availability can also reflect time of day. Some official feeds were empty or unavailable. The publisher excludes unnamed provincial time slots, expired programmes and cards without matching dates. None of those gaps were filled with invented data.

The new on-device filter looks at the viewer's installed listings. XMLTV imports prefer a title tagged with the selected UI language when available. Existing listings keep their stored title until replaced. Changing language does not generate translations, trigger a download or alter the stream selection.
