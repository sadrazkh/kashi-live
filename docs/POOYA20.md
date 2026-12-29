# Pooya and Nahal on the children's channel

The publisher reads the [Pooya morning bulletin](https://t.me/EPGnews/174567) and the [Nahal afternoon bulletin](https://t.me/EPGnews/174568) separately. Both specify Badr 11881 H 27500 for Tuesday 8 Dey. The [broadcaster describes the shared frequency](https://t.me/s/pooyatv?q=%23%D8%AA%D9%84%D9%88%DB%8C%D8%B2%DB%8C%D9%88%D9%86). The first printed Nahal programme starts at 14:00 Tehran time. Both blocks produce only `PooyaTV.ir`. The separate layout key in `satellite16.py` keeps the two images distinct during collection. Captions naming Plus fail the station check.

With `KASHI_OCR=1`, the existing publisher fetch limits and deadline apply. The Nahal reader requires the 569 × 800 layout, a recent EPGnews caption, the exact station name on the image and a matching printed weekday, day and month in Tehran. It recognizes clock digits separately and compares title shapes against a small reviewed vocabulary at several thresholds. Each accepted reading requires agreement across at least two passes. There are no saved date-to-programme assignments. A change in font, layout or title can reduce coverage.

Replaying the saved December 29, 2026 bulletin at 14:00 Tehran produced 12 intervals through 19:30. The unconfirmed 14:30 and 17:30 titles left gaps of 30 and 20 minutes. Only adjacent printed starts can bound an interval, with a one-hour limit for Nahal. The 19:30–22:00 gap exceeds that limit and the final start has no end. The reader ignores expired intervals and never fills the gap between the two cards. This single replay does not establish coverage on subsequent days.

Run `python -B tools/test_guide20.py` for the offline tests.
