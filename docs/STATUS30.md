# Kashi Live 0.30.0 preview

## Choosing video quality

Press OK during playback and select Quality. The same menu is under Settings. Select All channels or This channel before choosing a value. Use default clears a channel override. Choices survive source changes and app restarts. Up to 256 channel exceptions are retained. Legacy quality settings migrate on read.

The menu offers supported video heights reported by the active source. Audio, unsupported video and trick-play tracks are excluded. A single-height feed has no artificial lower or higher choices. On a new source a missing height becomes an upper preference, subject to Media3's ability to exceed it when necessary for playback. Switching sources remains available in the source picker. Auto adapts to bandwidth and can temporarily step down after buffering. A manual height does not trigger this automatic step-down. Data saver favors the lowest bitrate when multiple heights are available.

The picture size is read from the video renderer. The menu refreshes when the source reports available heights. After a manual switch, if the decoder takes the chosen height but the output still reports the previous size for four seconds of observation, the player prepares the same item once. This can briefly interrupt playback. It keeps the VOD position or resumes from the default live position. It is disabled for local timeshift. The mode and current picture can differ while a selection buffers or a source changes. Reported frame rate is the stream's nominal frame rate. Where average video bitrate is available the hourly estimate uses decimal GB and excludes audio and transport overhead. When average bitrate is missing, an approximate rate can instead be calculated from a recent video segment and its media duration. This sample can include muxed audio and transport overhead and may vary with the scene. The last transfer speed, when shown, is labeled separately. HD, FHD and 4K on channel cards refer to sustained pictures seen on this device in the past 24 hours with local history enabled.

## Catalog

The bundled catalog contains 6,783 stations and 9,827 addresses. There are 259 Persian-tagged stations and 291 sports stations. A further 42 distinct Persian stations would be needed to reach 301. The new [Nima TV 24 listing](FARSI30.md) uses a third-party host. Of 18 GEM stations, 14 have alternate addresses. Six gained a third address on the same provider as their second. [GEM observations](GEM30.md) distinguish playlist and decoder evidence. [Sports and National Geographic](SPORT30.md) records the additional sports path and unresolved National Geographic feeds.

The existing automatic review now samples the new paths and collects bounded numeric frame rate and average bitrate declarations when present. These measurements run in CI. The Android app reads playback metadata from streams it already plays. No server, new runtime dependency, permission or component is required. When integrating, update Live sources, assets and live_version together. The host compatibility target is Media3 1.4.1.

## Reproducible playback test

With FFmpeg on the development machine, create a short two-height test pattern and package it only in the opt-in debug app. Use a dedicated emulator and replace the serial as needed.

```sh
python tools/quality30.py
./gradlew assembleDebug -PliveProbe=true
adb -s emulator-5582 install -r app/build/outputs/apk/debug/app-debug.apk
python tools/playback27.py --serial emulator-5582 --out quality.json --seconds 30 --mode quality FixtureHigh.live FixtureLow.live
```

A pass requires a different requested height, the matching override and selected track, agreement between decoder input, renderer and UI, frame progression and sustained playback. The fixture is synthetic video with silence. No FFmpeg code or test media is included in the preview. The same command accepts a real catalog ID. A single-rendition feed cannot verify switching. Normal playback probes also accept 300 seconds. The probe can terminate early on a terminal failure.

## Android 14 playback results

The dedicated emulator used the Goldfish H.264 decoder. With the initial implementation a 480 to 240 switch fetched the right segments but the renderer continued to report 480. With the one-shot recovery, both 30-second local tests passed. The first switched from 854×480 to 426×240 and the second from 426×240 to 854×480. These probes exercise the production player through a debug activity. Robolectric tests cover the remote menu separately.

BBC Persian exposed 216, 288, 396 and 540. Switching from 396 to 216 passed with 653 additional frames. TRT World exposed 360, 480, 720, 1080 and 1440. Its first run reached 360 from 1080 but failed the gap check at 10.183 seconds. The repeat started at 480 and reached 360 with a maximum gap of 2.671 seconds. Network timing and decoder behavior can vary. No physical TV box was tested.
