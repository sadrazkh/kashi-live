# Local programme guide

Select an XMLTV file in settings using the Android document picker. Plain XML and gzip are detected by content. A file supplied by a cloud document provider may need a network connection during import. Once the import succeeds, the app reads the schedule locally. Choose a file that you are entitled to use. No programme data is distributed with the APK.

Import a fresh file when the old schedule expires. Each import replaces the previous schedule. Clearing the guide removes the local schedule and leaves the original document untouched. Cancelling an import, reading an invalid file or finding zero usable programmes preserves the previous data. The box must have a document picker for file selection.

## Matching and timing

- Exact catalog IDs such as `IRIB1.ir` and the current personal playlist's `tvg-id` values take priority. Import the playlist first and reimport the guide if those identifiers change. Otherwise put a `channel` element before its programmes and provide a `display-name` matching a unique catalog name or Persian display name. Punctuation and script variants are normalized. Ambiguous matches and generic English labels such as “Family” or “Series” are ignored. A name match alone cannot establish regional identity.
- Each programme needs a channel, a nonempty title and valid start and stop times. Persian titles take priority. The first title is the fallback. XMLTV numeric timestamps accept 12 or 14 digits, followed by a numeric UTC offset such as `+0330` or `-05:00`. Missing offsets, `UTC`, `GMT` and `Z` all mean UTC. Check the box clock and time zone before troubleshooting.
- Import retains in-progress and upcoming programmes starting within seven days and lasting up to 24 hours. Duplicate start times on the same channel retain the first row. For overlapping broadcasts, the most recently started active entry leads the schedule. A read returns up to 12 entries in the device time zone.

## Resource limits

The importer uses the platform XML pull parser, gzip reader and SQLite. Both encoded and decoded input are limited to 16 MiB. The maximum is 12,000 channel elements and 50,000 programme elements. Identifiers and titles are limited to 160 UTF-16 units. DTD processing is disabled. Avoid custom entity declarations. Descriptions, images and URLs are discarded. Use a regional subset for larger files.

The app builds a temporary indexed database in private non-backed-up storage, commits it, closes the database and atomically replaces the prior file. The source document and access grant are unnecessary after import. Cancellation is cooperative and may wait for an outstanding provider read.

## Viewing

Press Info or use the player menu to open the schedule without interrupting playback. The side sheet shows six rows per page. Back returns to the same stream. The schedule is checked again at a programme boundary or after one hour while open. Closing the sheet cancels the timer. No automatic download runs in the background.

## Device checks

Import a small current XMLTV file, open a matching channel, check the displayed time against the broadcaster and verify the next title. Repeat offline after restarting the app. Try an expired guide and a broken gzip file, verify that the old data survives and then clear the guide. Test a box without a document picker as well.

A [community XMLTV source](https://github.com/Samhouston010/persiana-tv-epg) supplied the historical replay fixture. Its downloaded schedule was already expired at verification time. The app does not ship this document or contact this provider. The optional host test uses `KASHI_GUIDE_EXPORT` pointing to a local XMLTV snapshot containing IRIB1 on June 7, 2026. The simulated date is confined to that test.
