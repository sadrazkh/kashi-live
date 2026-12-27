# Manual stream refresh

The bundled database supplies channel identities, search names, languages, feed IDs and permitted HTTPS origins. A viewer-initiated check downloads [the public stream directory](https://iptv-org.github.io/api/streams.json) directly over HTTPS with redirects disabled. There is no scheduled sync or channel probing. The request does not include queries, favorites or viewing history. The provider can see the requesting network address.

The parser processes one JSON row at a time. It limits the decoded export to 12 MiB and 75,000 entries. A complete array must match at least 75% of bundled channels. This catches truncated files and major schema drift. Connection and read timeouts are 8 and 10 seconds. Cancellation is cooperative and can wait for an in-progress read.

A new manifest path must match an existing channel, feed and HTTPS origin at port 443. The app rejects credentials, query strings, fragments, unsupported headers and suspicious or encoded path components. Surviving URLs retain their relative priority. Each edition can gain up to two alternative paths before the remaining bundled fallbacks. An unrecognized origin or edition requires a reviewed APK update. The change count compares against the bundled directory, so a successful check can report zero or repeat the same number.

The app stores only changed rankings and paths plus the successful check time in private, non-backed-up storage. An atomic rename publishes the new file after validation and sync. Download, parsing and validation failures preserve the prior file. Reset removes local changes. The app revalidates stored entries against the installed catalog at lookup time.

The upstream directory is community-maintained and does not provide a publisher signature for this flow. HTTPS and origin checks do not establish distribution rights, playback success, content identity or current regional availability. The snapshot's exclusion list changes with APK updates. New blocklist entries require a refreshed bundled catalog. Review permission for path changes before distributing an edition with a restricted allowlist.
