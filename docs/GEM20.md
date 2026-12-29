# GEM backup search after 0.19.0

On 29 December 2026 at approximately 07:07 UTC the [directory watcher](../tools/gemwatch14.py) read all 13 public lists. None yielded a qualifying direct HLS backup for GEM Fit, Food or Food 2. The only distinct station and host pair that reached manual review was the same Pixel lead documented in [the earlier review](GEM19.md). The playback catalog is unchanged.

## Three additional directories

| Directory | Observation |
| --- | --- |
| [Persian Satellite TV](https://github.com/eliasbrandt-dev/persian-satellite-tv) | The GEM Food entry included GLWiZ query parameters. |
| [Persian IPTV](https://github.com/sajjadshiasi/persian-iptv) | The Fit and Food entries pointed to Workers URLs with query parameters. Line 61 listed Pixel on `glserver1.tamashaland.com`. |
| [Deutschland Iran Persisch](https://github.com/chitozso-del/TV-Playlist) | Both Fit and Food used OneTV URLs with query parameters. |

A separate spot check of [IPTV for Iran](https://github.com/hodhodfarsi/iptv-for-iran) repeated the Workers leads and the same Pixel host at line 133. StarDustyList returned zero matches during this run. Public lists can change between checks.

No evidence established permission to use the Pixel address or an independent upstream. The review left all candidate URLs untouched, including their query parameters. It made no requests to candidate hosts and fetched no audio or video. This search cannot establish playback or failover on a device.

## Reproduce the review

Run `python -B tools/test_watch14.py` for the offline fixtures. Run `python -B tools/gemwatch14.py` to read the public directories. The watcher excludes paths containing double slashes to filter out embedded upstream URLs. It keeps line numbers for manual review and counts each station and host pair once across the available directories. The count describes possible leads only. A different hostname can still relay the same source.

## Release check

At 10:43:46 UTC on December 29 the sequence numbers advanced on all 13 reviewed primary playlists. The checks did not request media segments or verify decoding. The [scheduled job](../.github/workflows/persian-guide.yml) now reports each result and retains a seven-day JSON artifact. New checks reject key-bearing playlists, conflicting GEM edition labels and embedded upstream URLs. The watcher recognizes quoted commas in both common attribute styles. No second origin was verified or added.

The [timetable reader](GEM-SCHEDULE20.md) separates single-edition Classic and supplementary Bollywood rows from automatically renewable listings. These reviewed rows remain eligible for delivery only while valid.
