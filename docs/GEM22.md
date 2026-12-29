# GEM checks for 0.22.0

## Public directories

On 29 December 2026 at 12:03 UTC the [directory watcher](../tools/gemwatch14.py) read 32 public lists. Of those, 31 had EXTINF records. The [IPTV-org GEM file](https://github.com/iptv-org/iptv/blob/master/streams/tr_gem.m3u) was empty of records. Lists can share upstream providers. The watcher found five distinct pairs of reviewed station IDs and hostnames. None covered Fit, Food or Food 2.

- The [Iran GEM playlist](https://raw.githubusercontent.com/shahabfarshidi-cell/iran-gem-iptv/HEAD/iran.txt) listed Film, Bollywood, Kids and Junior at lines 413, 419, 421 and 423 on d2e40kvaojifd6.cloudfront.net. Two separate DNS checks failed on this network. No playlist was retrieved from that host.
- [Reza Farsi](https://raw.githubusercontent.com/Reza389177/reza-iptv/HEAD/farsi-movies-music.m3u) repeated the [earlier Pixel lead](GEM19.md) at line 37, also seen in two previously tracked directories. The opaque path was left unrequested. Source stability and independence remain unknown.

The [scheduled GitHub job](../.github/workflows/persian-guide.yml) now checks 17 additional Iranian and regional directories. The watcher runs four workers with a seven-second socket timeout per fetch and the existing 768 KiB transfer and decompression limits. It refuses redirects, skips HLS manifests and reports only station IDs, hostnames and line numbers for candidates. Prefixes including flag icons and bracketed regional tags are recognized. Conflicting station editions remain excluded. The Android client receives no directory crawl or automatic candidate URLs.

## Reviewed primary playlists

The [playlist check](../tools/gem12.py) completed at 11:59:55 UTC on 29 December. Each of the 13 existing addresses on ib.abntv.live showed a higher HLS media sequence number in a second round after a 15-second pause. No media segments were requested. These observations cannot verify content identity, regional availability, decoding, continuous playback or backup behavior.

| Station | First | Second |
| --- | ---: | ---: |
| GEMFit.tr | 10303 | 10307 |
| GEMFood.tr | 238445 | 238449 |
| GEMFood2.tr | 261312 | 261316 |
| GEMFilm.tr | 78528 | 78532 |
| GEMClassic.tr | 10319 | 10323 |
| GEMComedy.tr | 70769 | 70773 |
| GEMBollywood.tr | 261309 | 261313 |
| GEMEntertainment.tr | 261312 | 261317 |
| GEMLife.tr | 45355 | 45360 |
| GEMNature.tr | 261312 | 261317 |
| GEMPixel.tr | 10324 | 10329 |
| GEMKids.tr | 10318 | 10323 |
| GEMJunior.tr | 261310 | 261315 |
