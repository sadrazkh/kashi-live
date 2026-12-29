# Public provider checks for 0.25.0

On 29 December 2026 the review checked public metadata only. No video segments or keys were requested.

## National Geographic

[Abu Dhabi Media](https://www.admn.ae/en/brand/4197604/national-geographic-abu-dhabi) describes its edition as Arabic and free to air. The review network failed TLS certificate verification when requesting the publisher page. The [Free-TV status report](https://free-tv.github.io/IPTV/) listed a [candidate HLS playlist](https://admdn2.cdn.mangomolo.com/nagtv/smil:nagtv.stream.smil/playlist.m3u8) as unreachable on 28 December. Two local checks at least 15 seconds apart both failed DNS resolution. No audio language or playback was observed. The [US live page](https://www.nationalgeographic.com/tv/watch-live) returned HTTP 403 on this network. The [previous UK schedule and Persian broadcast findings](NATGEO24.md) remain separate from streaming access.

## GEM

Three additional broadcaster pages, [Mifa](https://gemgroup.tv/mifa/), [GEM 1](https://gemgroup.tv/gem-1/) and [page 324](https://www.gemgroup.tv/?page_id=324), returned HTTP 200. None exposed a literal HLS address in the returned HTML. No independent public GEM backup or additional Nat Geo stream was verified. These checks describe one network and do not establish global availability.
