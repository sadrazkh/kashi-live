# Stream link refresh

## Reviewed alternatives in 0.11.0

The app also reads [alternates11.json](../tools/alternates11.json) on the main branch from raw.githubusercontent.com. The same browsing and manual controls apply. GitHub sees the request IP address. The client accepts at most 32 KiB and 160 rows, without redirects. Only approved HTTPS provider and playlist path patterns in ReviewedLinks.kt can supply additions. It ignores stations without an existing unambiguous Persian edition. It appends unique URLs up to five total without replacing packaged links. A failed or cancelled import preserves the prior snapshot. Reset deletes the snapshot. No background playback probes are scheduled.

## Persian channel supplement

The standard build checks [reviewed9.json](https://raw.githubusercontent.com/sadrazkh/kashi-live/main/tools/reviewed9.json) independently of the public directory. The 24 initial entries also ship in SQLite. Automatic requests run while browsing on unmetered connections with automatic updates enabled. The daily cooldown and one-hour retry are separate from the public directory. A settings refresh bypasses cooldowns. Reset discards local additions and delays automatic checks for a day. A full static mirror disables this supplement.

The publisher is the GitHub repository on its main branch. Protect write access and review rights, identity, blocklist status and public availability before adding an entry. GitHub can observe the request address. No viewing data is sent. The client uses HTTPS with redirects disabled, 5-second connect and 6-second read timeouts, and a 64 KiB limit. SHA-256 detects unchanged content. It does not authenticate the publisher independently of HTTPS.

The file is a complete array of 1 to 200 unique station IDs and direct HLS links. The Android client restricts URLs to reviewed provider patterns. A new provider needs a client release. Each entry supplies `id`, `name`, `fa`, `country`, `cats` and `url`. New entries receive Persian audio tags and indexed names. An existing station only accepts a new preferred path at its original HLS origin for Persian audio. Its bundled fallback remains. Removing an entry from GitHub cannot delete a bundled station.

Changed snapshots are applied in one transaction to a temporary copy of the APK database. An atomic rename completes the new file before the private generation pointer changes. Concurrent readers finish their current work on the previous file. Invalid, interrupted and failed downloads preserve the previous snapshot. The grid reopens the database when idle. No per-channel requests are made during this check.

## Public stream directory

The bundled database supplies channel identities, search names, languages, feed IDs and permitted HTTPS origins. A check downloads [the public stream directory](https://iptv-org.github.io/api/streams.json) directly over HTTPS with redirects disabled. The standard build checks the directory during foreground browsing on unmetered connections when automatic downloads are enabled. A successful check suppresses another automatic download for a day. A failed attempt waits an hour. Manual checks are available in settings. The mirror build updates the catalog from static files and leaves the public stream-directory check manual. No channel probing or persistent background worker is involved. The request does not include queries, favorites or viewing history. The provider can see the requesting network address.

The parser processes one JSON row at a time. It limits the decoded export to 12 MiB and 75,000 entries. A complete array must match at least 75% of bundled channels. This catches truncated files and major schema drift. Connection and read timeouts are 8 and 10 seconds. Cancellation is cooperative and can wait for an in-progress read.

A new manifest path must match an existing channel, feed and HTTPS origin at port 443. The app rejects credentials, query strings, fragments, unsupported headers and suspicious or encoded path components. Surviving URLs retain their relative priority. Each edition can gain up to two alternative paths before the remaining bundled fallbacks. An unrecognized origin or edition requires a reviewed APK update. The change count compares against the bundled directory, so a successful check can report zero or repeat the same number.

The app stores only changed rankings and paths plus the successful check time in private, non-backed-up storage. An atomic rename publishes the new file after validation and sync. Download, parsing and validation failures preserve the prior file. Reset removes local changes. The app revalidates stored entries against the installed catalog at lookup time.

The upstream directory is community-maintained and does not provide a publisher signature for this flow. HTTPS and origin checks do not establish distribution rights, playback success, content identity or current regional availability. The snapshot's exclusion list changes with APK updates. New blocklist entries require a refreshed bundled catalog. Review permission for path changes before distributing an edition with a restricted allowlist.
