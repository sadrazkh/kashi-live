# GEM source review for 0.29.0

On 30 December 2026 both GEM Food 2 and GEM Kids had an active progressive primary. No additional progressive source qualified.

## Video headers

Two rounds of HTTPS requests were separated by a 16-second pause. Each sample examined the playlist and the first 6,016 bytes of its second newest segment. All samples contained an H.264 High profile sequence parameter set. The coded dimensions and frame_mbs_only_flag agreed across both observations for each route.

| Station | Host | Media sequence | Coded size | Frame-only flag |
| --- | --- | --- | --- | --- |
| Food 2 | ib.abntv.live | 281167 to 281170 | 1280 × 720 | 1 |
| Kids | ib.abntv.live | 30169 to 30173 | 1280 × 720 | 1 |
| Food 2 | cp12.adabmedia.com | 297 to 303 | 1920 × 1088 | 0 |
| Food 2 | cp13.adabmedia.com | 297 to 303 | 1920 × 1088 | 0 |
| Kids | cp12.adabmedia.com | 11469 to 11473 | 1920 × 1088 | 0 |
| Kids | cp13.adabmedia.com | 11467 to 11476 | 1920 × 1088 | 0 |

The primary headers specify progressive frames. The backups permit interlaced coding. A zero flag alone cannot establish field order or prove that every picture is interlaced. The table reports macroblock dimensions before display cropping, consistent with the [previous 1080-line observations](STATUS28.md). Header checks cannot establish sustained playback or decoder compatibility.

## Other listings

The broadcaster's [Kids](https://www.gemgroup.tv/en/channel-details/gem-kids) and [Food](https://www.gemgroup.tv/en/channel-details/gem-food) pages returned HTML without direct HLS links. The [FaTv snapshot](https://github.com/DarkNamaTv/FaTv/blob/HEAD/data/channels.json) still dated from 10 December. No new clear, directly attributable HTTPS route qualified from that listing. Opaque identifiers, query relays and raw IP addresses were excluded.

The Aparatchii listings for [Food 2](https://www.aparatchii.com/farsi-entertainment-tv/gem-food-2) and [Kids](https://www.aparatchii.com/farsi-kids-tv/gem-kids) referenced gg.hls2.xyz. Both playlist requests returned HTTP 403. A separate OneTV Kids link returned 403 and an [older CloudFront Kids link](https://github.com/Marte2021/ListaCanal/blob/main/Canal.m3u) failed DNS resolution. The stream-live.gemonline.tv links checked from a [public listing](https://t.me/ipsatnews/9088) timed out during TLS negotiation for Kids, Junior, GEM, Series, Rubix, River and Bollywood. No credentials, custom origin or referrer headers were used. These results apply to the test network and do not establish worldwide availability or redistribution rights.

## Android playback

On the dedicated API 34 emulator the primary 720p AVC feeds each passed a continuous 120-second probe using the production player. Counters are sampled approximately twice a second. The maximum gap measures observations of frame progress and includes sampling delay.

| Channel | First picture | Additional frames | Maximum gap | Rebuffers |
| --- | --- | --- | --- | --- |
| Food 2 | 12.030 s | 2,967 | 1.507 s | 0 |
| Kids | 1.527 s | 2,986 | 1.030 s | 0 |

An earlier Food 2 attempt showed buffered data but produced a picture too late for the original deadline. The two affected primary URLs now get up to 12 seconds alone or nine with alternatives. At least 250 ms of buffered media earns one extra six-second window during initial preparation. The shared budget reserves time for an alternate. No buffer size was increased.

On cp12 the goldfish decoder showed only eight additional Food 2 frames and ten Kids frames before the picture stopped progressing. An experimental build prioritizing a software decoder timed out before decoder initialization. It could not establish software compatibility and the forced ordering was removed. The normal build allows fallback on decoder initialization failure and keeps the existing frozen-picture monitor.

The emulator does not qualify for hardware trials. On eligible hardware the player can attempt the alternate after primary failure, with sustained rendering required before promotion. Hardware AVC support at 1920 by 1080 and 25 fps is only a screening signal. It does not establish interlaced support. No physical TV box was available for this review.
