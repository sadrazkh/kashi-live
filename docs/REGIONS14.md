# Domestic timetable checks for 0.14

The December 28, 2026 review around 19:45 UTC found no additional usable domestic source. Keep [Baran](PROVINCES13.md) and the [national collectors](DOMESTIC.md) active. Do not include the following observations in coverage totals.

- The official [Ofogh](https://ofoghtv.ir/conductor), [Pooya](https://pooyatv.ir/conductor), [Omid](https://omidtv.ir/conductor) and [Nahal](https://nahaltv.ir/conductor) timetable pages contained headings but no timed programme rows. The [national portal's ofoghtv key](https://iribtv.ir/conductor?ch=ofoghtv) returned Channel One, so retaining the independent station-name check matters.
- The [Telewebion community export](https://raw.githubusercontent.com/kgkaku/IRIB-Live-Channels-Playlist/main/epg.xml) ended at 19:02:49 UTC by its declared offset. No interval was still valid. The [Sepehr community file](https://raw.githubusercontent.com/SaifAHussain/EPG-IRIB/main/epg.xml) only contained Quran TV and radio, with no entries after February. The Sepehr timetable API returned HTTP 401 for the two days sampled.
- The latest matching [Kurdistan TV](https://t.me/s/Kurdirib?q=%D8%AC%D8%AF%D9%88%D9%84%20%D9%BE%D8%AE%D8%B4) bulletin was dated January 8, 2026. The [Semnan bulletin](https://t.me/s/sedayesorkheh24/127125) listed radio. The [recent national news schedule](https://t.me/ostaniha/19974) listed starts across different stations with possible holiday exceptions and no confirmed ends. These cannot supply bounded intervals for a specific regional television channel.

These results describe the test network and collection time only. A fresh regional schedule needs station, date, timezone and a confirmed end or next consecutive start for each programme before inclusion.
