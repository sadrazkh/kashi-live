# Kashi Live preview verification

## Version 0.24.1 preview

Version code 26. The [corrected catalog passed GitHub verification](https://github.com/sadrazkh/kashi-live/actions/runs/52543745598) before the version bump. A comparison with v0.24.0 showed that the only logical change in SQLite was the provenance digest of farsi24.json. Both LF and CRLF Git archives of the correction produced matching digests for all 23 inputs. SQLite integrity checks passed. The corrected catalog SHA-256 is d4594bea45886ba0d645d10d56c007af50fc9de9f6aff72eca04679acc71de5c.

## Version 0.24.0 preview

Version code 25. The aligned preview is 1,953,895 bytes, 888 more than 0.23.0. Its SHA-256 is b7ccea7c4cb71f4e836e943c07b1a2186afe9520f4814bf3fd4eac3591a75a2b. The signing certificate matches the previous preview. All 194 Android tests and 133 Python tests passed locally. The isolated Media3 1.4.1 compile passed. The local JVM retained the guideKeys JIT exclusion.

The first Windows build used CRLF in farsi24.json. The initial tagged checks failed after Git normalized it to LF. The corrected 6,757-channel catalog uses the committed LF bytes and has SHA-256 d4594bea45886ba0d645d10d56c007af50fc9de9f6aff72eca04679acc71de5c. All 133 Python tests passed in a clean archive of the staged tools and assets. The APK hash above describes the initial preview. All old term and stream rows survived. Five existing category assignments were expanded. The database has 9,748 streams, 241 Persian entries and 285 sports entries. See [discovery and schedules](DISCOVERY24.md) for scope and limitations.

An Android 14 emulator upgraded from 0.23.0 and displayed 6,837 services with the previous pack choices. After ADB text input the system keyboard was visible once and consumed navigation until Back. On a separate cold launch it was hidden and Down focused the first card. Searching telewebionsport, selecting the first result and opening the player showed live status and 1920×1080. Other new paths were checked at playlist level only. Long tuning, independent failover, phone pairing and device-specific network behavior remain unverified. UK guide matching was tested with a synthetic personal playlist. No UK playback was claimed.

Integration requires syncing all Live sources and assets and updating live_version. No new permission, dependency, Android component or service.

## Version 0.23.0 preview

Version code 24. The aligned preview is 1,953,007 bytes, 6,843 more than 0.22.0. Its SHA-256 is 6dfbcd266e92a763c15db65164ab69763a335ae9a6bb1e830446835e8902114c. The signing certificate matches the previous preview. All 192 Android tests and 126 Python tests passed locally. The separate Media3 1.4.1 compatibility build compiled successfully. The local JVM retained the guideKeys JIT exclusion.

The APK contains 6,752 stations, 9,741 stream rows, 236 Persian and 280 sports entries. All channel, stream and term rows from 0.22.0 are retained. Rebuilding from pinned inputs reproduced the catalog SHA-256 a866aa4d90af533319e9dab63db285d5345d56d975e1ef6345241d4a4746f055. Catalog, arrivals, pack hosts and backup assets in the APK matched their sources. A second public provider for the 13 GEM services remains unverified. The Persian count excludes Dari-only channels, additional URLs and imported playlists.

The published edition, legacy feed and four pack files matched local output byte for byte. All 16 pack combinations passed offline publisher checks. Android tests covered selective fetch, bad checksums, removal, restore and retries after catalog replacement. A dedicated Android 14 emulator with a 1080p display retained all four selections across an in-place preview upgrade. The final build automatically reached 6,832 entries on the unmetered test connection. Clearing all four packs through Settings reduced the count to 6,758. Selecting them again restored 6,832. The system keyboard remained hidden at launch.

Searching for persianasports found all four services. Short tune tests showed live status and 1280×720 for channels 1–3 on the release candidate. Channel 4 failed once and reached 1280×720 on retry with the final APK. The directory labels the streams Iran only. Long playback, event availability, audio language, real boxes and phone pairing remain unverified.

Integration requires syncing Live source and assets including pack-hosts.txt and updating live_version. No dependency, permission, activity or service was added.

## Version 0.22.0 preview

Version code 23. The locally signed and aligned APK is 1,946,164 bytes, 23,624 more than 0.21.0. Its SHA-256 is 2a44878d72bf014300e2e8d85b812fc8330e8fd768fe207cb341b237b3dcc63d. The signing certificate matches the previous preview. All 190 Android tests and 120 Python tests passed locally. The isolated Media3 1.4.1 compilation succeeded. The local test JVM retained the previous guideKeys JIT exclusion.

The packaged database and arrivals file match the build inputs. The rebuilt catalog SHA-256 is 6192fdb0690037db2f7cf8dba1fdc6505dd727ec71baac76bcb718c66093ffd4. All previous channel, term and stream rows remain unchanged. The APK has 6,732 channels, 9,721 direct stream rows, 232 Persian channels and 274 sports channels. Of 101 new stations, one is Persian, six are sports or mixed sports and entertainment, and 94 are international. The count of Persian stations with multiple paths for the same feed and language reached 86. See the [two alternate paths](FARSI22.md), [sports evidence](SPORTS22.md), [international sample](FREE22.md), [GEM watch](GEM22.md) and [publication process](LINEUP22.md).

Offline Android tests exercised supplement installation, search, removal, reset, rejection and preservation of a working catalog. The first daily supplement adds six separate stations. Live polling, input from a paired phone, regional access, audio language, playback, sustained failover and recording still require testing on physical hardware. Advancing playlist sequence numbers establish only manifest activity at the times sampled.

## Version 0.21.0 preview

Standalone version code 22. The aligned, signature-checked APK is 1,922,540 bytes, up 22,057 from 0.20.0. SHA-256 is bd505771b7a256fa87e807e1e7b824a5b58f19bb5a481f561320071b87b3f686. The signing certificate matches the previous preview. The offline suites passed 188 Android tests across 38 suites without skips and 116 Python tests. The isolated Media3 1.4.1 compilation succeeded. The local JetBrains test JVM excluded Catalog.guideKeys from JIT compilation as in 0.20.0.

Two pinned builds produced the same catalog SHA-256 of 578bf8ff7a4d53bb9d61b11e8ceca79fe2d06568cb87e5c2c8409b99b4934bdb. The packaged database and arrivals.txt matched the build inputs byte for byte. Comparing all rows against 0.20.0 found zero removed or changed channels, streams or search terms. The 100 distinct new IDs matched arrivals.txt exactly. The additional Iran Press address follows the existing primary. Persian stations with multiple same-feed sources increased from 84 to 85. Category counts overlap. Sports went from 241 to 268, documentary from 96 to 115, kids from 168 to 184, animation from 59 to 70 and movies from 251 to 260.

The [Persian](screenshots/groups-fa.png) and [English](screenshots/groups-en.png) category screens were rendered in Android tests at 960 × 540. The checks cover navigation, paging data, regional broadcast keys and bilingual searches. Mapping a broadcast key does not establish programme coverage. The prior [guide report](GUIDE20.md) remains a dated measurement. No new 24-hour guide count was measured here.

See the [Persian](FARSI21.md), [sports](SPORTS21.md), [international](FREE21.md) and [GEM](GEM21.md) checks for playlist evidence. Playback on a physical Android TV, regional access, long sessions, recording, live failover and remote input from the paired phone still need device testing.

## Version 0.20.0 preview

Standalone version code 21. The aligned, signature-checked preview is 1,900,483 bytes, up 4,472 bytes. SHA-256 is abea9512d82bd527718873b6d87813de183dcef9d05f5ca8e2dcc2128e8395c5. The certificate matches the previous preview. The offline test run passed 187 Android tests without skips and 114 Python tests. The isolated Media3 1.4.1 compilation succeeded. The local JetBrains JVM required a JIT exclusion for Catalog.guideKeys after a compiler crash. The exclusion affects the local test process only. CI uses Temurin 17 and discovers all offline Python tests.

[Persian settings](screenshots/settings-fa.png) and [English settings](screenshots/settings-en.png) are Android test renders at 960 × 540. Live failover, recording and phone navigation on physical hardware remain unverified. [Guide measurements](GUIDE20.md) and [stream findings](GEM20.md) have separate evidence requirements.

## Version 0.19.0 preview

Code 20. The signed preview is 1,896,011 bytes, up 4,744 bytes. SHA-256 is d9d3c21dead0ae15b7d67ec6562f23333466a34d73e37407550a065e14970395. Signing continuity and alignment passed. The standalone offline suite passed 184 Android tests with no skips, and 90 Python tests passed. An isolated build against the 1.4.1 Media3 archives compiled. The catalog remains at 6,531 channels. No new Android dependencies or permissions.

The [infrastructure check](https://github.com/sadrazkh/kashi-live/actions/runs/52465731219) passed on main. The workflow caches four Android images, verifies each file against [pinned hashes](../tools/robolectric.sha256), retries transient errors against two Maven Central endpoints and sets ROBOLECTRIC_JARS before the Gradle tests. Robolectric itself then resolves Android images offline. Normal Gradle and runner setup still require connectivity. The workflow also checks the APK size and compiles with the host's Media3 version. CI omits optional local fixture tests when their data files are absent.

Tests cover explicit HLS playlist termination, interruption recovery, copy cancellation, corrupt output, source and HD filters, transfer rate units and [category rendering](screenshots/groups-en.png). Android providers can decline the storage capacity query. Physical drive ejection, live recording failover, four-hour runs, hardware decoding and paired-phone interactions remain unverified.

The [local guide measurement](GUIDE19.md) found 57 distinct automatic services in 24 hours, below 81. [GEM source review](GEM19.md) verified advancing playlists and stream metadata, with no newly confirmed independent alternative.

## Version 0.18.0 preview

Code 19. The signed APK weighs 1,891,267 bytes, up 16,660 bytes. SHA-256 is 0aec466cd6b87f2a6cf6f1f9fa5daec2c210d688ae77186285de3a5abba5be32. Local checks passed 181 Android tests with no skips and 81 Python tests. The APK passed alignment and signing continuity checks. The updated sources also compiled in a separate Media3 1.4.1 project. No host project changes were made.

The tests exercise language selection and recreation, a mixed Persian and Latin accessibility query, device-independent audio priorities, guide boundaries, source changes, sample expiry and simulated removable storage. The split export test corrupts a second copy, verifies cleanup and tests successful readback of both parts. Native Robolectric renderings are available for [English home](screenshots/home-en.png), [Persian settings](screenshots/settings-fa.png), [English settings](screenshots/settings-en.png), [categories](screenshots/groups-en.png) and [recordings](screenshots/recordings.png).

The [guide audit](GUIDE18.md) found 56 automatic stations within 24 hours, 31 with both current and future shows. The target of 81 remains open. The catalog retains all previous channels, sources and terms. It has 6,531 channels and 9,517 sources, including 241 sports, 96 documentary, 168 kids and 59 animation stations with overlapping categories. See [new channel checks](FREE18.md).

Physical remote and phone testing, long background recording, actual USB removal, scheduled starts, broadcast geography and playback on a target device are outstanding. Verify that opening storage during playback restores the same source, that a recording continues across a language switch and that an exported copy survives app data removal on a disposable test device.

## Version 0.17.0 preview

Code 18. The signed standalone preview is 1,874,607 bytes, up 11,568. SHA-256 is 7f9207408bcc8263bb19e8e9a2df08dfd1b42656516c52e8fb0ff0db21671adc. Local verification passed 175 Android tests, 79 Python checks, APK alignment, signing certificate continuity and a separate Media3 1.4.1 compilation. All old stream, channel and search table rows remain present. The 6,528 channels include 240 sports, 94 documentary, 168 kids and 59 animation entries. These tags can overlap. See [stream sampling](FREE17.md).

The [development sample](guide-0.17.csv) at 22:20:23 UTC on December 28, 2026 had 46 fresh stations (1,610 listings) and 47 delivered stations (1,715 listings, 28,954 compressed bytes). Of these, respectively 21 and 22 had current and later shows. iFilm 2 used unexpired rows from the prior publication. The 0.16 snapshot still covered 43 at this clock. Quran TV, FX1, FX2 and 4U TV supplied additional schedules. This does not establish sustained coverage of 81. The public runner can see different providers.

No independent public GEM backup or free direct Sky Sports UK feed was confirmed. The app contains no built-in Sky Sports UK destinations. The new M3U input supports public, credential-free URLs. Hardware playback, recording continuity, actual phone input, regional rights and paired TV checks remain unverified.

## Version 0.16.0 preview

Standalone version 17 is 1,863,039 bytes, up 7,356 bytes. SHA-256 is a7c7f33983aaf9cfb2380478f36cd6e06b4fd0587dcf3349b0fd407f8c5ba97c. Alignment, certificate continuity, 172 Android tests, 75 Python checks and the isolated Media3 1.4.1 compilation passed. The previous catalog is a subset of this asset across all three channel, stream and search tables. The new totals are 6,487 channels, 9,473 links and 218 sports-tagged entries. The 222 Persian channels are unchanged.

At 21:48:40 UTC on December 28, 2026, the [local comparison](guide-0.16.csv) found 1,589 automatic and 1,622 delivered listings in 72 hours. Both paths reached 43 stations in 24 hours, 22 with current plus later. The compressed file was 26,831 bytes. At that clock the prior published file covered 29 stations. The gain includes five previously observed national stations, five additional regional stations and four additional satellite stations. This test used the publisher network path on a development machine. The cloud runner and later snapshots may differ.

No independent public GEM fallback or general free Sky Sports UK stream was confirmed. The [sports samples](SPORTS16.md) establish playlist progression only. Physical remote control, device playback, provider handoff, sustained coverage and recording behavior require separate verification.

## Version 0.15.0 preview

The signed standalone APK is 1,855,683 bytes, up 1,432 bytes. SHA-256 is 530fff611cc5633616296b763d25d4b1dc85a75ce2533ae346b3f1b0f2538543. Alignment, certificate continuity, 167 Android unit tests, 67 Python checks and an isolated Media3 1.4.1 compile passed. A physical box, paired remote, playback, network recovery and recording continuity remain unverified.

At 21:14:22 UTC on December 28, 2026, the [per-station audit](guide-0.15.csv) measured 937 automatic and 970 merged listings in 72 hours. Both paths had 29 stations in the next 24 hours with 12 current and 12 current plus later. The merged file occupied 11,513 bytes. At the same instant the earlier public snapshot also covered 29 stations. The prior evening figure of 43 was recorded before Tehran midnight. The domestic collector returned no usable new rows at this check. Future coverage depends on publication times.

The OCR run supplied 219 intervals on five GEM stations and 32 on 13 Persiana stations, overlapping existing data. The automatic path now included GEM Pixel, GEM Bollywood, Persiana Comedy, Iranian, Podcast and Voyage. The catalog still includes 222 Persian stations, 84 with an alternative. See the [GEM review](GEM15.md) and [regional review](REGIONAL15.md). The 81-station goal and an independent public GEM backup remain open.

## Version 0.14.0 preview

The signed standalone preview (code 15) is 1,854,251 bytes, up 1,796 bytes. SHA-256 is 7138ac830d127577ba64c4b2f8716d37149e3dc8d326ebb62bb57ca55b053da5. Alignment, signature continuity, 165 Android tests, 62 Python tests and an isolated Media3 1.4.1 compile passed. No physical box, paired phone, playback decoder, recording continuity or sustained network test was available.

At 19:49:36 UTC on 28 December 2026, the [local collection](guide-0.14.csv) contained 1,026 unexpired listings for 43 distinct Persian stations in 12,653 bytes. All 43 had at least one programme in the 24-hour window. There were 28 current and 24 current plus later. The snapshot used valid previous rows. At the same clock the prior public snapshot also had 43 stations. The earlier 44-station figure was measured before one station expired.

The OCR-enabled live run read 24 intervals on nine Persiana stations and 198 on three GEM stations. These overlap already reviewed entries. The initial public guide includes manual data that will expire. One run cannot establish sustained coverage or successful rollover. The directory contains 222 Persian channels including 84 with an alternative. No second public GEM provider passed. The 81-station target remains open.

## Version 0.13.0 preview

The standalone APK (code 14) is 1,852,455 bytes, up 6,204 bytes. SHA-256 is 751da2286cf6649339a024fa47491f338defb268f324932095bc337fc7642ce7. Alignment, signature continuity, 162 Android tests, 51 Python tests, the preview build and a separate Media3 1.4.1 compilation passed. No physical TV, paired phone, decoder synchronization measurement, sustained recording or playback failover was tested. The main Kashi app was untouched.

At 2026-12-28 19:24:34 UTC the [local 72-hour export](guide-0.13.csv) contained 1,059 unexpired programmes on 44 Persian stations, with 31 current and 28 current plus later. The 12,765-byte gzip included 225 GEM entries, 64 Persiana entries and two Baran entries. Prior valid listings were retained. The initial public merge contained 1,060 programmes in 13,350 bytes. Reading it back at 19:27:35 UTC showed 44 stations, 33 current and 30 with current and later listings. The difference from the local export comes from the valid prior public snapshot and the later measurement time. The time of the next refresh, network availability and shorter device windows affect coverage. A snapshot does not establish sustained coverage. All 13 primary GEM playlists progressed during sampling. No second public GEM source qualified. Catalog totals stayed at 220 Persian stations, 84 with alternatives.

## Version 0.12.0 preview

The standalone APK is 1,846,251 bytes (version code 13). Its SHA-256 is eb5156b09578de7d2cdb2e6441472668cf0444bc69f3dc82a3e2ee13774359ae. Alignment, package version, previous signing certificate, 43 Python tests, all 159 Android tests and a separate Media3 1.4.1 compile passed. No TV box, paired phone or sustained recording test was available. The host was untouched.

At 2026-12-28 17:46:12 UTC the [local collection](guide-0.12.csv) contained 913 unexpired listings across 25 Persian stations with both current and later programmes. The 11,964-byte compressed file used valid previous intervals. Published totals can differ. Several provincial pages contained only a generic live block, and the Persiana feed provided no current rows during inspection. The Iran-e Farda weekly transcription is checked against the station’s published images before collection. No OCR engine is required. All 13 [GEM playlists](GEM12.md) advanced in the manifest check. No new public GEM source passed. Coverage above 80, 240 Persian channels and 120 backup stations remain open.

## Version 0.11.0 preview

The signed standalone APK (version code 12) is 1,834,311 bytes. SHA-256 is 75b9bc316c74ad29d65dab6916187cb4d6c254cb534683b5c2c90cb06f799e0d. Signature continuity, APK alignment, the standalone build, all 150 Android tests, 35 Python tests and a separate Media3 1.4.1 compile passed. The host remained untouched. No TV box playback, paired phone, sustained recording or live failover test was run.

At 2026-12-28 16:51:45 UTC the [local bundle audit](guide-0.11.csv) counted 665 unexpired listings across 23 stations with both current and upcoming programmes. The 9,911-byte compressed export used the previous local snapshot for valid gaps. Actual runner and device coverage varies with upstream reachability and time. No device counts were added. A sample of 120 readable Persian playlists supplied no useful programme titles. No guesses from stream clocks, OCR or expired archives were included.

The directory includes 220 Persian stations, 84 with same-edition alternatives. All 13 public GEM playlists advanced during sampling. [No second public GEM link](GEM11.md) passed. The 81 guide, 230 catalog and 120 backup targets remain open. Personal links are opt-in and excluded from the count.

## Version 0.10.0

The standalone preview is 1,828,919 bytes. SHA-256 is `1b30737d89dcd32d5c3e1ac7e629292d45fb603eb52f27a72014d62278157ffe`. The Android build, alignment, signature, 145 Android unit tests, 24 Python tests and isolated Media3 1.4.1 compile succeeded. The host was untouched.

The [historical replay](persian-coverage.csv) on December 27 at noon UTC excludes the misdated IRIB archive and the new next-day bundle. It shows 19 stations with listings and 18 with both current and next. The previous 33 included unreliable archive data. On December 28 the separate local collection returned 486 programmes for 16 stations. The first GitHub run reached two stations with 97 programmes. These figures cannot be added. The 81-station goal remains open. There are 82 stations with matching alternatives. GEM still needs a second provider. No box playback or paired remote test was available.

## Version 0.9.0

The standalone preview is 1,825,435 bytes, 7,984 bytes larger than 0.8.1. SHA-256 is `68ad912a8f97142c74a84cfecd3c33b746b636f4c34cd83d741f6720ecee3e0a`. The Android build tools verified package `ir.kashi.live`, version code 10, minimum API 26, target API 35, APK alignment and signing certificate continuity. The APK contains byte-identical copies of the catalog, logo index and backup table. No permissions, runtime dependencies, services or activities were added.

The offline Gradle run of `testDebugUnitTest assemblePreview` passed all 143 tests with the optional local fixtures enabled and no skips. All 16 Python tests passed. The isolated build compiled identical Kotlin sources against the nine Media3 1.4.1 artifacts without touching the host. Android build tools emitted a local metrics preference warning. On Windows the Robolectric run used a short, writable temporary directory for SQLite.

The [catalog](CATALOG.md) rebuild reproduced the packaged database. A comparison to 0.8.1 shows 24 new station IDs, 24 new manifest URLs and 165 new search keys across 6,458 stations. No old station IDs, URL pairs or search keys were lost. The logo table gained 13 references. Tests covered bilingual GEM queries, file merging and replacement, recovery after intermittent stalls, supplemental feed validation, rollback, independent readers, duplicate refresh and offline reset.

The [same-clock report](persian-coverage-0.9.csv) at 2026-12-27 12:00 UTC contains 197 Persian-tagged stations. There are 33 stations with listings, 23 with a current programme, 22 with current and next, and 77 with a matching alternative URL. All 24 additions have one source each. The three new Persiana ID mappings have no corresponding programme rows in this fixture.

Only HLS playlists were checked for the [new channels](CHANNELS.md). There was no TV device or emulator for end-to-end video, audio, remote control or sustained playback checks. The guide replay is a historical sample. Automatic updates depend on GitHub reachability and the viewer's settings. See the [integration notes](INTEGRATION.md).

## Version 0.8.1

The signed preview is 1,817,451 bytes. Its SHA-256 is `e82196d46525b06e05f6b7d7fef6bc26adcbf5679ecd1263ded3b5adc9cdac59`. The Android build tools verified matching signing certificates with 0.8.0, alignment, version code 9, the `live_version` value of `0.8.1` and the packaged window mode `0x23` (always hidden with pan adjustment).

Gradle `testDebugUnitTest assemblePreview` passed 131 tests with zero skips. All 14 Python checks passed. Robolectric tests exercised the TV window and first-card focus at API 28, 30 and 34 on initial display, return from playback and activity restart. The [settings render](screenshots/settings.png) and panel test cover version placement. A stub URL handler verified whether the code reached the connection step, and a controlled resolver checked private and mixed addresses, proxy changes and literal IP rejection.

The production Kotlin sources also passed `:app:compileDebugKotlin` in an isolated copy with the nine Media3 1.4.1 AARs on the compile classpath. This checks API compatibility only. The host application and its dependencies were not modified or built.

No TV emulator or connected device was available for live system keyboard and SOCKS checks. See [host integration and acceptance steps](INTEGRATION.md). The automated tests do not inspect the operating system keyboard service or traffic through the host's VPN.

## Version 0.8.0

The signed preview contains 1,817,275 bytes, an increase of 23,440 bytes over 0.7.0. SHA-256 is `041b58670dd5a84b45a73a0fa1d7a9ca121bab9acb32789e27f6f000262bee2c`. The package is `ir.kashi.live`, version code 8, API 26 to target 35. Signature continuity with 0.7.0, alignment, launcher entries, assets and the two fonts passed verification. There are no new dependencies or permissions. The build emitted a local Android metrics settings warning.

### Build and storage

Gradle `testDebugUnitTest assemblePreview --continue` passed 124 JVM and Robolectric tests with zero failures, errors or skips. Fourteen Python checks passed across the catalog, static feed and backup importer. Tests cover holding files during export, byte and time eviction, interrupted recordings with separate files, quality metadata, protected recordings, opt-in cleanup, guide windows and station matching. A first export implementation relied on hard links and failed on the test filesystem. The final implementation retains references to the pinned files and releases them after copying.

### Recording and temporary replay

Using the [Kotlin recording sampler](../tools/RecordingSample.kt), the application writer and a host FFmpeg process, we attempted one short live segment per URL at the economy setting. FFmpeg reduced video sampling to two frames per second. Audio counts are decoded blocks. No news video was retained. Two paths were retested after handling Telewebion routing hints and long playlists.

| Station and path | Distinct video samples | Audio blocks |
| --- | ---: | ---: |
| IRINN main | 4 | 95 |
| IRINN 2 main | 4 | 95 |
| Iran International main | External audio group, unsupported | — |
| Iran International second | 12 | 283 |
| VOA Persian main | 20 | 470 |
| VOA Persian second | 10 | 235 |

Five of six tested paths delivered both types of sample across four distinct channels. A follow-up with `--segments=3` checked three consecutive complete segments on each of three URLs. Each retained continuous sequence numbering and both tracks decoded.

| Path | Playlist duration | Distinct video samples | Audio blocks |
| --- | ---: | ---: | ---: |
| IRINN main | 6.00 seconds | 12 | 282 |
| Iran International second | 17.96 seconds | 36 | 841 |
| VOA Persian second | 15.00 seconds | 30 | 704 |

The samples were processed in memory. The sampler checks for distinct video and audio presence, without measuring playback quality or A/V sync. These short checks do not establish continuous recording or availability elsewhere. A [separate MP4 fixture](HLS-RECORDING.md) exercised clear fragmented video.

The [rolling-window smoke test](../tools/ReplaySample.kt) used six consecutive two-second synthetic H.264 and AAC segments and an eight-second limit. The oldest two were removed. The live snapshot and exported file each decoded with 192 video frames and 379 audio frames without FFmpeg errors. The four retained segments totaled 345,168 bytes. The test freezes the manifest only for the independent decoder.

### Schedule coverage

The [per-station report](persian-coverage-0.8.csv) compares fixtures at 2026-12-27 12:00 UTC. The 0.8 directory preserves all previous station, stream and search rows and adds two stations. The new listings at the measurement instant were Namayesh, BBC Persian and SAT-7 PARS.

| Metric | 0.7.0 | 0.8.0 |
| --- | ---: | ---: |
| Persian-tagged stations | 172 | 173 |
| Current or upcoming listing | 30 | 33 |
| Current | 20 | 23 |
| Current plus next | 19 | 22 |
| Matching alternative URL | 77 | 77 |

At least 48 more stations need a fresh listing to reach 81 at the measured time. Empty and expired schedules, archive-only services, personal feeds and duplicate broadcasts do not close the gap. The station and alternative URL targets also remain open. See [domestic](DOMESTIC.md), [satellite](SATELLITE.md) and [Persiana](PERSIANA.md) for source limitations.

The [library](screenshots/recordings.png) and [controls](screenshots/sources.png) are Android view renders using simulated data. The physical Android box, Kashi phone, sleep, boot, external drives and four-hour soak remain [device checks](DEVICE-CHECKS.md).

## Version 0.7.0

The preview APK is 1,793,835 bytes, up 29,312 bytes from 0.6.0. SHA-256 is `f88cc4111dc60925ade0adca5f84a465d3fdac0d35cea9076e047d1af602da24`. The Android build tools verified the signature against the previous preview, ZIP alignment, package `ir.kashi.live`, version code 7, minimum API 26 and target API 35. Both launcher entries open the same standalone activity. The APK includes the previous catalog, 5,014 logo references, 144 backup rows, license notice and two fonts. See [recording behaviour](RECORDINGS.md) for additional permissions and system limits.

### Build and transfer checks

Gradle `testDebugUnitTest assemblePreview --continue` passed with 107 JVM and Robolectric tests, zero failures and zero skips. All 14 Python host tests for the catalog, static feed and backup importer passed. A metrics settings warning on this Windows host did not prevent the build. The [library image](screenshots/recordings.png) uses simulated items and the [player image](screenshots/sources.png) uses an empty video surface.

A synthetic five-second MPEG-TS file with test video and generated tone passed through the HLS writer with a controlled input stream. A separate service test simulated failure of the first URL, fallback to the next URL and Stop without an attached viewer. Another covered consecutive reservations while the preceding writer was finishing. The 500,832-byte result matched the input. The [host decoder](../tools/verify_playback.py) sampled 20 distinct video frames at four frames per second and 237 audio blocks, with no FFmpeg diagnostics. FFmpeg is a developer tool only.

### Live network samples

An initial bounded desktop check tried 12 URLs from four news stations. Counts refer to a single short segment sampled at four frames per second, with at most eight seconds decoded. The first run rejected responses above its size limits. The tool now allows a packet-aligned prefix of a large segment.

| Station | First path | Alternatives |
| --- | --- | --- |
| Iran International | Timeout | 24 distinct frames, 280 audio blocks |
| VOA Persian | 32 distinct frames, 375 audio blocks | 20 distinct frames, 235 audio blocks, decoder diagnostics |
| IRINN | Redirect | Three samples exceeded the initial limits |
| IRINN 2 | Redirect | Three samples exceeded the initial limits |

These results demonstrate short audio and video decode on three paths, including two alternatives. Rejections and timeouts are inconclusive. Availability depends on region, bandwidth and time. In the app, **منبع پخش** → **آزمایش منابع** uses the existing player to test one station's options in sequence with a 23-second deadline per option. Press Back to cancel. The complete catalog has not been playback-tested.

### Guide and channel coverage

At 2026-12-27 12:00 UTC, the [same-clock fixture replay](persian-coverage-0.7.csv) still showed 30 of 172 Persian-tagged stations with a current or upcoming listing, 20 current, 19 current plus next, and 77 with an additional same-edition URL. The goal of more than 80 stations with schedules remains open. No extra private sources were included in this measurement. Three optional [XMLTV slots](EXTRA-GUIDE.md) are available. The [seven collections](CHANNELS.md) organize existing entries. No new stream URLs were admitted.

Physical box checks are pending, including the Kashi phone, notifications, alarms after idle or reboot, USB storage, sustained recording across Home and the four-hour soak. Follow the [device checklist](DEVICE-CHECKS.md).

## Version 0.6.0

The signed TV preview is 1,764,523 bytes. Growth over 0.5.0 is 15,846 bytes. SHA-256 is `1cf6d49ea1cb30d131c7f007034257404c6e91b4607864a9013ca0663b35af1a`. The Android build tools verified the same signing certificate as 0.5.0, ZIP alignment, package `ir.kashi.live`, version code 6, API 26 minimum and API 35 target. The only permissions are INTERNET and ACCESS_NETWORK_STATE. Asset checks cover the bundled catalog, 5,014 artwork records, 144 backup rows, their MIT notice and two fonts.

### Same-clock comparison

The [172-station report](persian-coverage-0.7.csv) is a replay of saved provider responses at 2026-12-27 12:00 UTC, using the test device profile. The report records metadata and counts. It contains no stream addresses or user data.

| Persian-tagged stations | 0.5.0 | 0.6.0 |
| --- | ---: | ---: |
| At least one unexpired listing | 24 | 30 |
| Listing in progress | 8 | 20 |
| Both current and following | 7 | 19 |
| Second URL for the same language and edition | 14 | 77 |

The target of 60 to 80 alternative stations was reached in the packaged directory. [Nine sample header checks](BACKUPS.md) included three Telewebion 403 responses. Several hosts belong to the same network. No result guarantees playback in a specific location.

The target of 80 to 120 scheduled stations remains open. The [eleven domestic sites](DOMESTIC.md) provided 300 programme entries with 11 current broadcasts. The [two satellite sites](SATELLITE.md) provided 33 entries. Some stations were already present in the regional exports. The same-clock sample excludes empty Persiana days and expired community files. No placeholder listings or previous-day replays were used as current schedules.

### Reproduction and remaining checks

The complete build ran 91 Android JVM tests with no skips or failures. Fourteen host tests passed across the catalog, backup importer and static publisher. The snapshot check reproduced the exact packaged backup table. The Android build reported a local analytics settings permission warning and a nullable parent directory warning in the test CSV writer. The report was produced and checked for 172 distinct IDs.

Use the 0.5.0 replay variables plus `KASHI_DOMESTIC_DIR` and `KASHI_SATELLITE_DIR` following the source notes. Running `RadioTelevisionTest.measureSameClockCoverage` with all local fixtures writes `app/build/reports/persian-coverage.csv`. Provider captures stay outside the repository. [TV renders](screenshots/timeline.png) use sample schedules and a deterministic engine. [Physical device checks](DEVICE-CHECKS.md), including a paired Kashi phone, real playback, battery and memory measurements, and the four-hour run are still open.

## Version 0.5.0

The optimized preview is 1,748,677 bytes, an increase of 15,004 bytes over 0.4.0. SHA-256 is `a5ece64807d51377cd63eac064dcb5a93b65195319eb86cb6833ca31396542d2`. Verified the same preview signing certificate as 0.4.0, ZIP alignment, package `ir.kashi.live`, version code 5, minimum API 26, target API 35, Android TV launch entry, 5,014 artwork references, two fonts and the bundled catalog. Permissions remain INTERNET and ACCESS_NETWORK_STATE.

The final offline build ran 79 Android JVM tests with no failures or skips, plus seven catalog tests and four static feed tests. The suite covers same-card confirmation during an outstanding search, rejected replacement cards, numeric channel selection, last channel recall, current programme queries, frame counter stalls, buffer recovery, memory profiles and guide overlap handling. The Android Gradle plugin could not write local analytics settings. Compilation, tests and packaging completed.

### Programme coverage

For a common measurement instant of 2026-12-27 12:00 UTC, `RadioTelevisionTest.measureSameClockCoverage` loaded saved domestic XMLTV, regional Iran XMLTV and Iran International schedule exports. The device profile selected by the test runtime limits automatic lookahead. Of 172 Persian-tagged channels, 24 had at least one current or upcoming listing, eight had a programme in progress and seven had both a current and a following programme. Fourteen had two or more catalog URLs for the same language and edition. These are metadata results. Availability of the corresponding streams was not tested on a TV.

The domestic fixture alone yielded 78 entries for 21 stations. Independent regional replays imported 65 Iran and 517 Turkey entries. The separate 06:00 UTC Iran International replay imported 53. The [Persiana replay](PERSIANA.md) imported 153 historical rows for December 25. Its December 27 and 28 responses were empty, so no historical Persiana rows were counted in same-clock coverage. These counts depend on the fixture, time and profile. Repeat with local files supplied through `KASHI_IRIB_EXPORT`, `KASHI_IRAN_EXPORT`, `KASHI_INTL_EXPORT`, `KASHI_TURKEY_EXPORT`, `KASHI_PERSIANA_EXPORT`, `KASHI_STREAM_EXPORT` and `KASHI_GUIDE_EXPORT`.

[Home](screenshots/now.png) and [timeline](screenshots/timeline.png) images use illustrative listings rendered by the test harness. A physical box, paired Kashi phone, four-hour viewing run, memory and latency measurements remain [device checks](DEVICE-CHECKS.md). The app and local Git history are independent of the launcher.

## Version 0.4.0

This is an optimized Android TV preview, version code 4, minimum API 26 and target API 35. It retains the local test signing identity used by 0.3.0. The APK is 1,733,673 bytes, 25,904 bytes larger than the previous test APK. Its SHA-256 is `8c2b40308fa6d0bb4a3286b3c0d3313c41f0dad6b6b87f98d34d2bdb9fd8cd03`.

| Check | Result |
| --- | --- |
| Android JVM | 63 passed, zero skipped. Includes the Media3 initialization smoke test, 50 search fixtures, nine guide and broadcaster cases, activity transitions, reminder persistence, logo candidates and static snapshot validation. |
| Python | Seven catalog tests and four static-feed tests passed. |
| Direct schedule replay | Using captured regional files and a fixed UTC clock on December 27, 2026, the importer retained 115 programme rows from the Iran file and 912 from Turkey. The separate broadcaster page replay retained 101. Counts are programme entries, and may change or overlap. |
| Coverage | The checked community Persian schedule was expired. The alternate Iran region file listed three matching stations. Current IRIB schedules were not confirmed. The app excludes expired listings and supports a separate local file. |
| Offline data publishing | The optional generator produced compressed catalog and logo files from the existing exports. Host tests cover reproducibility, rejected inputs and rollback. The workflow has no configured publishing destination here. |
| Packaging | Verified signature, signer continuity, ZIP alignment, database, 5,014 logo references and two fonts. Only internet and network-state permissions are declared. |

The [grid](screenshots/now.png) and [timeline](screenshots/timeline.png) use illustrative data rendered by Android views on Robolectric. The real schedule replays used local data saved from network checks. To repeat these optional cases, point `KASHI_TURKEY_EXPORT`, `KASHI_IRAN_EXPORT` and `KASHI_INTL_EXPORT` at the matching XMLTV files and the public schedule page. The previous two export variables still apply. Neither the live TV box nor end-to-end control from a paired phone was available. Physical decoder, power, network and memory checks remain [device work](DEVICE-CHECKS.md).

## Version 0.3.0

The optimized preview uses version code 3 for Android 8.0 and up. Target API 35. The APK is 1,707,769 bytes, an increase of 91,750 bytes from 0.2.0. SHA-256 is `7f890e58a0437f71775e1d16fc11bbda40a03571b0b0c4a7ee2f36a7b3938ae1`.

| Check | Result |
| --- | --- |
| Android JVM | 50 tests passed with zero errors, failures or skipped tests. The two optional export replays ran with local input files. |
| Packaging | Verified signature and identical test certificate to 0.2.0, ZIP alignment, archive integrity, packaged catalog, logo references and both bundled fonts. Only internet and network-state permissions are declared. |
| Catalog and index | Seven Python checks passed. All 4,916 logo references resolve to allowed URL shapes. Directory counts are unchanged. |
| Search and personal lists | Tested direct launch from changing keyboard suggestions, custom M3U search and matching by group, private favorites, reordering and group selection. |
| Schedule | Replayed 1,199 programmes from a historical XMLTV snapshot at a fixed test time. A separate test imports a synthetic playlist and guide through the activity result handler, then checks the matching programme during simulated playback. The [schedule screenshot](screenshots/schedule.png) uses illustrative titles. |
| Manifest check | Twelve of twelve sampled priority links returned HTTP 200 and the HLS header on this host. Nine required a same-provider HTTPS redirect. No media segments were requested. |
| Source reliability | Tested order, persistence, expiry, history controls and failure classification. Recovery and player controls use simulated playback. The Media3 smoke test opens and closes a real engine without a stream. |

The optional network command `python -B tools/check_manifests.py` requests the top-ranked playlist of twelve Persian channels. Each provider can see the development machine's network address. This command runs separately from offline tests. The public stream-directory replay and historical XMLTV replay use `KASHI_STREAM_EXPORT` and `KASHI_GUIDE_EXPORT`. Both tests skip when their input files are unavailable.

No physical box or paired phone was available. [Device checks](DEVICE-CHECKS.md) cover codec output, actual remote delivery, file-picker support, network performance, memory, regional availability and upgrade behavior. The launcher code inspected here starts the ordinary TV intent without a theme value. The Kashi TV source was left unchanged.

## Version 0.2.0

The optimized APK has version code 2, minimum API 26 and target API 35. The APK is 1,616,019 bytes. Its SHA-256 is `eb97e9218ae498c0cbde58775277f476a91528430f3bf37daae06f78b75f298e`.

| Check | Result |
| --- | --- |
| Android JVM | 31 passed with zero skipped. Includes the 50-query fixture set, compound searches, phone-style accessibility actions, D-pad navigation, country selection, history controls, channel switching during playback, quality and track controls, recovery and native layout renders. |
| Catalog | 7 Python tests passed. The packaged SQLite asset matches the one tested in the project. |
| Link refresh | A 3,929,743-byte public directory export downloaded on the host was replayed through the parser. It passed validation with zero changes to the bundled channels. Separate fixtures tested changed paths, invalid data, cancellation, fallback and reset. |
| Signing and packaging | Signature verified with the same test signer as the 0.1.0 APK. ZIP alignment, archive integrity, database and both fonts checked. Both launcher entries resolve to the same activity. Only internet and network-state permissions are declared. |

To repeat the optional export replay, set `KASHI_STREAM_EXPORT` to the absolute path of a local streams JSON export before running the JVM suite. The test does not require a live download.

The real Media3 engine initialized and released without opening a stream. Playback interactions used a deterministic test engine. The four-hour recovery case uses simulated time. The [quick list render](screenshots/quick-list.png) therefore shows an empty video surface. Real playback, voice recognition, device networking, in-place installation and phone-to-box input remain [hardware checks](DEVICE-CHECKS.md).

## Previous preview

Build: Kashi Live 0.1.0 (code 1), optimized preview, target API 35, minimum API 26. This is a local test build. It has no production signing identity.

### Recorded checks for 0.1.0

| Check | Result |
| --- | --- |
| Android JVM suite | 20 passed. Includes four activity scenarios, three player-screen scenarios, nine recovery and video-sizing cases, two search normalization cases, an offline catalog test with 50 fixture queries and a native layout render. |
| Python suite | 7 passed. SQLite integrity and indexes, expected aliases, source and approval filters, input verification. |
| Catalog generation | Rebuilt from matching source files and compared byte for byte. See [catalog notes](CATALOG.md). |
| Endpoint samples | Eight priority manifests returned HTTP 200 with HLS metadata on the development network. Sampled Iran International, BBC Persian, IRIB 3, MBC Persia, Varzesh, TRT World, France 24 and Al Jazeera. No video or audio segments were requested for this check. |
| Packaging | 1,583,251 bytes. APK Signature Scheme v2 and ZIP alignment verified. The two fonts and packaged database were checked in the final APK. |
| Launch behavior | Manifest inspection confirmed standard and Leanback launch entries, no Home role and only internet and network-state permissions. |

The preview APK SHA-256 is `3bfff3e16e8d80304f1681294113ef4b0a71287ef628ad015c632a75ba1a1f4c`. Rebuilding with a different local signing key will change the file hash.

The Android view tests simulate the operations used by the phone, including accessibility set-text and click, input focus, rapid query replacement, D-pad navigation, channel switching across pages, local saved channels and stopping playback on departure. A fake media engine receives real catalog entries in the combined UI tests. The [renders](screenshots/home.png) come from Android views in Robolectric at 960 × 540.

## Outstanding on hardware

No physical TV box was used. Kashi-to-Live delivery of remote commands, vendor accessibility behavior, real codec output, background audio release, stream access from the viewer's region and actual CPU, memory and latency remain device checks. See [the short box checklist](DEVICE-CHECKS.md). No public upload, remote repository creation or change to the Kashi TV project is part of this build.
