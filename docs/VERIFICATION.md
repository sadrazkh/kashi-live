# Kashi Live preview verification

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
