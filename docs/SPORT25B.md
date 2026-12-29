# Additional sports checks for 0.25.0

## Two Mexican sports listings

The [ListaIPTV playlist](https://github.com/Edgar-Reyna/ListaIPTV/blob/main/FULLTV.M3U) and [Mexico directory](https://github.com/bugsfreeweb/LiveTVCollector/blob/main/LiveTV/Mexico/LiveTV.m3u) both label these two public HTTPS playlists. Those lists could share an upstream source. AyM Sports also matches the pinned directory ID, country, language and sports category. Futbol Network uses a new local ID with the Mexican listing as the basis for the territory and Spanish language labels.

The [reviewed rows](../tools/sport25.json) were compared against the current APK, daily additions, packs, backup URLs and the directory's closed and excluded IDs. HLS checks used [the bounded sampler](../tools/manifest24.py) twice with a pause of 20 seconds between batches on 29 December 2026.

| Listing | Host | First sequence | Second sequence |
| --- | --- | ---: | ---: |
| Futbol Network | 59d39900ebfb8.streamlock.net | 528883 | 528892 |
| AyM Sports | aym-as.otteravision.com | 87443 | 87448 |

These checks establish playlist progression on this network. No video or audio was sampled. Actual programming, programme overlap, audio language, geographic limits, long-term reliability and redistribution permissions remain unverified.

## Other sources

All 18 previously identified Free-TV sports leads were tested in two rounds. The group included DeporTV, Racing.com, D13, three ERT Sports playlists, Radio Roma, four Alkass channels, Match, Abu Dhabi Sports 2, three Dubai Sports channels and two Dubai Racing channels. None returned a supported advancing manifest in both rounds. Outcomes included redirects, TLS validation failures, name resolution failures, HTTP errors and unsupported addresses.

A separate check of 18 public sports playlist candidates from additional directories produced the two additions above and two Spanish beIN Sports XTRA entries. One XTRA URL was a variant on the bundled host and the second shared the same CDN family. Neither was counted as a new service.
