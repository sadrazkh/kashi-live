# Kashi Live 0.28.0

## Inventory

The bundled catalog has 6,779 stations and 9,801 stream rows. There are 255 Persian-tagged services, 46 short of 301, and 291 sports services. The goal of 130 Persian stations with alternate paths remains open at 108. The count includes 14 GEM stations with multiple paths. An address count cannot establish independent service or successful decoding.

The nine new IDs include eight services with Persian programming and Iman TV under Dari and Pashto. Araz News and Balochistan TV are multilingual. Araz News and Romantico TV Show are listed as TV and radio simulcasts. See [Persian sources](FARSI28.md) for evidence. [Sports and Nat Geo](SPORT28.md) documents three additional sports paths. No direct Nat Geo playback was confirmed.

## Playback

The [GEM network review](GEM28.md) describes metadata checks. In a separate Android 14 emulator test the Food 2 and Kids backups stalled on cp12 and cp13. Inspected video headers on cp12 indicated H.264 High, 1920x1080, interlaced top-field first. The working Food path reported progressive 960x540. Buffer traces sometimes showed over ten seconds queued while renderer counts stayed flat. This is consistent with a decoder problem but does not identify the root cause on a hardware box. An experimental 18-second target offset did not restore sustained playback and was removed.

These specific routes remain available through manual selection and the existing source test. Automatic recovery excludes them until the device has observed sustained playback on that route within 24 hours. A frozen picture revokes that preference. Turning off history prevents automatic promotion. The primary is unchanged. Test on the target box under Source before relying on a backup.

The [emulator harness](STATUS27.md) accepts --seconds 10, 30 or 120. Traces cover the initial 50 samples. Each tuple contains elapsed milliseconds, player state, position, buffered milliseconds, rendered output count and loading status. A long test also monitors the maximum gap in frame progress. Run only on authorized sources. No Android test code is shipped in the preview.

## Updates and history

The existing lineup job publishes links.json in lineup-v1 alongside the daily catalog and packs. It contains an additive set of approved Persian addresses. The initial edition holds 18 rows including routes already shipped. A reviewed change to the supplement can be distributed without shipping a full database. The same language and feed are required, duplicates are skipped and the client keeps at most five sources. The original station and primary remain intact. The app validates HTTPS paths and size, installs atomically, retains the previous valid local file and resets both on request. This checks structure and origin. A syntactically valid stream may still fail to play.

GitHub Actions keeps up to 2,048 reviewed route fingerprints in ledger.json alongside the rolling samples. Cache eviction may reset history. Last advancement is separate from playback. To include local observations in a development copy, run the following against a downloaded manifest report and an unmodified completed probe report.

```sh
python tools/ledger28.py samples.json ledger.json --probe playback.json
```

Playback joins require one unique station and hostname match. The probe file's modification time supplies the timestamp. Recovery and experimental mirror reports never count as normal successful playback. The ledger does not publish routes or run on the Android box.
