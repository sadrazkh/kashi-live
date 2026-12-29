# Sports route review for 0.24

On 29 December 2026, two [public directory](https://iptv-org.github.io/api/streams.json) entries with no channel ID matched existing US sports stations by exact title. The directory lists both as 1080p. Each station previously had one route. The [two additions](../tools/sports24.json) preserve the original routes and station IDs. Those two routes add no stations. The same file also contains an independent [Telewebion Sport 1 addition](DISCOVERY24.md).

| Existing station | Previous host | New host | HLS sequence at 14:18:50 UTC | At 14:19:11 UTC |
|---|---|---|---:|---:|
| Shooting Sports Life | a-cdn.klowdtv.com | linear-1312.frequency.stream | 514256 | 514259 |
| MSG SportsZone | d2a31kzot4f8t3.cloudfront.net | 37ed58e7.wurl.com | 305233 | 305237 |

Only HTTPS manifests were read, following at most one same-host variant with no redirects, cookies or browser-specific headers. These checks do not establish programme identity, resolution, independent upstream infrastructure, regional availability or decoded playback. A further advancing listing for L'Equipe has a browser-specific header in the directory and was kept out of this batch.

## Other candidate checks

- Four unassigned routes for Sportoutdoor.tv, MotorRacing and WBTV HBO Boxing failed validation in both rounds, starting at 14:15:36 and 14:15:58 UTC.
- Five Turkish candidates from [TRT lists](https://github.com/m3uturkiye/trt_kanallari_m3u/blob/main/trt_kanallari.m3u), [iptvTR](https://github.com/Lunedor/iptvTR/blob/main/index.m3u) and [tele](https://github.com/ugur-demirci/tele/blob/master/tr_legal_channels.m3u) failed both rounds at 14:16:32 and 14:16:54 UTC. Ekol Sports stayed at sequence 2944135. TRT Spor Yildiz and Sports TV had DNS, HTTP or certificate failures.
- A further 28 public playlist candidates including Abu Dhabi Sports, Dubai Sports, Dubai Racing and European motorsport feeds failed DNS, TLS or HTTP checks at 14:17:49 and 14:18:13 UTC. Sources include [Free-TV UAE](https://github.com/Free-TV/IPTV/blob/master/playlists/playlist_united_arab_emirates.m3u8), [Arabic channels](https://github.com/ahmad-aabunaser/iptv/blob/main/arabic_channels.m3u) and [France](https://github.com/zgeniuscoders/iptv-channels-lists/blob/main/france.m3u). These failures describe one network at the sampled times.
