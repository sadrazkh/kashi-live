# Satellite schedules in 0.17.0

The [publisher adapter](../tools/satellite16.py) now reads the daily cards for [FX1](https://t.me/FXTVFANS/7998), [FX2](https://t.me/FXTVFANS/7999) and [4U TV](https://t.me/EPGnews/174510). Only the GitHub publisher needs the OCR environment. Per run this adds one bounded public bulletin page and up to two dated images per additional station within the existing time limit. No account or Android task is involved.

The station marker and caption date must match the posted layout. The reader checks the date printed on the image and compares two clock reads. Adjacent verified programme starts must be no more than three hours apart. The reader deliberately skips repeats, disconnected clock pairs, unreviewed 4U clock shapes, and the final unbounded title. FX2 uses the left evening column. A limited set of reviewed Persian titles is required for FX2 and 4U because scale variants sometimes misread the same word. Strict checks can leave gaps, and future layouts may require another review.

On December 29, 2026 in Tehran a fresh collection with OCR produced 13 intervals across seven stations. The added five were verified against their dated images.

| Station | Tehran time | Programme |
| --- | --- | --- |
| 4U TV | 15:00–17:00 | خدا همان خداست 2026 |
| FX1 | 17:00–18:00 | SHANBEH SHABA BA SINA E28 |
| FX1 | 18:00–19:00 | KHORDADIAN DANCE SHOW E4 |
| FX2 | 18:30–19:00 | وقت ماجراجویی |
| FX2 | 19:00–19:30 | زنده باد شاه جولین |

These are partial future listings. They do not establish a full schedule or ongoing availability. Use `python -B tools/test_satellite16.py` to check station and date selection, missing boundaries and conflicting title readings offline.
