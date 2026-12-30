# GEM review for 0.26.0

On 30 December 2026 all 13 reviewed primary playlists advanced across two observations with a 15-second pause. Fit moved from 23890 to 23894, Food from 250799 to 250802 and Food 2 from 274901 to 274905. The review fetched metadata only. The original directory scan found no additional working routes. A separate JSON review below supplied 14.

## Second network and new stations

The [FaTv JSON listing](https://github.com/DarkNamaTv/FaTv/blob/HEAD/data/channels.json) included public non-VIP entries on Adabmedia. Two rounds of standard HLS requests without credentials, cookies, Referer or Origin returned increasing media sequence numbers for all 14 selected paths on cp12. The cp13 mirrors had similar counters and are excluded. Only the original 13 stations had an existing primary on abntv.live. Five additions have one provider each. Distinct domains do not establish independent infrastructure. The listing is third-party and does not establish authorization for redistribution or global availability. Station identity relies on directory labels and the catalog. Numbered path names alone cannot confirm the broadcast.

| Station | Role | First | Second |
| --- | --- | ---: | ---: |
| Series | New | 54919 | 54926 |
| TV | New | 37479 | 37485 |
| Drama | New | 37485 | 37493 |
| Rubix | New | 1664 | 1668 |
| River | New | 1624 | 1630 |
| Fit | Backup | 37531 | 37538 |
| Food | Backup | 37486 | 37492 |
| Food 2 | Backup | 28734 | 28741 |
| Bollywood | Backup | 37501 | 37507 |
| Classic | Backup | 1104 | 1108 |
| Kids | Backup | 2046 | 2054 |
| Junior | Backup | 36094 | 36100 |
| Comedy | Backup | 33199 | 33205 |
| Entertainment | Backup | 37508 | 37514 |

Film, Life, Nature and Pixel still lack a second provider. The two failed paths live3 and dramap returned HTTP 404 twice.

## Directory findings

The [directory watcher](../tools/gemwatch14.py) now accepts SD feed IDs and Persian names for additional services. GEM TV requires an explicit GEMTV.tr identifier because another station shares the name. Paths may contain encoded spaces. A recognizable conflicting edition in a path vetoes a match. The report groups duplicate station and hostname pairs, prioritizes Fit, Food and Food 2, and leaves candidate URLs unopened.

The 63 baseline directories yielded 23 distinct station and hostname pairs across three hosts. The previously reported CloudFront and Tamashaland Pixel hosts did not resolve on this network. [Shahram Iranian IPTV](https://github.com/shahram7/iranianiptv/blob/HEAD/playlist.m3u) and [Titan IPTV](https://github.com/wireguardvpn20/IPTV-Iran-/blob/HEAD/titaniptv.m3u8) shared a newly detected GEM TV Plus path on gg.hls2.xyz. Their Series listing pointed to Series Plus. In separate manual checks both paths returned HTTP 404 twice.

## Additional sources

The [publisher's live page](https://www.gemgroup.tv/en/live/gem/gemtv) returned HTTP 404. Of 14 pages linked by [LiveFarsi](https://www.livefarsi.com/live-tv/category/gem-channels.html), twelve used relays including Food. The USA page pointed to River Plus and returned HTTP 403 on both direct playlist checks. Sport is excluded in the pinned directory.

The [DarkNama list](https://github.com/DarkNamaTv/FaTv/blob/HEAD/data/channels.json) contained additional GEM paths. Five GEM hosts under ardanmi.com and tamashaland.com failed DNS resolution here. The bitaneshan.com host resolved but the Food and Bollywood entries specified third-party Origin and Referer headers. Those opaque URLs were neither requested nor added.
