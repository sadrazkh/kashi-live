# Phase 1 device checks

Keep the installed Kashi TV version unchanged. Record box model, Android version, remote type, network and build ID. Do not collect viewer queries, URLs, credentials or screenshots of private content.

## Install and discover

1. Install the signed preview on a test box running Android 8 or newer. Open the installed-app list in Kashi and find **کاشی لایو**. Select it directly, then check opening via a pinned tile if desired. Confirm there is only one launcher entry.
2. Press Home and reboot once. Kashi must remain in charge of Home. Live must only open on explicit selection. The app must never request a launcher, accessibility, microphone, VPN or storage permission.
3. Without internet, open search. Check navigation, typing and local results. Playback should display an offline state. Restore connectivity and confirm recovery or retry.

## Remote and phone

1. With the paired Kashi phone, focus the real search field. Use its writing tool to replace a partial query with **ایران اینترنشنال**. Press Down, then OK. Confirm that the matching network starts. Repeat with **شبكه ٣**, **BBC Farsi**, **IranInternational** and **Iran Internatonal**.
2. Test the on-screen keyboard with a physical D-pad only. Switch scripts, delete a character, add a space and select the results action. Clear the query. Browse the next and previous pages and each category. Confirm focus is visible, even after switching between pointer and remote.
3. In the player, check that OK or a phone click opens controls. Check play/pause, next and previous, alternate source, retry, favorite and list. Use Back through the source options, transport menu, results, then home. Confirm no ghost clicks or background audio. Some system video surfaces do not appear in phone screen captures. Verify controls independently of the captured picture.
4. Test with the existing Kashi accessibility service and its normal device configuration. The phone controls belong to Kashi. Live does not add a pairing service or request remote permissions. A phone lacking accessibility control cannot inject text simply because Live is installed.

## Short stress pass

- Open several direct streams on the actual network. Check picture, audio, aspect ratio, start latency and A/V sync. Track inaccessible sources separately from successful starts.
- Switch 30 times including across a page boundary, press Home during buffering, reopen the app, drop Wi-Fi, reconnect, then use Back. The last choice must win. Check that the last decoder is released.
- Inspect process memory after several cycles with `adb shell dumpsys meminfo ir.kashi.live` on a development box. Compare steady state across runs. Record the 95th percentile input-to-result latency against the 150 ms target and median time to picture against the 3 s target on healthy feeds.
- Repeat favorite and recents checks after an in-place upgrade signed with the same test key. Catalog changes should leave saved channel IDs intact.
- Treat all device-dependent checks as pending until run on the actual box. No four-hour gate applies.
