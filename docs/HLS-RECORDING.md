# Live recording format

Use recording only for streams that allow saving a personal copy. `HlsRecorder` is a synchronous worker. The service owns the output stream, notification, storage limit, lifecycle and end time. The worker reports cumulative bytes after each segment and roughly every 256 KiB during larger transfers. Polling cancellation is cooperative. In-flight network reads can wait for a timeout.

## Supported streams

The first version accepts a direct HTTPS HLS manifest ending in `.m3u8`, with unencrypted, multiplexed MPEG transport stream segments and 188-byte TS packets. A master playlist selects the highest eligible advertised bandwidth up to 2.5 Mbps, otherwise the lowest eligible bandwidth. There is no hard bandwidth cap on single-rendition streams. A 2.5 Mbps programme uses roughly 1.13 GB per hour before filesystem overhead. No video decoder or encoder is needed to write the recording.

The worker sends no app-supplied authentication or referrer. It restricts child requests to the selected HTTPS host and standard port, and rejects redirects, URL credentials, query strings, keys, external audio groups, byte ranges, initialization maps and iframe-only playlists. It cannot save DRM, encrypted HLS, DASH, fragmented MP4, partial low-latency segments or streams dependent on a different CDN host. Normal live playback may still be possible for these channels. A recording request exposes the device's network address to the selected host.

## Live edge and failure handling

Recording begins with the most recent complete segment. It may include a few seconds before the request and omit the last incomplete segment. Sequence numbers suppress duplicates across overlapping windows. A missing sequence, explicit gap, malformed packet or eight consecutive stale polls stops capture. The service can retain a partial file. Replay of that file depends on usable stream headers and keyframes. The worker validates packet alignment and sync bytes but cannot guarantee decodability or continuity across broadcaster discontinuities.

Playlist input is limited to 256 KiB. Media segments are limited to 32 MiB each and copied in packet-aligned blocks of at most 24,064 bytes. A failed read can retry twice before any output for that segment. A partially written segment is never retried. A failed destination or interrupted stream can leave incomplete data on storage.

The five offline tests in `HlsRecorderTest` use generated playlists and synthetic packet markers. They cover live-edge selection, bitrate selection, chunk alignment, duplicate suppression, unsupported inputs, a transient failure, cancellation, a gap and destination failure. These tests contain no broadcaster media. Check a recording-authorized source on the target device for video and audio replay, long sessions, network interruptions and USB removal.
