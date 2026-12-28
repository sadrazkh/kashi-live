# Offline channel catalog

The app ships a compact SQLite database at `app/src/main/assets/catalog.db`. Searching it requires no account or network. Playback connects to the selected provider and therefore needs internet access. App updates replace the full database. [Manual refresh](REFRESH.md) handles paths and source ordering for approved origins. It never probes every channel on the box.

## Bundled snapshot

| Measure | Value |
| --- | ---: |
| Channel IDs | 6,483 |
| Distinct country codes | 177 |
| Stream rows | 9,469 |
| Indexed search terms, including suffixes | 19,112 |
| Channels tagged with Persian audio | 222 |
| Channels with a Persian display label | 274 |
| SQLite file size | 2,314,240 bytes |

Every Persian-tagged channel in this snapshot has a Persian display name. Some international channels also have translated labels. These counts describe directory entries. Availability, region restrictions, language and playback support can vary.

Version 0.14 adds [two reviewed entries](../tools/candidates14.json) with a separate persian14 digest. The rebuild retained every prior channel, stream and search term. Version 0.11 adds [four reviewed Persian stations](../tools/persian11.json) with their own provenance digest. The count of country values includes the empty value for unknown origin. Version 0.9 also includes [24 reviewed Persian stations](CHANNELS.md). The supplemental JSON digest is recorded under `supplement`. The primary directory metadata comes from the [IPTV-org public API](https://github.com/iptv-org/api). The `provenance` table records the URL and SHA-256 of each raw JSON export. The directory contains no video. Version 0.8 includes [two reviewed additions](../tools/reviewed8.json) from a subsequent streams export. The builder applies them only when the base streams digest matches the bundled directory. Both Koza TV and Imam Hussein TV 1 returned HTTP 200 and an HLS header during the metadata check. Availability and continuous operation have not been verified. Source URLs in this development snapshot come from a community directory. Review stream distribution permissions and territory requirements before release. The inclusion filters do not establish those permissions.

## Build or verify a catalog

Run these commands from the repository root with Python 3.10 or newer and its standard SQLite module. Android builds use the checked-in asset and need no separate download of upstream data.

Verify the committed asset, its indexes, URL filters and alias fixtures offline.

```sh
python -B tools/test_catalog.py -v
```

For an exact rebuild, retain the matching raw files `channels.json`, `feeds.json`, `streams.json` and `blocklist.json` outside Git in `build/metadata`. Use the same version of the generator and the matching `tools/aliases.txt`, `tools/reviewed8.json` and `tools/reviewed9.json`, plus `tools/persian10.json`. This command rejects mismatched inputs and writes to a separate location.

```sh
python tools/build_catalog.py build/metadata --verify-inputs app/src/main/assets/catalog.db --out build/verified.db
```

The current asset was reproduced byte-for-byte on Python 3.13.1 and SQLite 3.45.3. The SHA-256 is `c6b18e77e802b62a8cb7a67ccd756efe3e47b0a6f019a6452ab17e08169b7c16`. Other SQLite versions may serialize the same rows differently. Source digests identify the input files but cannot retrieve past versions if upstream has changed.

For a fresh candidate, fetch the four exports once into a new directory. Do not overwrite archived input sets.

```sh
python tools/build_catalog.py build/new-metadata --fetch --out build/candidate.db
```

Review the candidate locally. To restrict the packaged catalog to approved sources, prepare a UTF-8 TSV with no header. Each row contains a channel ID, one tab and the exact approved manifest URL. Only pairs also present in the supplied directory and passing the technical checks can be included.

```sh
python tools/build_catalog.py build/new-metadata --approved build/reviewed.tsv --out app/src/main/assets/catalog.db
python -B tools/test_catalog.py -v
```

Omitting `--out` replaces the packaged database after the generator succeeds. An empty candidate fails. Review changed counts and source provenance, run Android unit tests, then increment the app version for delivery. Fixtures for deliberately removed channels must be reviewed before updating the expected results.

## Matching and playback

- Each line in `tools/aliases.txt` begins with a stable channel ID, followed by a Persian display label and optional spellings separated by `|`. Earlier lines receive higher browse priority. Keep separate channel numbers and plus variants distinct.
- The generator joins streams to channels, resolves each feed and its language, removes blocked, closed and adult entries, and deduplicates URL strings per channel. It retains direct HTTPS HLS or DASH addresses without special request headers, credentials or query parameters. Host matching is a ranking heuristic. No proxy or browser player is involved.
- A channel can have several languages and feeds. The source rank favors Persian, main feeds, English and provider-related domains. A same-language, same-feed retry should stay within the selected service.
- Both the generator and Android search code normalize Arabic and Persian letter forms, digit sets, spacing and capitalization. SQLite indexes compact names and word suffixes. The Android search ranks exact whole names before prefixes and suffixes. If no direct match exists, a bounded one-edit fallback checks up to 256 terms sharing the first two characters. A typo in those initial characters can still miss.
- The 62 examples in `tools/cases.json` target 21 known channels. They are regression cases designed alongside the aliases. Validate unseen searches separately.
- The app copies the packaged asset into a version-specific, no-backup directory and opens it read-only. A missing or unreadable copy is recreated from the APK. User selections are stored independently.

## Verification boundary

During development, the first listed HLS manifest for Iran International, BBC Persian, IRIB 3, MBC Persia, Varzesh TV, TRT World, France 24 and Al Jazeera returned HTTP 200 with HLS playlist markers on the test connection. Only manifest headers and text were checked. This does not verify media segments, hardware decoding, uninterrupted playback or availability on another network.
