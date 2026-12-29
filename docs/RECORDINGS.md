# Personal recording in Kashi Live

## Storage and recovery in 0.19

The percentage covers writing and reading back every part. The final percent requires successful verification. Cancel stops at a chunk boundary, subject to a blocking device operation. Cleanup of new files is best effort when access is lost. Original recordings remain indexed. A selected Android external storage root can optionally supply its free space. An unavailable value does not imply an empty drive. Check available space and the folder permission after a drive error.

When HLS explicitly ends before the requested stop time and a compatible candidate remains, the recorder removes that ended source from the current session and starts a separate part. A gap marks the job incomplete even when a backup continues to the requested stop time. Previously received parts remain available. Recovery can miss or repeat content across unsynchronized origins.

## Finding and copying recordings in 0.18

Choose **Record** in the player or select a programme in guide recording mode. The prompt shows the destination, duration, estimated size and internal free space when applicable. Select the destination row to use private storage or choose a folder with the Android picker. The destination for a scheduled item is read when the service starts. Moving to a different drive does not move existing files.

Private recordings are under the running application's noBackupFilesDir/recordings. They are not gallery entries. Clearing app data or uninstalling removes them. For an embedded build the running application is the host. Removable storage requires a writable document tree, persistent permission and a connected drive. A provider may hide the drive label or capacity.

While capture runs the home and player controls show a recording indicator. The foreground notification opens the library. The result notification opens the page containing the saved or partial item and focuses its first action. System notifications depend on device policy and permission. Check **My recordings** if they are disabled.

Use **Copy** on a private recording and choose a writable folder. Live creates numbered TS or MP4 files, reads them back, compares SHA-256 digests and leaves the source intact. It attempts to remove new copies if any part fails. Lost access can leave incomplete copies behind. Wait for confirmation before removing storage or clearing app data. Copies outside the library are independent and are excluded from its quota.

**Categories** includes a filter for successful local audio/video samples over the past 24 hours. A cached result must match the channel, route and current source URL. The filter makes no network requests.

## Quality, sample check and storage

Select economy, normal or high for an advertised ceiling of 0.85, 2.5 or 5 Mbps on multi-variant HLS. The prompt estimates size at the selected rate and warns when indexed usage or internal free space appears insufficient. A provider may only offer a higher rate. The rate is retained in repeats. Older reservations default to normal.

Choose **آزمایش ضبط** from the live recording prompt to fetch a short sample using the normal quality target. The phone or box checks sample tracks locally with MediaExtractor. It checks for both audio and video samples. It does not decode every frame. The temporary file is removed afterwards. The cooperative limit is 15 seconds or about 8 MiB, subject to a progress interval or in-flight read. Positive and negative results expire after 24 hours. The cache uses up to 256 preference entries including route-specific hashes and station IDs. The source panel can also identify a previously successful backup for the same edition and language.

In **ضبط‌های من** use **سقف فضا** to set a quota across indexed files, including external storage. The default is unlimited. Automatic deletion is disabled by default. If explicitly enabled, it can permanently remove the oldest completed, unlocked recordings during a new write, including on external storage. Protect important files with **محافظت**. An unavailable drive may prevent cleanup. The cap is checked periodically and can be exceeded briefly. External free space and permission availability depend on the provider.

The [temporary replay window](TIMESHIFT.md) has separate limits. A saved copy uses the current recording destination.

## Start and schedule

Use **ضبط** in the live player or the remote Record key. Select 15, 30, 60 or 120 minutes, or the end of the current programme when available. **انتخاب ساعت** chooses the next occurrence of a local clock time. For future events open the timeline, enable **انتخاب ضبط** and select the programme. The two-minute early option keeps the original end time. Choose once, daily or weekly and confirm. Repeats follow a local clock interval and the original duration. A subsequent guide change does not retime the reservation.

One recording can run at a time. A reservation can last up to six hours. The local index holds 256 items. Each repeat schedules its next occurrence when the preceding one finishes. The app checks overlaps with existing active or scheduled entries when adding a job. If the preceding reservation has ended but the writer is still closing its file, the next due transfer waits for it. This can delay the start by a few seconds. Check the library for conflicts or space limits. Cancel a pending repeat to end its chain. Stopping the current transfer alone can leave the next occurrence scheduled.

## Background behaviour

Home or a channel change releases or switches the viewing player while the recording worker continues independently. Watching and recording can consume two streams of network bandwidth. The app uses a data transfer foreground service, a partial CPU wake lock and a notification with a Stop action. Allow notifications on Android 13 and newer for visible controls. The recording library and the player prompt also offer stop controls. An in-flight read may take a few seconds to stop.

On Android 12 and newer check **ضبط‌های من** → **زمان دقیق** and grant alarm access when available. Without it the alarm is approximate and the system can delay or block a background start. Reboot restores future alarms after the boot broadcast. Boot does not launch a transfer. Power loss, force-stop, vendor task killers, platform service time limits, restricted networking and sleep can interrupt recording. Reopen the app after interruptions and review unfinished items. A missed interval cannot be recovered from a live-only feed.

## Files

Use **ضبط‌های من** → **محل ذخیره** to select a writable folder, including a USB drive when the system file picker exposes one. The default is private, backup-excluded app storage. Clearing app data or uninstalling removes private files. Folder changes affect new recordings. A removable drive must remain mounted and writable. The internal path reserves 96 MiB plus a 1 MiB opening margin. Free space is rechecked during progress updates. Provider-backed drives may report a failure only on write. No automatic deletion of old recordings takes place.

The library groups pending, active, finished and incomplete items. Play a saved file to pause, seek or resume. Use the on-screen buttons or the remote media keys for play, pause, stop and 30-second skips. Deleting a recording removes the underlying file when accessible. Review partial files before deleting. A recording that never receives usable bytes can have only a status entry.

## Compatibility

Use only sources that permit recording. Read the [format details](HLS-RECORDING.md) before relying on a channel. A live stream can play successfully and still be incompatible with saving. A scheduled start resolves the channel again. An immediate start can use the selected feed. The worker rotates through up to five paths for the same language and edition. After a gap the next attempt starts a new file. Up to 16 attempts are allowed, with at most two consecutive unsuccessful rounds across the candidate list. The library remembers the file index and playback position. A network interruption can drop content or leave a partial file that the decoder cannot open. Reported reconnection time only measures the interval between error detection and resumed writes. It excludes time spent detecting the fault. The application contains no screen capture, transcoder or remote recording service.
