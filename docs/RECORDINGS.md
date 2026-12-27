# Personal recording in Kashi Live 0.7

## Start and schedule

Use **ضبط** in the live player or the remote Record key. Select 15, 30, 60 or 120 minutes, or the end of the current programme when available. **انتخاب ساعت** chooses the next occurrence of a local clock time. For future events open the timeline, enable **انتخاب ضبط** and select the programme. The two-minute early option keeps the original end time. Choose once, daily or weekly and confirm. Repeats follow a local clock interval and the original duration. A subsequent guide change does not retime the reservation.

One recording can run at a time. A reservation can last up to six hours. The local index holds 256 items. Each repeat schedules its next occurrence when the preceding one finishes. The app checks overlaps with existing active or scheduled entries when adding a job. If the preceding reservation has ended but the writer is still closing its file, the next due transfer waits for it. This can delay the start by a few seconds. Check the library for conflicts or space limits. Cancel a pending repeat to end its chain. Stopping the current transfer alone can leave the next occurrence scheduled.

## Background behaviour

Home or a channel change releases or switches the viewing player while the recording worker continues independently. Watching and recording can consume two streams of network bandwidth. The app uses a data transfer foreground service, a partial CPU wake lock and a notification with a Stop action. Allow notifications on Android 13 and newer for visible controls. The recording library and the player prompt also offer stop controls. An in-flight read may take a few seconds to stop.

On Android 12 and newer check **ضبط‌های من** → **زمان دقیق** and grant alarm access when available. Without it the alarm is approximate and the system can delay or block a background start. Reboot restores future alarms after the boot broadcast. Boot does not launch a transfer. Power loss, force-stop, vendor task killers, platform service time limits, restricted networking and sleep can interrupt recording. Reopen the app after interruptions and review unfinished items. A missed interval cannot be recovered from a live-only feed.

## Files

Use **ضبط‌های من** → **محل ذخیره** to select a writable folder, including a USB drive when the system file picker exposes one. The default is private, backup-excluded app storage. Clearing app data or uninstalling removes private files. Folder changes affect new recordings. A removable drive must remain mounted and writable. The internal path checks for more than 96 MiB free at start and stops below 64 MiB during progress checks. Provider-backed drives may report a failure only on write. No automatic deletion of old recordings takes place.

The library groups pending, active, finished and incomplete items. Play a saved file to pause, seek or resume. Use the on-screen buttons or the remote media keys for play, pause, stop and 30-second skips. Deleting a recording removes the underlying file when accessible. Review partial files before deleting. A recording that never receives usable bytes can have only a status entry.

## Compatibility

Use only sources that permit recording. Read the [format details](HLS-RECORDING.md) before relying on a channel. A live stream can play successfully and still be incompatible with saving. A scheduled start resolves the channel again. An immediate start can use the selected feed. Before the first output bytes the worker can try up to five matching paths in total with the same language and edition. Once output begins a failed transfer cannot splice arbitrary feeds together. The application contains no screen capture, transcoder or remote recording service.
