# Optional channel artwork

New installations use on-demand artwork by default. An existing saved preference is retained. Offline initials appear immediately. Enabling artwork allows the TV grid to fetch PNGs directly from Pluto TV, ImgBB, Imgur, Wikimedia and Jio's image CDN. A host can learn the viewer's IP address and infer which channels were displayed. Requests contain the logo path and no search query, watch history or account credentials. Disabling artwork returns the grid to initials and cancels pending work. A request already in progress can take until its timeout to stop.

The bundled index contains 5,027 channel references. Actual coverage depends on reachability, current publisher assets and size limits. A broken link, missing entry, rejected image or offline device leaves the initials in place. Logo references do not establish rights to redistribute or display artwork. Check attribution, trademarks, provider terms and permissions before release.

A host-side header check for two Imgur references returned status 200 with a regional unavailability message. In that case the app keeps the initials and pauses further Imgur downloads for 15 minutes. A missing HTTP reason with the observed notice length of 34,641 bytes is treated conservatively as a possible notice. This heuristic can skip a legitimate file with that size. A different notice may escape detection. The Wikimedia sample returned normal PNG headers.

## Resource limits

- Each card waits 300 ms before starting work. The loader cancels superseded bindings, ignores stale completions and uses a single worker. Idle workers retire after ten seconds.
- The app builds URLs from a fixed HTTPS origin and restricted asset path. It declines redirects and decodes PNGs up to 128 KiB and 2,048 pixels per side, sampling to a profile limit of 72, 96 or 128 pixels.
- The decoded bitmap cache holds 512 KiB, 1 MiB or 2 MiB by device class. At most 95 validated disk entries hold under 12 MiB of payload in app cache, plus keys and transient writes. A key mismatch or a 30-day expiry triggers a fresh lookup. Clear the Android app cache to remove local copies.
- Disabling the option does not delete existing disk cache entries. No download scheduler or persistent service is installed.

## Rebuild the reference index

Use the reviewed [iptv-org logo export](https://iptv-org.github.io/api/logos.json) and the matching bundled channel database. The versioned file contains only channel IDs and compact host-specific path references. No logo artwork ships in this index.

```sh
python -B tools/build_logos.py /path/to/logos.json
```

This revision accepts export SHA-256 `80f00cf928b977a89374313a225c139f01cb1fc178ff08c8dedcd4f93ed9f686`. For a newer export, inspect the schema, origins, path filters and coverage before changing the digest. The builder selects active PNG entries, prefers a channel-wide logo and excludes white-only variants. Run `LogoTest` after regeneration. Its fixtures exercise the index, payload bounds, downsampling, cache reuse and cancellation without contacting image providers.

## Version 0.4 updates

The index includes 407 channels with alternatives on different hosts. Each sorted row holds a channel ID followed by one to three tab-separated references. Cached candidates take priority over downloads. Images over 8 KiB are recompressed as WebP at quality 90 for storage if that reduces size. The working image stays limited to 128 pixels per edge.

The optional mirror installer accepts plain or gzip-compressed TSV, validates ordering and all references, then atomically replaces the previous file. It accepts 4,000 to 12,000 rows and at most 384 KiB decoded. Reset returns to the APK snapshot. Use the builder with `--fresh --out FILE` only for a trusted, reviewed source. This skips the historical export digest check.
