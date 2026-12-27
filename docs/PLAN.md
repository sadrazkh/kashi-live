# Kashi Live delivery plan

## Phase 1 — independent TV app

The first release targets Android 8 and later. The main use case is a viewer choosing the app on a Kashi tile, entering a Persian channel name with the phone, and pressing OK to start a live stream. A physical D-pad must cover the same path. Kashi stays the Home app. Kashi Live must never take the foreground on boot or resume playback after the user has left.

- Ship a compact, read-only catalog and normalized aliases. Resolve channels locally before starting any network operation. Use direct HTTPS HLS and DASH playback with one decoder session.
- Keep the UI native and the number of channel cards fixed. Show language and country independently. The initial theme follows Kashi theme 9, with Persian typography, a dark plum background and amber focus. The current Kashi app launcher does not pass the selected theme.
- Keep a real, editable field in the accessibility tree for the Kashi remote. Offer a Persian and Latin keyboard, focusable channel cards and named playback controls. Avoid actions that require long presses, pointer input or a specific keyboard.
- Use a serial worker for SQLite and discard superseded results. Store favorites and the last 32 watched IDs separately from the catalog. Only count a channel as watched after a rendered frame.
- Stop the player on departure. Bound recovery time per outage, avoid changing languages on automatic failover, and let viewers switch sources manually. See [device checks](DEVICE-CHECKS.md).

## Subsequent work

1. Collect latency and memory measurements on the target box. Test with lower available memory, intermittent Wi-Fi and alternate codecs. Prioritize device-specific fixes over more sources.
2. Assess a manually triggered, authenticated catalog update that survives interruption. Ship catalog changes with APK updates until there is a trusted update source. Avoid scanning thousands of endpoints on a box.
3. Test independent multilingual query samples and add aliases with regression cases. Evaluate compound country and genre searches. Add voice only where the box provides the capability.
4. Explore an optional theme identifier supplied by the host, a licensed program guide and a phone layout. Keep existing Kashi installations functional with no host-side update.

## Acceptance evidence

Run offline catalog checks, JVM recovery tests, Android view and accessibility tests, and a signed APK verification at each handoff. The host tests cover logic and rendering. A physical box is still required to validate live picture and audio, key forwarding, TV overscan, memory use and network behavior. Continuous four-hour playback is optional.
