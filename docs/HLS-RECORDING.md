# Live recording in 0.8.0

Only record providers that allow personal saving. The worker copies clear HLS packets on a single blocking thread. It requires no encoder, decoder or remote service. The caller owns storage, expiry, stop controls and notifications.

## Compatibility

The entry point is an HTTPS m3u8 URL. Master variants use a configurable advertised bitrate ceiling, defaulting to 2.5 Mbps. The lowest eligible variant wins if none fit. Single renditions have no rate cap. At 2.5 Mbps an hour uses roughly 1.13 GB. The writer accepts muxed 188-byte MPEG-TS or fragmented MP4 with one stable EXT-X-MAP initialization section and complete moof/mdat fragments. It rejects key tags, protected metadata markers, encrypted TS packets, byte ranges, external audio groups, partial segments as standalone input and map changes. Live playback can support more formats.

A request allows up to three HTTPS redirects on the same host or a configured provider/CDN suffix. Relative references resolve against the final response URL. Credentials, fragments, IP literals, nonstandard ports and arbitrary query parameters are rejected. Only short allowlisted format, quality, language, timestamp and HLS options are accepted. By default, address checks reject local or private DNS results before opening a connection. Hosts using [proxy-side DNS](INTEGRATION.md) must enforce this policy at the proxy. A separate DNS resolution during connection can still change the result. Hosts can observe the device address and stream path.

## Limits and recovery

Playlist input and buffered MP4 metadata are each capped at 256 KiB by default. Regional telewebion.ir manifests can use up to 512 KiB and include short city and ISP routing hints. Long manifests retain only the latest 48 segment references for processing and wait at least 3.5 seconds between polls. Segments are limited to 32 MiB, using a 24,064-byte copy buffer. Capture starts at the most recent complete segment. Sequence numbers suppress duplicates. A failed media read can retry twice before writing. The gap-aware API can retry active playlist reads four times and skip an expired segment. The caller receives a discontinuity marker before resuming. Eight stale windows stop capture. A failed or interrupted write can leave a partial file. The worker never retries a partially written segment.

The format callback announces TS or fMP4. The segment callback reports zero for completed initialization bytes and the declared duration in milliseconds for each complete segment after flushing. No completion callback is issued for a truncated segment. The strict legacy entry point still stops at a gap.

## Verification

Eleven offline writer tests cover master selection, live edge, cancellation, unsafe inputs, failed writes, recovery, query rules, CDN matching and MP4 metadata checks. A separate synthetic HLS replay produced a 431,252-byte file identical to its initialization and media bytes combined. FFmpeg decoded H.264 and AAC successfully on the host. Verify playback, USB removal, interruptions and long sessions on the target TV box.
