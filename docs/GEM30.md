# GEM source review for 0.30.0

On 30 December 2026 the existing 720p primaries for Food 2 and Kids were still progressive. Neither station gained a verified progressive backup. Six other stations gained candidate mirrors on a second Adabmedia host. The hosts share the same provider and could fail together.

## Header checks

Two rounds of ordinary HTTPS requests were separated by an 18-second pause. Each check read the playlist and up to 6,016 bytes of the second newest segment. The probe extracted AVC data from MPEG-TS packets before reading the sequence parameter set. Both rounds agreed on the coded dimensions before cropping and the value of `frame_mbs_only_flag`. A value of 1 specifies progressive frames. A value of 0 allows fields and does not establish how every picture was encoded.

| Station | Route | First sequence | Second sequence | Coded pixels | Frame-only flag |
| --- | --- | ---: | ---: | --- | ---: |
| Food 2 | ib.abntv.live | 283252 | 283256 | 1280 × 720 | 1 |
| Food 2 | cp12 | 3515 | 3521 | 1920 × 1088 | 0 |
| Food 2 | cp13 | 3515 | 3520 | 1920 × 1088 | 0 |
| Kids | ib.abntv.live | 32254 | 32259 | 1280 × 720 | 1 |
| Kids | cp12 | 14661 | 14670 | 1920 × 1088 | 0 |
| Kids | cp13 | 14661 | 14667 | 1920 × 1088 | 0 |
| Comedy | cp13 | 42426 | 42430 | 1920 × 1088 | 0 |

## Six progressive mirrors

Each of the following pairs on cp12.adabmedia.com and cp13.adabmedia.com returned Baseline AVC at 960 × 544 coded pixels with the frame-only flag set. The [candidate list](../tools/gem30.json) contains only the cp13 URLs. The cp12 routes were already present.

| Station | Path component | cp12 sequence | cp13 sequence |
| --- | --- | --- | --- |
| Bollywood | live2 | 47859 to 47864 | 47858 to 47863 |
| Food | gmfood | 47843 to 47848 | 47842 to 47847 |
| Classic | gmcl | 1818 to 1825 | 1818 to 1825 |
| Junior | gmjun | 2751 to 2757 | 2750 to 2756 |
| Fit | gmfit | 47888 to 47893 | 47888 to 47892 |
| Entertainment | gment | 47864 to 47869 | 47864 to 47869 |

The [FaTv directory](https://github.com/DarkNamaTv/FaTv/blob/HEAD/data/channels.json) dated 10 December listed each pair in the same non-VIP station record. The six URLs were distinct and absent from the previous catalog. None of their IDs appeared on the [IPTV-org blocklist](https://iptv-org.github.io/api/blocklist.json). GEMSport.tr was blocked. The separate live3 and dramap paths returned HTTP 404 twice.

## Other sources

The official [Kids](https://www.gemgroup.tv/en/channel-details/gem-kids), [Food](https://www.gemgroup.tv/en/channel-details/gem-food) and [Pixel](https://www.gemgroup.tv/en/channel-details/gem-pixel) pages exposed no direct HLS URLs in their HTML. [JawalTV](https://jawaltv.com/online/persian/watch/tv/gemkids.php) embedded SalinTV for Kids, which returned 403. A [Kids playlist](https://github.com/THEROCKSSS/sorted-iptv/blob/main/playlists/categories/kids.m3u) required a token in the listed URL and was excluded. A [legacy listing](https://github.com/wukuy/IPTV2021-1/blob/main/IPTV2021) used HTTP for Kids and a CloudFront host that failed DNS resolution for Arabia.

No credentials, cookies, custom Origin or Referer were supplied. These samples establish playlist progress and header format on the test network. They cannot confirm sustained playback, station identity beyond the directory labels, or redistribution rights.

## Android 14 emulator

A five-minute run on the existing primary for Kids rendered 7,486 frames after the first picture and registered no rebuffer. Food 2 produced a picture after 3.17 seconds, then stalled during the test. The longest gap in frame progress was 188.6 seconds. The cause of that interruption is unknown. Review of the recovery budget uncovered a separate issue. With only one eligible source the slow-start allowance could consume the entire reconnect deadline after stable playback. The final code reserves a fresh retry after sustained playback. This change has a deterministic regression test. The five-minute run preceded the change. Do not treat it as evidence that Food 2 is fixed or that these interlaced backups work on a physical box.
