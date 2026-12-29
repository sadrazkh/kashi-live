# GEM review for 0.23

On 29 December 2026 at 12:26 UTC all 13 existing GEM primary playlists advanced in the two-sample manifest test. Fit advanced from 10620 to 10624, Food from 238733 to 238737, Food 2 from 261629 to 261633. No media segments were fetched.

The [directory watcher](../tools/gemwatch14.py) adds 22 inputs for a total of 54. These include regional and category extracts, which can share data. Six concurrent workers use the existing timeout and transfer bounds. Reports include at most 64 station and host pairs per list. The [GEM Online directory](https://github.com/iptv-restream/mxtv/blob/main/countries/GEM%20ONLINE.txt) uses two-column records. Its line numbers refer to normalized EXTINF data.

Fit and Food have alternate listings on d2e40kvaojifd6.cloudfront.net. DNS failed here again, as in the [0.22 review](GEM22.md). No request was made to the candidate streams. [Bloodhound](https://gist.github.com/Bloodhoundl/f06faf7ebfb6b23c88219005b06be97f) repeated the Pixel lead. Its Fit and Food entries and the [Afshinkobi](https://github.com/afshinkobi/iptv/blob/main/playlist%204.m3u) Fit entry were unsuitable relay sources. No independent GEM route was confirmed.
