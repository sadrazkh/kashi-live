# Domestic guide review for 0.17.0

The [Sepehr community XMLTV export](https://github.com/Samhouston010/sepehr-irib-epg) has several stations with an empty ID. The publisher can now recover one specific station, Quran TV (QuranTV.ir), when several independent checks agree.

- Require one Quran TV channel declaration, its exact Persian name and the reviewed television icon. Its immediate neighbours must be the verified Persian iFilm and Salamat TV declarations.
- Require a single corresponding empty-ID programme block between these same two unambiguous programme runs. Reject a separate Quran ID, duplicate neighbour runs, unsorted or repeated starts, malformed timestamp formats and missing identification.
- Require at least two exact Quran TV station ident titles within the block. These identifiers help match the channel and are excluded from the published listings. Filter short fillers, generic clock ranges and overlapping durations as in the [regional adapter](REGIONAL16.md).
- Keep other empty-ID entries unassigned. The sample included clock-only placeholder rows on several services. A source that changes its order, naming or icon may temporarily lose coverage until reviewed again.

The public export at 22:19:15 UTC on December 28, 2026 supplied 737 retained intervals across 11 stations, including 100 on Quran TV. Coverage can overlap the official [national schedule](https://iribtv.ir/conductor?ch=qurantv) during daytime. The direct Channel One and Varzesh schedules still lacked usable local-day entries at the overnight check. No new client downloads, permissions or services are needed. No clock offsets or dates were altered.

Recheck with the existing offline suite using `python -B tools/test_regional16.py`. The fifth test includes malformed identity, conflicting channel ID, missing station identifiers, duplicate declarations, out-of-order clocks, filler rejection and an unrelated blank run.
