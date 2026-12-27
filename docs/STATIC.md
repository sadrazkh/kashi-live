# Optional static data host

The default app ships without a mirror. The Android build property `kashiDataUrl` selects a trusted HTTPS directory without a trailing slash. That directory can be a static host such as GitHub Pages. The publisher has no user database, analytics or playback proxy. Hosting providers can observe request addresses and requested regions.

## Offline generation

Python 3.10 or newer and the standard library are sufficient. Run from the project root. Choose a new destination for each snapshot.

```sh
python -B tools/test_static_feed.py -v
python -B tools/static_feed.py --out build/snapshot-1
python -B tools/static_feed.py --metadata build/metadata --guides build/xmltv --out build/snapshot-2
```

Without metadata the tool uses the committed database and logo index. The optional metadata directory holds channels.json, streams.json, feeds.json, blocklist.json and logos.json. These inputs run through the repository's [catalog](CATALOG.md) and [logo](LOGOS.md) builders. The optional guide directory contains regional UTF-8 XMLTV files like `fa.xml.gz` and `tr.xml`. Use `fa` for Persian including Iran, and lowercase two-letter country codes elsewhere. A guide must contain at least one current or upcoming programme with an exact catalog ID. Output retains start, stop, channel ID and a title, preferring Persian. Expired entries and starts beyond the 48-hour window are excluded. Regional feeds have a 16 MiB encoded and decoded limit and a maximum of 50,000 retained programmes each.

The tool constructs a new directory in staging and renames it only after all validation succeeds. Existing output directories are never overwritten. Identical inputs and a fixed `--at` epoch second produce reproducible gzip files on the same toolchain. Reserve that switch for offline tests.

## Deployment

Use a dedicated Pages site. Deploying this workflow replaces the site's entire content. Publish only material authorized for redistribution, including links, logos and schedules. Review the upstream metadata and geographic restrictions before allowing scheduled builds. The online job uses the public IPTV-org exports and does not apply a publisher-specific allowlist.

1. Set GitHub Pages to GitHub Actions in a repository you control. Protect the default branch and the `github-pages` environment.
2. Set the repository variable `KASHI_GUIDES` to a JSON map of region codes to approved, direct, public HTTPS XMLTV URLs. An illustrative value is `{"fa":"https://example.org/guides/fa.xml.gz","tr":"https://example.org/guides/tr.xml.gz"}`. Replace the example URLs. In version 0.6 a region can also specify an ordered JSON array of one to six URLs. Earlier entries have priority when intervals overlap. Unavailable and empty sources can be skipped as long as another source yields valid listings. If all fail, the build stops before publishing. Each compressed region must fit in 4 MiB. The existing client still downloads one merged regional file. Credentials, queries and redirects are unsupported.
3. Set `KASHI_DATA_PUBLISH` to `true` only when publication is intended. The [workflow](../.github/workflows/static-data.yml) accepts manual runs from the default branch and schedules one run every six hours. Only the deployment job receives Pages write permission. A failed generation skips deployment and keeps the previously published site. Revoke the variable to stop subsequent jobs.
4. Inspect the published manifest and regional feeds. Build the client with `./gradlew -PkashiDataUrl=https://owner.github.io/repository assemblePreview` using the actual trusted root. Maintain publisher control of this URL throughout the installation lifetime. See the [GitHub Pages workflow guide](https://docs.github.com/en/pages/getting-started-with-github-pages/using-custom-workflows-with-github-pages) for platform configuration.

## Wire format

The root contains `manifest.json` with numeric `schema` 1, UTC epoch seconds in `generated_at`, and lowercase SHA-256 hex strings keyed by each compressed relative path. The Android client caps the manifest at 16,384 bytes. Compressed `channels.db.gz` and `logos.tsv.gz` are limited to 2,000,000 and 400,000 bytes. Decoded limits are 6,000,000 bytes and 384 KiB. The SQLite schema comes from the existing catalog builder. The client checks for snapshots at most seven days old and permits one hour of future clock skew. Digests detect inconsistent transfers. Trust derives from the configured HTTPS publisher. The manifest has no independent signature.

The guide loader separately requests `epg/fa.xml.gz` or another configured region, validates XMLTV and keeps a local cache. Guide digests are included for inspection. The loader does not use those digests. No images or media segments are included in this distribution.
