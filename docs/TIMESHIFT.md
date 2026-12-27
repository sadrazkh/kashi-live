# Temporary replay in version 0.8

## Operation

During live playback select **بازپخش** and choose 5, 15, 30 or 60 minutes. The app collects two complete segments before switching the existing player to a private rolling HLS playlist. Press Pause and Play as usual. The same menu lets you move 30 seconds in either direction, return to the default live position, save the currently buffered section or clear it. Fast Forward and Rewind keys work when the window is ready. Available history starts when the feature is enabled. Live playback normally trails the newest segment by several seconds.

## Storage and bandwidth

The feature starts off. Enabling it can briefly overlap the live and recording requests. Once switched, the same player reads the local playlist and only the window worker downloads the live source. Independent background recording can still use an additional stream. No local HTTP listener, server, codec library or transcoding is needed.

The rolling buffer stays in app cache on internal storage. It keeps at most the selected duration, 1,200 complete segments and a byte budget of 24 MiB per requested minute or half the free space at startup, whichever is smaller. Segment boundaries determine the actual duration. One pending segment, metadata, the initialization file and a save in progress can use additional space. The worker stops if free space falls below 128 MiB at a segment boundary. The app publishes the manifest atomically after each complete segment. Evicted files are removed unless temporarily retained by an export.

**ذخیرهٔ بازپخش** saves the whole currently available window, independently of the cursor. The app copies complete segments on a separate thread to the selected recording folder. USB requires a compatible system picker. Export takes additional space and can fail if Android stops the process. Verify the saved copy in **ضبط‌های من**.

## Boundaries

The same [clear HLS constraints](HLS-RECORDING.md) apply. No earlier archive is fetched. Pausing beyond the retained window may return to live. Changing sources, retrying, switching channels or leaving the player ends temporary replay. If a transfer fails or the timeline breaks, playback can revert to the direct stream. A later session removes abandoned cache folders. Use scheduled recording for a long programme that must continue in the background.
