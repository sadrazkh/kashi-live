# GEM Food 2 and Kids source review for 0.31.0

Two direct HTTPS checks on 30 December 2026 began at 19:37:13 and 19:37:42 UTC. Both 720p primaries advanced. No new independent progressive source qualified for either station.

## Video headers

Each sample covered a live playlist and up to 6,016 bytes of its second newest segment, held in memory. The probe read the AVC sequence parameter set from MPEG-TS video packets. All six routes returned media playlists without alternative quality levels. Both samples agreed on the coded dimensions and the frame-only flag.

| Station | Host | First sequence | Second sequence | Coded pixels | Frame-only flag |
| --- | --- | ---: | ---: | --- | ---: |
| Food 2 | ib.abntv.live | 284078 | 284084 | 1280 × 720 | 1 |
| Kids | ib.abntv.live | 33081 | 33087 | 1280 × 720 | 1 |
| Food 2 | cp12.adabmedia.com | 4788 | 4796 | 1920 × 1088 | 0 |
| Kids | cp12.adabmedia.com | 15921 | 15929 | 1920 × 1088 | 0 |
| Food 2 | cp13.adabmedia.com | 4789 | 4797 | 1920 × 1088 | 0 |
| Kids | cp13.adabmedia.com | 15920 | 15932 | 1920 × 1088 | 0 |

A zero flag allows field coding. Coded dimensions precede cropping. The cp13 mirror shares the cp12 provider and offers the same format, so it cannot establish independent failover or solve decoder incompatibility. Playlist progress alone does not establish sustained playback.

## Other listings

- The official [Kids](https://www.gemgroup.tv/en/channel-details/gem-kids), [Food](https://www.gemgroup.tv/en/channel-details/gem-food) and [channel directory](https://www.gemgroup.tv/channels) HTML contained no direct HLS or DASH URLs. [FaTv](https://github.com/DarkNamaTv/FaTv/blob/HEAD/data/channels.json) repeated the two Adabmedia hosts.
- [IranTV](https://irantv.eu/watch-tv) and [myiptv](https://github.com/mehrdad-dd/myiptv/blob/main/core.m3u) listed the same OneTV Kids route. The [public Gist](https://gist.github.com/Bloodhoundl/f06faf7ebfb6b23c88219005b06be97f) used a query relay to OneTV. Both plain direct Kids checks returned HTTP 403. The relay was excluded.
- The [GEM Online playlist](https://github.com/iptv-restream/mxtv/blob/main/countries/GEM%20ONLINE.txt) listed Food and Kids. Food is a separate station from Food 2. Its Kids master and the [legacy rendition](https://github.com/Marte2021/ListaCanal/blob/main/Canal.m3u) shared a CloudFront hostname that failed DNS resolution on this network.
- Both [Aparatchii Food 2](https://www.aparatchii.com/farsi-entertainment-tv/gem-food-2) and [Kids](https://www.aparatchii.com/farsi-kids-tv/gem-kids) references returned HTTP 403 twice. The previously listed stream-live.gemonline.tv Kids route timed out in both rounds.

These observations cover one network. No login, custom Origin, Referer or proxy was used to obtain access.

## Early Android 14 checks

On an isolated Goldfish emulator, forcing the installed c2.android.avc.decoder on cp12 yielded no first frame for Food 2. Kids produced just 133 additional frames in 30 seconds, roughly 4.4 fps. Although the earlier counter check accepted that result, it was too slow for TV. This motivated the minimum frame rate check on these paths. The software decoder remains a debug experiment.

Starting playback from the interlaced backup with the normal decoder and keeping the primary available returned to 720p in 11.099 seconds on Food 2 and 7.608 seconds on Kids, measured from the start of each attempt. Both continued for 30 seconds. The Food 2 primary also passed a separate 600-second trial with 14,904 additional frames and one rebuffer. These samples demonstrate primary recovery only. They do not establish independent backup playback during a primary outage.
