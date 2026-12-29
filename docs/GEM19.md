# GEM stream review for 0.19.0

At approximately 06:36 UTC on December 29, 2026, all 13 reviewed primary HLS playlists on ib.abntv.live advanced over two rounds separated by a 15-second pause. For each, a separate in-memory check read at most the first four MPEG-TS packets (752 bytes) from one unencrypted, same-host segment. Programme map tables advertised H.264 video and AAC audio on all 13 services. No media was saved or decoded. These checks cannot establish station identity, continuous playback, or recovery on a box.

| Playlist | First media sequence | Second media sequence |
| --- | ---: | ---: |
| GEM Fit | 6425 | 6429 |
| GEM Food | 234911 | 234915 |
| GEM Food 2 | 257434 | 257438 |
| GEM Film | 74650 | 74654 |
| GEM Classic | 6441 | 6445 |
| GEM Comedy | 67238 | 67241 |
| GEM Bollywood | 257431 | 257435 |
| GEM Entertainment | 257435 | 257438 |
| GEM Life | 41478 | 41482 |
| GEM Nature | 257435 | 257439 |
| GEM Pixel | 6446 | 6450 |
| GEM Kids | 6440 | 6444 |
| GEM Junior | 257433 | 257436 |

## Discovery

The [directory watcher](../tools/gemwatch14.py) now checks ten public lists. The new inputs are [StarDustyList](https://github.com/stardustbro/StarDustyList), [IPTV-org Turkey](https://iptv-org.github.io/iptv/countries/tr.m3u) and [Free-TV Iran](https://github.com/Free-TV/IPTV/blob/master/playlists/playlist_iran.m3u8). It checks station aliases, named metadata, main-feed IDs, country prefixes and quality tags. It rejects conflicting editions, header-dependent streams and sibling ABN hosts. It reports each possible station and host pair once per list, without requesting the stream or logging paths.

The only new directory lead was GEM Pixel on glserver1.tamashaland.com at line 678 of StarDustyList. The path contained an opaque identifier. No broadcaster authorization, stable access or independent upstream was established. It was not requested or added. The other GEM links seen there used OneTV query parameters. No independent backup qualified.

The [Fit](https://www.gemgroup.tv/en/channel-details/gem-fit) and [Food](https://www.gemgroup.tv/en/channel-details/gem-food) channel pages returned no direct HLS URLs. The [FATV Food page](https://fatv.live/en/watch/gem-food-hvxgi0) repeated the existing ABN host. The public Persianity, Ktime and Sarcheshmeh TV pages returned HTTP 403. These observations apply to the review network only.

Use python -B tools/test_watch14.py for offline fixtures and python -B tools/gemwatch14.py for metadata review. The existing python -B tools/gem12.py --check-live command reads reviewed playlist progress only. The one-off programme map check above is separate. No client dependency, permissions or background polling were introduced.
