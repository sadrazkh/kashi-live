# Kashi Live

Kashi Live is a standalone, Persian-first live TV client for Android boxes. The viewer launches it from Kashi TV or the system app list. The application never takes the Home role, starts at boot, runs a persistent service, or embeds a browser. Package ID is `ir.kashi.live`.

![Kashi Live home rendered from native Android views](docs/screenshots/home.png)

[Search results](docs/screenshots/search.png) · [On-screen keyboard](docs/screenshots/keyboard.png)

## First run

Install the preview APK on an Android 8.0+ box. In Kashi, open the apps list, select **کاشی لایو** and optionally pin the app to a tile. No change to Kashi TV is required. Open the search field to use the built-in keyboard, or focus the editable field and send text through the existing paired Kashi phone. Down selects the first card. OK starts playback. The results page and the search text are retained while viewing a stream.

During playback, Up and Down change channels. Press OK or tap the picture to show controls. Select the source picker for alternate feeds, including languages and resolutions when available. Back closes the source selector, controls and player in order. Back from browsing clears a query or filter before exiting. Home leaves playback and releases the player.

## Architecture and data

- Native Android views and Kotlin. A fixed eight-card TV grid with explicit paging limits view allocation. Theme 9 colors and Vazirmatn align with Kashi. The launcher does not supply its active theme.
- A versioned SQLite asset provides local search, country and language metadata, Persian aliases and bounded typo matching. A single worker serializes database access. Older requests cannot overwrite later selections.
- Favorites and recent channel IDs stay in the app's private storage. No sign-in, analytics or dedicated server. Live playback sends requests to media providers, which can see the device's IP address.
- Media3 1.5.1 uses one player and a system media session. It can retry a temporary failure or switch to another URL for the same edition and language. A 10 MiB target for the media buffer is separate from total app and decoder memory.
- The packaged directory is a development snapshot. Coverage and link availability change. Review rights and territory constraints before distributing any stream list. See [catalog provenance and rebuilding](docs/CATALOG.md). The APK includes the Vazirmatn [font license](app/src/main/assets/OFL-Vazirmatn.txt).

## Build

Use JDK 17 or 21, Android SDK platform 35 and build tools 35.0.0. Set `ANDROID_HOME` or a local SDK path in `local.properties`. The wrapper pins Gradle 8.11.1. Android Gradle plugin 8.9.2 and Kotlin 2.1.20 are pinned. Initial dependency resolution requires internet access.

```sh
python -B tools/test_catalog.py -v
./gradlew testDebugUnitTest assemblePreview
```

On Windows run `gradlew.bat testDebugUnitTest assemblePreview`. For a pre-cached Robolectric SDK set `ROBOLECTRIC_JARS` to the directory containing the API 35 instrumented Android jar. Leave it unset for a standard networked build.

The optimized test build is `app/build/outputs/apk/preview/app-preview.apk`. It is signed with the local Android debug certificate for sideload testing. Preserve the local test keystore for in-place test updates. A different key cannot update an existing installation. Use your own protected signing setup for public releases. Keys and machine-specific paths must stay out of Git.

## Verification

[Verification results](docs/VERIFICATION.md) · [Roadmap](docs/PLAN.md) · [Device checks](docs/DEVICE-CHECKS.md) · [Catalog](docs/CATALOG.md)

Run the JVM tests to exercise the packaged database, Kashi-style input and accessibility clicks, remote keys, player controls, recovery and lifecycle cleanup. Playback tests use a deterministic engine. They do not validate real decoders or certify the Kashi installation on a particular box. The CI workflow builds a preview and publishes test artifacts only.
