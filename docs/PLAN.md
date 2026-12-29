# Kashi Live delivery plan

## Version 0.24.0 delivery and acceptance

Review the weekly linked playlist queue and twice-daily [source reports](DISCOVERY24.md). Preserve independent checks for broadcaster identity, permission, programme overlap and regional availability. Targets remain 301 Persian and 350 sports entries. The 0.24 candidate has 241 and 285 respectively. Verify the most promising new routes on additional networks. Recheck long playback and the 48-hour sample history separately. A working schedule cannot establish an eligible public stream.

## Version 0.23.0 delivery and acceptance

Deliver optional packs independently of the APK. Validate selective fetch, checksum failure, removal and retained bundled rows. Keep 0.22 clients on the original feed. Test the release against Media3 1.4.1. The APK contains 236 Persian entries. Reaching 301 needs another 65 distinct stations with verified language and public, usable streams. Continue checking the 13 GEM stations for independent providers. Additional sports, overall channel and guide goals remain open. Continue reviewing the broadcaster reports and alternative origins before publication.

## Version 0.22.0 delivery and acceptance

Keep direct channel playback ahead of schedule coverage. Validate distinct station IDs against the 0.21.0 catalog and sample two moving playlists. Recheck the 13 existing GEM routes and report the directory availability rate separately. Check conditional delivery, invalid updates, rollback, Farsi and English filtering, and a signed preview below 2,000,000 bytes.

The targets of 301 Persian stations, 351 sports stations, 7,000 total, 120 Persian stations with multiple sources and 81 daily guide stations remain open. Keep the 0.21.0 longer-term goals below. Record the release count separately from the optional daily supplement.

## Version 0.21.0 delivery and acceptance

Prioritize distinct Persian and sports services. Compare IDs, terms and addresses against the previous database, record two advancing HLS sequence numbers per new station and keep backup URLs out of the new station count. Test both UI languages and remote selection. Ship no runtime crawler. Preserve the SQLite schema, host integration and signed preview ceiling of 2,000,000 bytes.

The reviewed set reached 6,631 channels including 231 Persian stations. The longer-term goals of 7,500 total and 300 Persian services remain open. For GEM, require a second origin, a matching edition and independent verification. Continue measuring automatic guide coverage separately across seven days. [Verification](VERIFICATION.md) records the release checks.

## Version 0.19.0 delivery and acceptance

Use small, verified additions to the existing publisher for Persian schedules. Require 81 distinct automatic stations within 24 hours in every four-hour observation over seven days. Check independent GEM alternatives for station identity and compatible editions before inclusion. Preload and verify test images, run offline Robolectric tests, cap the preview at 2,000,000 bytes and compile separately against Media3 1.4.1. Keep all changes in Live. See [guide measurement](GUIDE19.md) and [verification](VERIFICATION.md) for gaps.

## Version 0.18.0 delivery and acceptance

Keep Live scoped to the standalone repository. Exercise Persian and English navigation, persisted choices, phone text input and a switch back to Persian. Test temporary and saved recordings separately. Check every exported part and the originals after failure. Track automatic schedules independently of previously published or manually reviewed listings. The coverage target is 81 distinct Persian services per 24-hour horizon, maintained over 42 four-hour windows. Keep the signed build below 2,000,000 bytes and compile against Media3 1.4.1 in isolation. See [verification](VERIFICATION.md) for remaining hardware and coverage work.

## Version 0.12.0 delivery and acceptance

Keep the Android preview below 2 MB with no additional runtime dependencies. Confirm per-station track recovery, local caption timing across picker cancellation and channel changes, bounded search history and independent GEM playlist monitoring. Check compatibility against Media3 1.4.1 separately. Report fresh XMLTV coverage at one instant. Accept only identified, public second sources that pass live checks. Document missing data and device tests in [verification](VERIFICATION.md).


## Version 0.9.0 delivery and acceptance

Keep the 24 reviewed additions available on first launch with no network. Check bilingual GEM search, daily incremental updates, invalid feed rollback, same-language recovery and multi-file import using the existing TV controls. Verify size and signature continuity on the standalone preview and compile against the host Media3 version in isolation. Reserve device playback, regional access, guide availability and sustained buffering measurements for box checks. See [verification](VERIFICATION.md).

## Version 0.8.0 delivery and acceptance

Target at least 81 Persian channels with current or upcoming listings. Count current, next and alternative URLs separately. Keep the directory goals of 180 Persian stations and 100 with matching alternatives separate from the date-specific guide measurement. Require a distinct verified identity for each addition. Check the [measurement](VERIFICATION.md) before claiming any target.

Keep the signed preview below 2.2 MB, the automatic guide cache at 20 MiB or less and the recorder limited to one active background transfer. Offer explicit recording probes and optional, disk-backed time shift. Test playlist and continuity rules independently of the Android player. Before broad release, run the [hardware checks](DEVICE-CHECKS.md), with particular attention to low-storage behaviour, remote control, audio and sustained recording.

## Version 0.7.0 delivery and acceptance

Keep the optimized APK below 2 MB. Use a single on-demand worker and packet-aligned buffering for saved programmes. Support scheduled starts, repeats, explicit stop, retained partial files, a local library and optional document-tree storage. Keep the launcher independent. Validate transfer rules with synthetic fixtures and run a real device test across Home, sleep, reboot, low space and removal of a USB drive before wider distribution.

Measure programme coverage at the same UTC instant for all 172 Persian-tagged channels. The target remains more than 80 stations with current or upcoming programmes. Count distinct live alternatives separately. Test playback on demand to avoid continuous background probing. Document actual results and missing evidence in [verification](VERIFICATION.md).

## Version 0.6.0 delivery and acceptance

Keep the independent Android TV launcher entry, the native Kashi-compatible editor and the 0.5 memory profiles. Aim for an optimized preview below 2 MB. The directory still ships with 172 Persian-tagged stations. Count fresh current listings, current-plus-next and any upcoming listing separately at a common time. Compare against the target of 80 to 120 stations with schedules. For backup paths, count distinct URLs with the same station ID, edition and language against a 60 to 80 station target. Verify playback independently on a real box.

Regional and broadcaster requests run in the foreground with at most two schedule workers on high-memory, unmetered devices. Other profiles use one. New sources can fill gaps in retained programme data. The optional [static publisher](STATIC.md) can merge approved feeds. The default build needs no publishing account, proxy or custom backend.

See [verification](VERIFICATION.md) for results and [device checks](DEVICE-CHECKS.md) for acceptance work.

## Version 0.5.0 delivery and acceptance

This preview adds domestic and Persiana schedule adapters, current-title shortcuts, favorite schedules, dual-script search, numeric tuning, last channel recall, frame monitoring and temporary quality fallback. All processing remains on the device.

| Device class | Media buffer target | Decoded artwork | Long edge | Automatic lookahead |
| --- | --- | --- | --- | --- |
| Low | 4 MiB | 512 KiB | 72 px | 24 hours |
| Normal | 8 MiB | 1 MiB | 96 px | 48 hours |
| High | 12 MiB | 2 MiB | 128 px | 72 hours |

Android low-RAM mode, up to 1536 MiB of reported RAM or a heap class up to 96 MiB selects Low. High requires at least 3584 MiB of RAM and a heap class of at least 256 MiB. Other devices use Normal. Decoder allocations, temporary files and process memory are separate. The preview APK budget stays at 2.5 MB.

Open acceptance work includes on-box remote, decoder, latency and endurance checks. Measure the 100 ms search and 2 second tune goals separately. Count actual fresh listings against all 172 Persian-tagged channels at one instant. A 70% target requires at least 121 channels. Historic rows from different dates cannot be added together. Only 14 channels in this set carry an alternate URL in the packaged catalog. The target of 60 needs more confirmed sources. A second URL alone cannot establish an independent working feed.

## Previous milestones

## Phase 1 — independent TV app

The first release targets Android 8 and later. The main use case is a viewer choosing the app on a Kashi tile, entering a Persian channel name with the phone, and pressing OK to start a live stream. A physical D-pad must cover the same path. Kashi stays the Home app. Kashi Live must never take the foreground on boot or resume playback after the user has left.

- Ship a compact, read-only catalog and normalized aliases. Resolve channels locally before starting any network operation. Use direct HTTPS HLS and DASH playback with one decoder session.
- Keep the UI native and the number of channel cards fixed. Show language and country independently. The initial theme follows Kashi theme 9, with Persian typography, a dark plum background and amber focus. The current Kashi app launcher does not pass the selected theme.
- Keep a real, editable field in the accessibility tree for the Kashi remote. Offer a Persian and Latin keyboard, focusable channel cards and named playback controls. Avoid actions that require long presses, pointer input or a specific keyboard.
- Use a serial worker for SQLite and discard superseded results. Store favorites and the last 32 watched IDs separately from the catalog. Only count a channel as watched after a rendered frame.
- Stop the player on departure. Bound recovery time per outage, avoid changing languages on automatic failover, and let viewers switch sources manually. See [device checks](DEVICE-CHECKS.md).

## Phase 2 — device-local discovery and playback controls

Implemented in 0.2.0. A localized, paginated country selector separates broadcast origin from language. Combined queries and optional system speech recognition feed the same local index. Quality preferences persist across channels. Playback exposes audio and text subtitle options when available. A separate quick list can browse the current result set while playback continues.

The settings screen supports local metrics, history controls, a user-initiated source refresh and a return to packaged links. Updates use owner-initiated HTTPS download and validation against the existing channel and origin set. No custom sync backend is required.

## Phase 3 — personal lists, schedules and source reliability

Implemented in 0.3.0. Use the existing local query results for three keyboard suggestions. Download artwork for visible cards only when enabled. Favor sources that played reliably on this device within the same language and edition. Keep history controls authoritative. Allow user-provided XMLTV guides and M3U playlists, bounded imports, three favorite groups and reordering. The app can continue playing while the viewer reads a schedule.

This version adds no runtime library, startup task, storage permission, pairing service or dedicated backend. The launcher starts Live by package and supplies no theme identifier. Keep the existing palette until a compatible interface becomes available. The original launcher stays unchanged.

## Phase 4 — on-device guide and optional static publishing

Version 0.4.0 brings now/next cards, a searchable TV timeline, foreground reminders and on-demand regional schedules. The default client consumes public schedules and image files directly. The publisher may configure an independent static feed for complete catalog and artwork reference updates. The app performs its own bounds, freshness and structure checks. Monitor upstream failures and review rights before any public deployment.

Resource targets are 2.5 MB for the preview APK, 1 MiB decoded artwork cache, 12 MiB artwork disk cache and 15 MiB of retained automatic guide databases. Temporary download and import files, manually imported databases and decoder allocations are separate. A physical box is needed to measure total memory, startup time and CPU. No runtime library, service, custom backend or launcher modification is required.

## Subsequent work

1. Test with the actual box, paired phone and network. Measure decoder memory, latency, remote-key behavior and link availability. Capture any device-specific layout issues.
2. Evaluate expanded publisher-approved channel coverage, an externally signed full catalog, and a licensed source of automatically updated programme data.
3. Gather independent multilingual query examples and improve aliases without breaking number handling or name precedence. Explore optional theme synchronization when the launcher can provide a theme ID.
4. Keep a phone layout and other distribution targets separate from the TV milestones.


## Acceptance evidence

Run offline catalog checks, JVM recovery tests, Android view and accessibility tests, and a signed APK verification at each handoff. The host tests cover logic and rendering. A physical box is still required to validate live picture and audio, key forwarding, TV overscan, memory use and network behavior. Continuous four-hour playback is optional.

## Version 0.13.0 status

Dated GEM and Persiana cards, a Baran bulletin reader, optional review-only OCR, personal fallback matching, playback language defaults and clock adjustment are implemented. The [verification snapshot](VERIFICATION.md) reached 44 stations with listings. To reach 81 at this snapshot would require at least 37 more distinct stations. Prioritize reliable provincial feeds and recurring publisher-authorized satellite schedules. Recheck after expiry and on the actual TV. The directory and public fallback totals have not grown. Keep independent public GEM mirrors, sustained playback and paired remote checks open.

## Version 0.14.0 status

The scheduled publisher now handles dated ICC Plus posts and validated image fallbacks for Persiana and three GEM services. It also checks unexpired coverage against the prior snapshot and reports possible new GEM hosts. The Android client adds current and evening views, title fallback, station receipt times, recent playback counts and retry refinements. The catalog has 222 Persian services. Reaching 81 stations with listings from the measured 43 requires 38 more distinct current or future schedules. The main constraint remains reliable broadcaster data for provincial and satellite services. Separate [domestic](REGIONS14.md) and [GEM](GEM14.md) findings describe the rejected leads. Recheck coverage after the weekly rollover and verify TV playback, recording and remote behavior on hardware.

## Version 0.15.0 status

The new publisher compares automatic and delivered counts over seven days. At the local overnight check both paths covered 29 IDs, leaving 52 to reach 81. Recheck domestic availability in the morning and at the weekly card rollover. Prioritize current, permitted regional data with a station identifier, timezone and bounded times. Track any new GEM origin separately until independent playback and failover are confirmed. The [release checks](VERIFICATION.md) describe device work still outstanding.

## Version 0.16.0 status

Two new adapters brought automatic overnight coverage from 29 to 43 in a same-clock comparison. Thirty-eight more unique stations are needed at that sample. Recheck around the next calendar change. Seek a permitted bulk feed with stable station IDs. The regional export has ambiguous empty IDs and clock-only rows. Keep these excluded until linked to real titles and editions. Verify new sports feeds and the external NOW handoff on the target hardware. The [GEM review](GEM16.md) documents the remaining need for a separate origin.

## Version 0.17.0 status

A same-clock local comparison reached 47 delivered and 46 fresh Persian stations. One edition required valid retained listings. Recheck the [history](https://github.com/sadrazkh/kashi-live/blob/guide-v1/coverage.json) before attributing a new channel to sustained coverage. Continue seeking dated bulk schedules with explicit identities. Keep unverified GEM mirrors and subscription-only Sky destinations out of the free channel list. Prioritize regional playback verification of the 41 new directory entries, including exact station identity and rights.

## Version 0.20.0 status

At the [local check](GUIDE20.md), 62 distinct IDs had automatic listings for the coming 24 hours. The target needs 19 more at this sample and all 42 four-hour slots above 80 for a full week. Monitor the public per-station file across daily and weekly changes. Prioritize named provincial schedules with explicit times, independent sources for Persian satellite stations and confirmation of any GEM backup before adding it. Check the paired phone and actual playback, recording, storage and warm startup on TV hardware.
