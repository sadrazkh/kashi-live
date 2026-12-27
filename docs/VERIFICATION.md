# Phase 1 preview verification

Build: Kashi Live 0.1.0 (code 1), optimized preview, target API 35, minimum API 26. This is a local test build. It has no production signing identity.

## Recorded checks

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
