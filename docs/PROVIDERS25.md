# Second provider review for 0.25.0

On 29 December 2026 two public listings offered additional routes for NationalGeographicAbuDhabi.ae. The pinned directory lists that active service in Arabic. It was absent from the blocklist and local catalog. Neither candidate demonstrated a live playlist. No video segments, keys or credentials were used.

| Listing | Candidate host | First metadata request | Second request after at least 20 seconds |
|---|---|---|---|
| [Mobasher24](https://www.mobasher24.com/live/national-geographic-abudhabi-channel/) | admn-live-cdn-lb.starzplayarabia.com | HTTP 403 | HTTP 403 |
| [IranFilmPlus documentary list](https://github.com/IranFilmPlus/tv/blob/main/Doc.m3u) | admdn2ta.cdn.mangomolo.com | DNS failure | DNS failure |

[Abu Dhabi Media Network](https://www.admn.ae/en/Article/4619110/under-a-strategic-partnership-with-abu-dhabi-media-adtv-cont) announced the move to STARZPLAY. Availability on that platform does not establish permission for a third-party player. The [US channel page](https://www.nationalgeographic.com/tv/watch-live) and the [previous UK and Farsi review](NATGEO24.md) provided no confirmed public English or Persian linear HLS alternative. An Arabic schedule or playlist cannot stand in for those feeds.

The [GEM directory](https://www.gemgroup.tv/en/channels) and the publisher detail pages for GEM, Plus, Mifa, River, Series and Onyx returned HTML. None included a direct HTTPS HLS address. They linked to the [same live page](https://www.gemgroup.tv/en/live/gem/gemtv), which returned HTTP 404. The [older Persian IPTV list](https://danialbehzadi.github.io/plugin.video.persianiptv/Sat.html) used bare IP addresses over HTTP and included a Food label pointing to an Onyx path. No GEM backup met both identity and public playback requirements.

These results describe the review network only. No catalog changes resulted from these checks.
