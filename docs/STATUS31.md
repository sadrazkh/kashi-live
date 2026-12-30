# Kashi Live 0.31.0 preview

The app uses the existing Android player, update scheduler and local database. Sync Live sources, assets and live_version 0.31.0 when integrating. No new Android libraries, permissions, activities or services are required. The compatibility target remains Media3 1.4.1.

## Availability

In Channel categories, choose Persian, Dari & Tajik for a combined listing. Use the original Persian filter for Persian-tagged stations only. [The search results](FARSI31.md) explain why coverage remains below the 301 target. The [nature review](NATURE31.md) includes the failed National Geographic checks.

The regular discovery job compares public listings against the catalog, backup addresses and optional packs. It now recognizes additional language tags, includes four additional directory inputs and rotates up to twelve new same-layout HLS candidates per run. The highest priority is given to GEM Food 2, GEM Kids and National Geographic within the approved host patterns. Only public, explicitly matched HTTPS layouts qualify for the two metadata checks. Results contain fingerprints, host names and numeric observations. No automatic installation of unreviewed leads occurs.

The existing lineup workflow publishes a compact approved update to the lineup-v1 branch. It now delivers six previously bundled GEM mirrors to compatible clients as well, increasing the link supplement from 18 to 24 entries. They are for Bollywood, Classic, Entertainment, Fit, Food and Junior. The app deduplicates matching URLs and retains the previous valid file on an invalid update. New catalog-only stations require a new app build. No private server or device-side directory crawl is needed.

## GEM tests

[Source evidence](GEM31.md) covers the primary and alternate addresses. For the two known interlaced routes the player watches the output buffer counter. It rejects a frozen picture after four seconds without progress or fewer than twelve frames per second across a six-second observation window. A failure revokes earlier success for automatic selection. Existing manual testing remains available. Other channels retain the eight-second freeze check. A working primary is still needed if the box cannot decode its alternate.

Use the debug-only activity on an isolated emulator. Run each command separately. The first two commands require the Android SDK.

```sh
./gradlew assembleDebug -PliveProbe=true
adb -s emulator-5582 install -r app/build/outputs/apk/debug/app-debug.apk
python tools/playback27.py --serial emulator-5582 --out gem.json --seconds 600 --mode primary GEMFood2.tr GEMKids.tr
python tools/playback27.py --serial emulator-5582 --out return.json --seconds 30 --mode return GEMFood2.tr GEMKids.tr
python tools/playback27.py --serial emulator-5582 --out software.json --seconds 30 --mode software GEMFood2.tr GEMKids.tr
```

The return probe starts on the backup and measures sustained playback after a switch to the primary. A healthy backup that never switches does not establish a successful return. The software probe restricts AVC to installed software decoders for diagnosis. Its results do not enable software decoding by default. A new test must be run on a physical TV box before assuming interlaced support there.
