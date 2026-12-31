# Persian channel backup sources

## Reviewed additions in 0.11.0

The [new list](../tools/alternates11.json) adds one address each for FX 1 and Iran International from [FATV](https://fatv.live/) and Mohabat TV US from [IPTV Iran](https://github.com/shayanline/iptv-iran). These addresses are distinct from existing hosts. Same-host renditions returned increasing sequence numbers in two HTTPS samples on December 28, 2026. This does not verify playback or programming identity. The 23,532-byte table has 162 rows. Iran International already had an alternative, bringing the total number of Persian stations with alternatives to 84.

The [GEM review](GEM11.md) covers public link availability. [Personal M3U alternatives](PLAYLIST.md) remain user-controlled.

## Reviewed additions in 0.10.0

The [reviewed list](../tools/alternates10.json) adds 15 HTTPS playlists to the backup table, bringing the total to 159. The count of Persian-tagged stations with multiple addresses for the same language and edition rises from 77 to 82.

The [FATV directory](https://fatv.live/fa/watch/gem-food-hvxgi0) identified Persiana [Reality](https://fatv.live/fa/watch/persiana-reality-30fig2) and [Teen](https://fatv.live/fa/watch/persiana-teen-1vauhmy), Arvan TV, Datis TV, Iran Nama, Iran-e Farda, IRIB 1, 2 and 4, Amouzesh, Mostanad, IRINN, Nasim, Ofogh and Tehran TV. The [Persiana channel directory](https://persianagroup.tv/api/v1/channels) also confirmed Reality. No distinct eligible GEM source was verified. Persiana+ was excluded because the broadcaster flags it for subscription access.

On December 28, 2026, all 15 media playlists returned HTTP 200 and increasing media sequence numbers in two HTTPS requests at least 12 seconds apart. No segments were fetched. Existing addresses for Arvan, Datis, Iran Nama and Reality failed certificate validation on this network, and the old Teen address timed out. Station matching uses directory labels and catalog IDs. The checks cannot establish identical programming, independent providers, distribution rights or reliable playback. To repeat the check, run `python -B tools/check_alternates10.py --check-live` from the project root. Omitting the flag checks the reviewed file offline.

## Original selection in 0.6.0

Kashi Live 0.6.0 includes 144 alternate HTTPS manifest URLs across 65 existing station IDs. Two of these stations already had another address. Among the 172 Persian-tagged channels, the number with at least two URLs for a common language and feed rose from 14 to 77. The catalog includes multilingual stations. For example, Habib TV retains its Arabic audio label. A Persian tag does not guarantee a Persian audio track.

## Provenance

The source is the [IPTV Iran project](https://github.com/shayanline/iptv-iran) by Shayan Khaksar. The [all-streams playlist](https://raw.githubusercontent.com/shayanline/iptv-iran/main/playlists/iran-all-streams.m3u) snapshot was generated on December 21, 2026 at 11:46 UTC. Its SHA-256 is `23f681237c8a24943127c8f3f700f2624e31f4e34aa75f00c2141ec9b63fe4ce`. The APK includes the [MIT notice](../app/src/main/assets/MIT-IPTV-Iran.txt) for this curated data. Broadcasts, logos and regional access remain subject to their owners' terms. Review distribution permissions before publishing.

## Selection and playback

- The offline importer accepts an exact catalog ID with a single existing edition and a matching listed language. It rejects rows requiring custom headers, credentials, unsupported origins or URL parameters.
- For 61 Telewebion stations, an alternate must also match the original station's path key. Distinct hostnames can still share a provider or outage. Four other stations use individually reviewed paths for Tapesh, Pars TV, Payvand and Kalemeh.
- Only one rendition per new hostname is included. The importer prefers the available height closest to 720p and uses the height in the actual path. Fixed renditions may exceed the viewer's preferred resolution. New packaged rows bring a station to at most five choices. Existing stations with more choices keep their original list.
- The 21,489-byte [table](../app/src/main/assets/backups.tsv) loads lazily on the catalog worker. A row requires an unchanged catalog ID, original URL, edition and language. The automatic directory refresh uses only the base catalog as authority for new paths. It cannot authorize another stream path based solely on a host from this table.
- There is no periodic testing of streams on the box. A playback request exposes the network address to the selected host. Device-specific source history can influence later attempts when enabled.

## Repeated interruptions in 0.9.0

The visible player counts transitions into buffering after playback starts. Three interruptions within a rolling 30 seconds trigger a switch to the next untried URL for the same language and edition. This catches repeated short pauses even when the manifest keeps updating. Startup, time-shift playback and pauses do not contribute. Changing attempts, pausing and audio suppression reset the window. If no matching alternative remains, the player continues to wait under its usual timeout.

A startup timeout or an eight-second video freeze also prefers an untried alternative over reconnecting to the same address. Quick transient connection errors still get the bounded retry described in [source selection](SOURCES.md). The player reuses the existing recovery budget and timers.

With history enabled, the original stuttering URL gets a five-minute cooldown only when a replacement achieves ten seconds of sustained playback. An explicit pin survives the cooldown. This rule uses the existing local fingerprint store. No additional monitoring service, URL probes or storage files are needed.

## Coming back after an outage

The attempts above last about 12 seconds. Internet can be away much longer while the Wi-Fi or a VPN stays connected, and Android then still reports a network, so the player used to stop and wait for the viewer. It now repeats the whole round by itself, after 5, 10, 20 and then every 30 seconds. A channel that has played for ten seconds is tried for about a quarter of an hour. One that has not played yet gets four more rounds, and only when the last fault may come from the connection. A server that refuses a channel that never played still ends at once. Pausing, another channel or leaving the player ends the wait, and the viewer's own retry starts it anew.

## Checks and limits

Of 146 matching IDs in the inspected playlist, 67 had a candidate on a different hostname. Nine candidate manifest addresses were sampled with HTTPS HEAD, with no redirects or media download. The three Telewebion samples returned 403 from the test network. These hosts can be region-restricted. Five non-Telewebion samples returned 200 and an HLS MIME type. The bilingual Iran Press candidate was excluded due to uncertainty about its edition. The Mohabat candidate returned 404 and was excluded. No fixture establishes working playback, provider independence or availability on the viewer's network. Test the target box with user-authorized sources.

## Rebuild and test

Run from the project root with an archived copy of that exact M3U export. A changed digest requires reviewing the new file, endpoint rules and license. Default tests require no network.

```sh
python -B tools/build_backups.py /path/to/iran-all-streams.m3u
python -B tools/test_backups.py /path/to/iran-all-streams.m3u
python -B tools/test_backups.py
```

The optional path passed to the tests also verifies byte-for-byte reproduction. Android tests in `BackupSourcesTest` check origin diversity, metadata preservation, bounded counts and stale catalog rejection.
