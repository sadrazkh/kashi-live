# Live 0.27.0 review

No new station identities passed review. The Persian goal of 301 needs 54 more verified stations. No direct Nat Geo service passed. See the [GEM](GEM27.md), [Persian](FARSI27.md) and [sports](SPORT27.md) reviews. The catalog includes 16 more paths and keeps the last actual arrivals.

## Discovery

Four [structured directory adapters](../tools/index26.py) cover flat JSON rows, arrays of URLs and a streams wrapper. They returned 204, 206, 213 and 79 rows from saved public files before catalog deduplication. These are untrusted leads. Only reviewed paths enter the app. The weekly scan can examine up to 385 Git tree files plus existing lists. A replay of saved tree names gave 549 potential inputs before size checks. A live index request timed out, so this is not a measured successful fetch count. Prior health checks and reviewed pack publication continue unchanged.

## Emulator-only playback check

Build a separate application on a dedicated Android emulator. The harness is excluded from preview and normal builds. The CLI requires ADB, waits for each result and writes partial JSON after each completed check. It never takes a media URL from the command line. Use only authorized stations.

```sh
./gradlew assembleDebug -PliveProbe=true
adb -s emulator-5582 install -r app/build/outputs/apk/debug/app-debug.apk
python tools/playback27.py --serial emulator-5582 --mode backup --out gem.json
python tools/playback27.py --serial emulator-5582 --mode recovery --out recovery.json GEMFood.tr
```

Modes include primary, backup, all, recovery and mirror. Recovery deliberately starts with a missing asset then uses the original primary. Mirror is limited to reviewed cp13 paths for Food 2 and Kids. Errors and timeouts produce a nonzero exit status. Verification requires the built-in sustained playback callback, the expected source and continued decoder output. A timeout can include first frames. A missing language code does not prove the track is absent.

The initial API 34 test used the nine pre-existing GEM alternate addresses. Fit, Food, Classic, Comedy, Entertainment and Junior passed. Bollywood passed on retry. Food 2 and Kids did not sustain playback in either round. The automatic recovery check on Food rendered 212 additional frames at 1280x720 after the forced failure. These short checks do not measure uptime. The five new cp13 mirrors had advancing playlists and are not independent providers.
