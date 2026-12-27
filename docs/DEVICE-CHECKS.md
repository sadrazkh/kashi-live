# Kashi Live device checks

## Version 0.8 acceptance checks

1. Upgrade from 0.7.0. Check existing files, repeats, favorites, remote search, Persian programme time words and the two new channels.
2. Test a permitted TS source and a clear fragmented MP4 source. Compare the sample probe with actual sound and picture. Schedule a transfer, leave via Home and check the notification, saved file and wake lock release. Test loss and return of connectivity, including a different backup hostname and saved playback across the boundary.
3. Enable five-minute replay, pause and resume. Rewind before the live edge, skip forward, return to live and export. Test expiry while paused, a channel switch during export and removal of temporary files. Confirm only one network playback transfer in steady state with no independent background recording.
4. Use disposable media for quota tests. Verify default deletion stays off. Protect one file and test cleanup on a separate unprotected sample only after explicit consent. Test an unavailable USB folder, a full disk and an interrupted save.
5. Run the earlier boot and battery checks. Collect memory, storage, dropped frames, stalls, temperature and traffic over a four-hour session on a low-memory box.

## Version 0.7 acceptance checks

1. Upgrade a 0.6.0 box with saved favorites. Use the Kashi phone and a D-pad to visit both sidebar pages, all seven collections, the source selector and the recording library. Check Persian text entry and Back.
2. On an authorized clear TS feed, start a 15-minute recording. Switch channels, press Home and verify increasing file size. Stop using the notification and play the result, including pause, skip and resume after leaving. Repeat on USB. Verify that removing the drive or running out of space reports an incomplete transfer.
3. Schedule an event two minutes early, then attempt an overlap. Verify refusal. Schedule two adjacent slots and check that the second starts after the first file closes. Check a daily or weekly reservation after a reboot. Compare exact access granted and denied. Test sleep and notification denial separately. Record actual start and finish times.
4. Check an unsupported stream and a loss of connectivity before and after the first segment. Confirm that only compatible alternatives can be used before writing and that partial data is retained. Inspect wake lock and service shutdown after stop.
5. Start the source test, cancel it with Back and check restoration. Repeat to completion. Compare each source's sound, video, delay and buffering against the displayed result. Test under a metered connection only if authorized.
6. Configure a trusted XMLTV source with a matching station and a fresh event. Test offline reuse, a failed refresh and removal. Check the four-hour playback soak separately.

## Version 0.6 acceptance checks

1. Upgrade from 0.5.0 with saved favorites. Confirm the new source counts, numbers and Kashi accessibility controls.
2. In the timeline, move between today and tomorrow near midnight, filter upcoming favorites, then test a dated sports listing and a reminder. Check the box clock and time zone.
3. Confirm a preferred source survives leaving and reopening a station. Report a broken choice, verify same-edition recovery and test the cooldown after five minutes. Clear history and repeat with history disabled.
4. Compare primary and alternate playback inside the target region. Several hosts can use one upstream. Record first frame, sustained audio and video, decoded size and actual failover separately.
5. On a low-memory box, start a stream while guides download, then leave the app. Verify cancellation and measure decoder memory, peak process memory, transfer size and stability during a four-hour run.

## Version 0.5 acceptance checks

1. Verify the profile in Settings. Measure cold start, process memory, search latency and time to first frame on a low-memory box.
2. With the paired Kashi phone, enter `shabake se`, **فوتبال الان** and a malformed alias. Check D-pad navigation, a two-digit jump, out-of-range numbers, Back during digit entry and last-channel toggle.
3. Compare the current and following broadcasts with the provider at the same instant. Check an empty day, conflicting manual schedule, favorites and disabled downloads.
4. During playback, inspect the reported dimensions. Restrict bandwidth, restore it and verify recovery and the saved quality preference. Pause for longer than ten seconds. Exercise Home and screen-off.
5. Record a four-hour playback run separately with first-frame failures, dropped frames, stalls, reconnects and peak memory. Automated clock tests cannot establish endurance.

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

## Version 0.2 on the box

1. Use the phone to search **ورزشی فارسی** and **France 24 Arabic**. Check the selected feed language when starting playback. Open **کشورها**, search for **آلمان** using the built-in keyboard, choose the country and then enter a genre. Clear the filter and repeat with a two-letter country code.
2. If **گفتاری** appears, try a Persian phrase with the system recognizer. Cancel a second request and verify that the existing query survives. Check typing on a box without a speech provider.
3. During playback, open **مرور شبکه‌ها**, page through the list and press Back. Check that playback continues uninterrupted. Reopen the list and select another channel. Check one channel change per click.
4. Choose 480p on an adaptive stream with a suitable rendition. Check the saved preference after a restart. On a multilingual feed, switch audio and text subtitles, then hide captions. A channel with a single fixed rendition may exceed the quality preference.
5. Disable history, play a channel until the first picture and check that no new entry appears. Cancel clearing history once, then confirm. Verify that favorites remain. Compare the local search and first-picture times against an external timer.
6. Run **تازه‌سازی لینک‌ها** on a connected box. A successful check may report zero changes. Interrupt another download and verify that the previous data remains usable. Reset to the packaged links, reopen offline and search again.

## Version 0.3 on the box

1. Upgrade from 0.2.0 and check previously saved channels. Type **نسیم** using the built-in keyboard, change it quickly to **ورزش**, then play a suggestion using the phone and repeat with a D-pad. Back should restore the last search.
2. Enable logos on a metered test connection. Check placeholders while offline, rapid page changes, reusing cached images, disabling artwork and leaving the app while an image is loading. Confirm the previous channel's artwork never appears on a new card.
3. Import a small permitted M3U file through the system picker. Search **فهرست من** by title and group. Play an entry, favorite it and confirm it survives a restart. Try replacing the file with a malformed one. Check the previous data remains available. Check cancellation and confirmed deletion independently.
4. Import a current XMLTV file for one bundled and one personal channel. Compare the displayed time and current programme with the provider. Use Info, the schedule button, Back and paging. Observe an actual programme change. Repeat offline with a saved schedule.
5. Reorder several favorites and assign a channel to each group. Cycle the group button, switch pages and reopen the app. Verify group membership and relative order. An edit action should never start playback.
6. Follow the [source selection checks](SOURCES.md) with a channel that has multiple links in the same language and edition. Verify manual selection and recovery with history enabled and disabled.

## Version 0.4 on the box

1. Install over the signed 0.3 preview. Verify favorites, previous history and any explicit logo preference. Start offline, then reconnect. Check that old schedules never show expired entries as live.
2. Browse Persian channels and select Turkey in the country picker. Confirm that current and next titles only appear for matches. Compare the times to the broadcaster using the device clock. Try an unsupported country and return to a known channel.
3. Open the timeline via Guide and the home footer. Enter a programme title with the phone and the built-in keyboard. Navigate across hours, toggle a reminder, cancel it, then start playback from a current programme. Check delivery while Live is in the foreground. Check no background notification after leaving.
4. Verify both download toggles independently. Watch network activity while rapidly typing, starting playback and leaving the app. Test metered and unmetered connections. Compare initial load and cached visits.
5. On a mirror-enabled test build, exercise an updated snapshot, unchanged digests, an interrupted transfer and a reset. Use the default direct build for offline fallback tests.

## Short stress pass

- Open several direct streams on the actual network. Check picture, audio, aspect ratio, start latency and A/V sync. Track inaccessible sources separately from successful starts.
- Switch 30 times including across a page boundary, press Home during buffering, reopen the app, drop Wi-Fi, reconnect, then use Back. The last choice must win. Check that the last decoder is released.
- Inspect process memory after several cycles with `adb shell dumpsys meminfo ir.kashi.live` on a development box. Compare steady state across runs. Record the 95th percentile input-to-result latency against the 150 ms target and median time to picture against the 3 s target on healthy feeds.
- Repeat favorite and recents checks after an in-place upgrade signed with the same test key. Catalog changes should leave saved channel IDs intact.
- Treat all device-dependent checks as pending until run on the actual box. No four-hour gate applies.
