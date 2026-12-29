# Persian listings in 0.20.0

At 10:40:15 UTC on December 29, 2026 the [local report](guide-0.20.csv) compared the previous public snapshot with fresh collection. Counts use distinct Persian service IDs with a real programme overlapping the next 24 hours. The previous snapshot had 58 at its original publication, of which 55 were still in range at this check.

| Input | Services in 24h | Current | Current and later | Listings in 72h | Gzip bytes |
| --- | ---: | ---: | ---: | ---: | ---: |
| Prior public snapshot at the comparison time | 55 | 33 | 32 | 1,508 | 24,952 |
| Automatic | 62 | 35 | 34 | 2,003 | 27,525 |
| Combined with valid reviewed and prior data | 62 | 37 | 36 | 2,035 | 30,488 |

Seven services gained coverage at the same clock. Tamasha was an existing reader. Added coverage included [Pooya and Nahal](POOYA20.md) under one station ID and the [Radio Farda satellite television grid](https://www.radiofarda.com/schedule/tv/97). The TV grid requires a selected date, the correct service number and Tehran clock. Generic online placeholders are omitted. [Persian iFilm](DOMESTIC20.md) was unavailable at this measurement.

The other four gains came from the [evening reader](../tools/evening20.py). The [4U Family](https://t.me/EPGnews/174584), [NewFlix](https://t.me/EPGnews/174590), [Setareh TV](https://t.me/EPGnews/174592) and [Khane Honarmandan](https://t.me/EPGnews/174595) bulletins yielded 3, 4, 3 and 3 intervals in local replay. Each needs a matching caption, broadcast identifier, date on the image and reviewed layout. NewFlix uses printed durations. Other programmes end at the next confirmed start. Where Persian clocks are hard to read, the publisher requires an exact match to the reviewed clock pixels. Template changes, OCR errors and expiring posts can reduce accuracy or coverage.

The [public report](https://github.com/sadrazkh/kashi-live/blob/guide-v1/stations.csv) distinguishes automatic, delivered-only, later-only, recently missing and unobserved stations. An absence does not identify the cause. The [history](https://github.com/sadrazkh/kashi-live/blob/guide-v1/coverage.json) tracks up to 42 UTC slots. The 81-station target remains open. The report and all OCR work stay off the TV.

## Additional official bulletin

After that sample, the publisher gained a [Velayat reader](../tools/velayat20.py). It checks the Tehran publication date, the official account and caption, Solar Hijri day and month, weekday on the card, Telewebion station footer and exact clock and title crops. [December 28](https://t.me/velayattv/3736) and [December 29](https://t.me/velayattv/3770) both supplied two recurring rows. One programme ended at 20:40 on Monday and 20:45 on Tuesday. Only adjacent main starts qualify. The two repeat columns and other editions are excluded. Neither this reader nor any new service is added to the earlier measurement retroactively.
