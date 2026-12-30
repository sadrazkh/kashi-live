# GEM network review for 0.27.0

On 30 December 2026 the [GEM Group directory](https://www.gemgroup.tv/en/channels) listed TV, Series, Drama, Rubix and River separately from their Plus editions. The directory and the [Series](https://www.gemgroup.tv/en/channel-details/gem-series) and [Rubix](https://www.gemgroup.tv/en/channel-details/gem-rubix) pages exposed no direct HLS addresses in the HTML retrieved here.

The [FaTv public directory](https://github.com/DarkNamaTv/FaTv/blob/HEAD/data/channels.json) returned its 10 December snapshot. Each of the five selected addresses is explicitly listed in the same station record as its existing route with the non-VIP flag. Requests used HTTPS without custom credentials, cookies, Origin or Referer. This is a third-party listing. Its labels do not establish authorization for redistribution, verify the picture or guarantee regional availability.

## Alternate paths

The [catalog supplement](../tools/gem27.json) adds five secondary addresses on cp13.adabmedia.com. Their cp12 counterparts remain first in the bundled order. Both hosts use the same provider and appear to mirror the same upstream. An outage at the upstream could affect both. No new distinct station or independent provider is counted here.

| Station ID | Playlist path identifier | cp12 sequence | cp13 sequence |
| --- | --- | --- | --- |
| GEMSeries.tr | live1 | 55364 to 55372 | 55364 to 55372 |
| GEMTV.tr | live4 | 37924 to 37932 | 37924 to 37932 |
| GEMDrama.tr | drama | 37931 to 37938 | 37931 to 37939 |
| GEMRubix.tr | RUB | 2092 to 2099 | 2092 to 2100 |
| GEMRiver.tr | RIV | 2053 to 2061 | 2053 to 2061 |

All 28 listed playlists across the 14 Adabmedia station pairs advanced during two metadata checks separated by a 20-second pause between rounds. A separate HEAD request for a listed recent media object received HTTP 200 for each playlist. No media payload was retrieved in these checks.

## GEM Food 2

The previous preview failed an on-device playback test on cp12. In this review cp12 and cp13 returned the same HLS version 3 playlist prefix at sequence 29270. A recent object on each returned HTTP 200, video/mp2t and 1,517,348 bytes in response headers. The later samples advanced from 29280 to 29289 on cp12 and 29280 to 29290 on cp13. Neither a playlist outage nor a missing segment was reproducible in that sample. These checks cannot diagnose decoding, player startup, transient timeouts or continuous playback. A hostname change alone is insufficient evidence of a fix.

## Remaining gaps

The public GEM Pixel address on northtelecom.b-cdn.net returned HTTP 403 twice. [TV Garden Turkey](https://github.com/DrogeAppel/m3u_converter/blob/main/tv_garden_tr.m3u) listed an opaque relay for Pixel. [GEM Online](https://github.com/iptv-restream/mxtv/blob/main/countries/GEM%20ONLINE.txt) repeated the single CloudFront host from the previous review. The [IPTV-org GEM list](https://github.com/iptv-org/iptv/blob/master/streams/tr_gem.m3u) returned no stations. No additional verified direct feed for Film, Life, Nature or Pixel emerged. Opaque relays and URLs with session parameters were excluded.
