# Kashi Live v0.33.0 integration notes

Set live_version to 0.33.0. The standalone version code is 35. Sync the Live sources including Films.kt. No new permission, service, activity, library or resource.

The home screen can show a Films and series button. A host with Kashi Film built in offers one activity of its own package for the action `ir.kashi.vod.OPEN`. It need not be exported. Live starts it with FLAG_ACTIVITY_NEW_TASK. Keep the activity disabled for as long as there is nothing to open and the button stays hidden. Live looks again on every resume. Without that activity Live looks for the installed package `ir.kashi.vod`, which a host's own manifest has to name under `<queries>` to be seen on Android 11 and later. A host that does neither has no button.

## Earlier integration changes in v0.28.0

Use the v0.28.0 tag and live_version 0.28.0. Standalone version code 30. Sync all Live sources and assets, including catalog.db and arrivals.txt. No new host callback, permission, service, activity or library. The expanded XMLTV collection and source checks run on GitHub Actions. Media3 1.4.1 remains supported. The optional tools/probe emulator activity only belongs to a special standalone debug build. Do not include it in a host.

## Earlier integration changes in v0.24.1

The standalone version code is 26. Use the v0.24.1 tag, the existing live_version string set to 0.24.1 and the complete Live assets. The corrected catalog.db records the SHA-256 of the committed farsi24.json bytes. The lineup and player code are unchanged from v0.24.0.

Media3 1.4.1 remains supported. The optional tools/probe emulator activity only belongs to a special standalone debug build. Do not include it in a host. This patch introduces no Android dependency, permission, activity, service or host callback. The host application is maintained separately.

## Earlier integration changes in v0.23.0

Set live_version to 0.23.0. The standalone version code is 24. Sync all sources and assets including ChannelPacks.kt, catalog.db, arrivals.txt and pack-hosts.txt. No new Android component, permission, callback or runtime library is required. A custom mirror owns its own lineup and hides the optional packs button. Check the settings dialog, remote focus and rollback on the target box.

## Earlier integration changes in v0.22.0

Set the existing live_version string to 0.22.0. The standalone version code is 23. Sync the complete Live assets including catalog.db and arrivals.txt. Media3 1.4.1 remains supported. The optional tools/probe emulator activity only belongs to a special standalone debug build. Do not include it in a host. There is no new component, permission, library or host callback. No host change was made here.

The default catalog uses the [bounded daily supplement](LINEUP22.md) in the existing foreground sync. A configured custom mirror continues to own its catalog independently. Check unmetered refresh, category selection, phone search, a stream change and rollback on the box.

## Earlier integration changes in v0.21.0

Set the existing live_version string to 0.21.0. The standalone version code is 22. Include the complete Live assets directory with the refreshed catalog.db and arrivals.txt. The latter contains only station IDs, read on the catalog worker when opening New channels. The SQLite schema and optional mirror validation remain unchanged. A custom mirror must include the reviewed stations to display them.

No new dependency, permission, Android component or host callback is needed. Media3 1.4.1 remains supported. The optional tools/probe emulator activity only belongs to a special standalone debug build. Do not include it in a host. Verify remote navigation through the extra sports row and paging through New channels on the box.

## Earlier integration changes in v0.20.0

Use 0.20.0 for the existing live_version resource. Standalone version code is 21. Media3 1.4.1 remains compatible. This update adds no runtime dependency, permission, service, activity, resource contract, launcher change or required host callback. All schedule processing and directory checks run in the existing publisher. The TV still reads the compact XMLTV file.

Check both languages, opening the app with history disabled, second-page playback from Channel status, recording margins, local source failover, storage and the paired phone on the target TV. Startup defaults to the channel list. Launching Live stays under viewer control.

## Earlier integration changes in v0.19.0

Use the tag version for live_version (standalone version code 20). Update Live sources together, retaining the host Media3 1.4.1 dependencies and existing resource mapping. No new permission, activity, service, library, asset, resource contract or callback is required. The CI media version override only affects standalone verification. No host files were modified.

Test source switching, early playlist termination, storage ejection, interrupted copy and a language change during recording with the box and paired phone. The free-space query is optional and failures are ignored.

## Earlier integration changes in v0.18.0

Use the tag version for live_version (standalone code 19). Include all Live Kotlin files, including LiveLanguage.kt, and the updated catalog.db. Keep Media3 1.4.1 and the existing manifest declarations, activities, service, permissions, proxy contract and picker callbacks. Live needs no new host dependency, component or permission. The values-en app_name translation is for the standalone launcher only. Do not replace the host launcher label.

The locale override is confined to Live activities. The kashi-live-ui preference uses fa, en or system. Non-Persian device languages use English in system mode. Verify the paired phone can replace mixed-script queries after recreation and that switching Live languages during capture keeps the host and the stream preferences unchanged. Test the USB picker, active recording indicator and tap-through to the saved item on a box.

## Earlier integration changes in v0.17.0

Use Live version 0.17.0 (standalone code 18). Include OnlineList.kt, all updated Kotlin sources and the new catalog.db. Continue supplying live_version from the tag. No new Android dependency, permission, activity, service, resource or host callback. The host was untouched. Use the existing Names proxy contract for the online list. The external UK sports provider shortcuts have been removed.

Test the new category button, team long press, phone text input in the M3U address editor and personal playlist playback on the target box. No service is started for automatic list updates.

## Earlier integration changes in v0.16.0

Use Live version 0.16.0 (standalone code 17). Include SportsPanel.kt with the updated Kotlin files and replace the bundled catalog.db. Keep the live_version string from the Live tag. SportsPanel is an in-activity view. There is no new activity, service, Android library, host callback, resource file or permission. No changes to Kashi were made.

External destinations open only after a user action. The NOW action tries the UK Android package with TV and standard launcher intents. Official Sky page buttons use HTTPS with ACTION_VIEW. These paths may be unavailable on generic TV boxes. The app handles an unavailable target locally. No login or entitlement passes through Live. Test installed-app handoff, Back, phone focus and the new home footer on the target box.

## Earlier integration changes in v0.15.0

Standalone version code 16, live_version 0.15.0. Include the updated Live Kotlin files with the existing catalog and use the Live tag for the version string. No new Android dependency, activity, permission, service, resource file or host callback. Keep the existing network state permission. The Media3 1.4.1 compatibility build compiled separately. No Kashi files changed. The guide URL is unchanged. Only the publisher uses OCR and the new coverage history.

## Earlier integration changes in v0.14.0

Use version code 15 and live_version 0.14.0. Update the Live Kotlin sources and bundled catalog.db together. No new Android dependency, activity, permission, service, resource or host callback is needed. The separate compatibility project compiled with Media3 1.4.1. Kashi was untouched. The existing guide address is unchanged. No OCR software is needed in the host.

## Earlier integration changes in v0.13.0

Use version code 14 and set live_version to 0.13.0. Include LanguageSettings.kt and SyncRenderers.kt alongside the remaining Live Kotlin files. No new Android library, permission, activity, service, resource file or host callback is needed. An isolated Media3 1.4.1 build compiled. The host was untouched. Programme delivery still uses the existing guide-v1 data branch. Optional OCR runs on temporary publishing infrastructure only.

## Earlier integration changes in v0.12.0

Use version code 13 and live_version 0.12.0. Include all Live Kotlin files including CaptionOverlay, LocalCaptions, TrackMenu and TrackQuery. The Live activity handles document picker result 73. No new activity, service, dependency or permission is required. The unchanged assets include 220 Persian stations.

## Earlier integration changes in v0.11.0

Use version code 12 and set the host resource live_version to 0.11.0. Update the Live sources as a unit. Include the updated catalog.db and backups.tsv and the new ReviewedLinks.kt. The manifest and DNS callback contract are unchanged. The separate compatibility project compiled with Media3 1.4.1. No new library, permission, activity, service or host initialization is required. The published guide uses the existing data branch.

## Earlier integration changes in v0.10.0

Use version code 11 and live_version 0.10.0. Include the updated catalog.db, logos.tsv and backups.tsv. There are no new libraries, permissions, activities or services. The existing Names.elsewhere callback now also distinguishes route-specific playback outcomes. GitHub hosts a small Persian guide on the guide-v1 branch. See [delivery details](AUTO-GUIDE.md).

## Earlier integration changes in v0.9.0

Version code 10 uses `live_version` = `0.9.0`. Include the current `catalog.db`, `logos.tsv` and all Kotlin source files, including `SatelliteList.kt`. The existing resource contract, DNS hook, remote input and manifest requirements remain unchanged. There are no new dependencies, permissions, activities or services. No new host initialization is needed.

On unmetered networks with automatic updates enabled, the default build can request [the reviewed supplement](REFRESH.md) from `raw.githubusercontent.com`. It uses the same HTTPS connection mechanism as the existing directory check. A configured full mirror owns the catalog instead. The 24 new stations are present offline even when GitHub is unreachable. A cached app catalog is keyed by Live version and host installation time.

## Earlier integration changes in v0.8.1

This patch uses version code 9. It adds no dependencies, permissions, activities or services. No Media3 API changes are required. The standalone build keeps its existing Media3 dependency. The host can continue to provide its own manifest and resources.

## TV input

The standalone MainActivity sets `android:windowSoftInputMode="stateAlwaysHidden|adjustPan"`. An embedding application with its own manifest should keep the same setting on its corresponding activity. This preserves the native TV keyboard, D-pad focus and accessibility text input.

## Version display

The standalone build derives `R.string.live_version` from the app's Gradle version name. When compiling the source inside another application, provide this string from the Live submodule tag, for example `0.8.1` for `v0.8.1`. The title row in Settings displays it between Unicode left-to-right isolate and pop directional isolate characters. The host package version is independent.

## Proxy-side name resolution

The public Kotlin hook `ir.kashi.live.Names.elsewhere` defaults to `{ false }`. A host can install a non-blocking callback that checks whether its current route resolves names at the far end of its proxy. Return false for direct connections. The callback is evaluated on the worker thread before each connection, including each HLS redirect.

The hook only skips the local DNS preflight for [recording and replay](HLS-RECORDING.md) and [personal guide downloads](EXTRA-GUIDE.md). It does not configure a proxy, change the connection implementation or ensure that the transport avoids local DNS. With the default setting every resolved address must pass the existing public address checks. Both modes reject IP literals, local suffixes and invalid host syntax. Only enable remote mode when the transport actually uses remote resolution and the proxy enforces the destination policy. Otherwise a name resolving to a private address could reach the internal network.

## Device acceptance

Run on Android TV API 30 and 34, with API 28 as an additional regression check. Start from the launcher, return from a channel and reopen after Home. At each point inspect the system input state and verify that a Down key from the focused search field selects the first card.

```sh
adb shell dumpsys input_method | grep mInputShown
adb shell input keyevent DPAD_DOWN
```

Expect the system keyboard to remain hidden. Check the built-in keyboard, phone text entry and Settings version. For a proxy-enabled host, verify DNS routing on the actual device for both a permitted HLS stream and a personal guide. Repeat on a direct connection after disabling the proxy.
