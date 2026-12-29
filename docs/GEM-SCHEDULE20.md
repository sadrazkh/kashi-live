# GEM schedule review for 0.19.0

The [publisher reader](../tools/gemauto14.py) now uses the repeat times printed on the [Pixel daytime](https://t.me/gemtvhub/22149), [Pixel evening](https://t.me/gemtvhub/22150) and [Bollywood](https://t.me/gemtvhub/22145) cards. Each accepted interval ends at the next printed start. The reader leaves out the Pixel 09:00 repeat because the weekday title could refer to the previous day's programme. A 19:30 Pixel showing can run to 20:00 only on a date shared by both cards. A listed start alone does not establish a duration.

The [second Bollywood page](https://t.me/gemtvhub/22146) and [second Classic page](https://t.me/gemtvhub/22154) are valid for one publication only. Each needs its own Telegram post number, Tehran posting date and exact full RGB image checksum, including the printed date. The second Bollywood page can supply boundaries and evening titles only alongside the matching first page. The usual weekly cards still require a matching schedule image, reviewed mapping and date recognition.

For [GEM Classic](https://t.me/gemtvhub/22153), the five-hour gaps from Saturday through Thursday do not establish film lengths. The second page lists successive Friday screenings at 17:00, 19:30 and 22:00 Tehran time on January 1, 2027. The first two slots qualify as consecutive 150-minute film slots. The last has no closing boundary. The card expires without rolling forward.

## Local verification

A replay of the saved public Telegram page and JPEGs at 10:23 Tehran on December 29, 2026 yielded 36 Pixel and 27 Bollywood intervals in the next 72 hours, including the programme in progress on both channels. The earlier published snapshot had 12 and 15 respectively. Replaying at the same time on December 30 included both Friday Classic slots. Neither replay had overlapping intervals on any individual GEM station. These counts depend on the clock and available cards. The replay does not establish that a hosted publisher retrieved the same images.

Run `python -B tools/test_gemauto14.py` and `python -B tools/test_gemguide13.py` for offline checks.
