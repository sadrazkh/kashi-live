# Optional channel artwork

The setting defaults to off. Offline initials appear immediately. Enabling artwork allows the TV grid to fetch PNGs directly from Imgur, Wikimedia and Jio's image CDN. A host can learn the viewer's IP address and infer which channels were displayed. Requests contain the logo path and no search query, watch history or account credentials. Disabling artwork returns the grid to initials and cancels pending work. A request already in progress can take until its timeout to stop.

The bundled index contains 4,916 channel references. Actual coverage depends on reachability, current publisher assets and size limits. A broken link, missing entry, rejected image or offline device leaves the initials in place. Logo references do not establish rights to redistribute or display artwork. Check attribution, trademarks, provider terms and permissions before release.

A host-side header check for two Imgur references returned status 200 with a regional unavailability message. In that case the app keeps the initials and pauses further Imgur downloads for 15 minutes. A missing HTTP reason with the observed notice length of 34,641 bytes is treated conservatively as a possible notice. This heuristic can skip a legitimate file with that size. A different notice may escape detection. The Wikimedia sample returned normal PNG headers.

## Resource limits

- Each card waits 300 ms before starting work. The loader cancels superseded bindings, ignores stale completions and uses a single worker. Idle workers retire after ten seconds.
- The app builds URLs from a fixed HTTPS origin and restricted asset path. It declines redirects and decodes PNGs up to 128 KiB and 2,048 pixels per side, sampling to a maximum edge of 128 pixels.
- The decoded bitmap cache holds 512 KiB. At most 64 validated disk entries hold roughly 8 MiB of payload in app cache, plus keys and transient writes. A key mismatch or a seven-day expiry triggers a fresh lookup. Clear the Android app cache to remove local copies.
- Disabling the option does not delete existing disk cache entries. No download scheduler or persistent service is installed.

## Rebuild the reference index

Use the reviewed [iptv-org logo export](https://iptv-org.github.io/api/logos.json) and the matching bundled channel database. The versioned file contains only channel IDs and compact host-specific path references. No logo artwork ships in this index.

```sh
python -B tools/build_logos.py /path/to/logos.json
```

This revision accepts export SHA-256 `80f00cf928b977a89374313a225c139f01cb1fc178ff08c8dedcd4f93ed9f686`. For a newer export, inspect the schema, origins, path filters and coverage before changing the digest. The builder selects active PNG entries, prefers a channel-wide logo and excludes white-only variants. Run `LogoTest` after regeneration. Its fixtures exercise the index, payload bounds, downsampling, cache reuse and cancellation without contacting image providers.
