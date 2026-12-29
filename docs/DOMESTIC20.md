# Persian iFilm schedule

The [Persian iFilm schedule](https://fa.ifilmtv.ir/Schedule) publishes dated JSON for the Persian edition. The [reader](../tools/domestic20.py) uses the same station ID as the original www host, `iFilmPersian.ir`. The separate iFilm 2 edition retains its own ID. The publisher should count each station once even when both Persian hosts work.

At 07:08:35 UTC on December 29, 2026 the Persian host returned 24 named starts for that Tehran date. Thirteen intervals were still current or upcoming, from 10:00 through 23:00 Tehran time. The current programme was فاصله‌ها. The next day's request repeated the December 29 timestamps, so the reader discarded that response and omitted the unbounded 23:00 start. An earlier run failed validation on both days. This source can add one station when available.

The shared iFilm parser checks each embedded timestamp against the requested Tehran date, the printed local time and the GMT clock. The Persian reader rejects unordered starts. Successive verified starts bound each programme for up to three hours. Expired intervals and clock-only titles are excluded. No Android changes are needed.

The [Varzesh](https://varzeshtv.ir/conductor), [Omid](https://omidtv.ir/conductor), [Ofogh](https://ofoghtv.ir/conductor) and [Pooya](https://pooyatv.ir/conductor) timetable pages showed the requested dates but lacked programme rows for December 29 and 30. The [Sepehr export](https://github.com/Samhouston010/sepehr-irib-epg) had no additional identifiable province with a current named schedule during this check.

Run `python -B tools/test_domestic20.py` for five offline checks.
