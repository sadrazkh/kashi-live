# Sports and nature review for 0.29.0

On 30 December 2026 the [supplement](../tools/sport29.json) supplied five alternate URLs for existing catalog IDs. Three channels are sports stations. WildEarth and Wild TV retain their existing documentary or outdoor categories. No new channel was confirmed. The five URLs were absent from the previous database and backup list.

The [sampler](../tools/manifest24.py) checked public HTTPS playlists in pairs at least 20 seconds apart. Each pair below gives the media sequence numbers from the same playlist path. No segments, credentials or keys were requested.

| Listing and catalog ID | Provider path evidence | First pair | Repeat pair |
| --- | --- | --- | --- |
| [LacrosseTV.us](https://github.com/afshinkobi/iptv/blob/main/playlist%204.m3u#L425) | CDN77 lists LSN, matching the existing LSN route | 10315 → 10321 | 10335 → 10339 |
| [PFLMMA.us](https://iptv-org.github.io/api/streams.json) | CloudFront names PFL MMA on Samsung US | 319541 → 319548 | 319561 → 319565 |
| [GameFishTV.us](https://iptv-org.github.io/api/streams.json) | CloudFront names Game Fish TV | 525335 → 525340 | — |
| [WildEarth.za](https://github.com/YueChan/Live/blob/main/GNTV.m3u#L88) | Amagi names WildEarth on Plex | 11926358 → 11926362 | 11926368 → 11926372 |
| [WildTV.ca](https://iptv-org.github.io/api/streams.json) | KlowdTV names Wild TV | 22530 → 22536 | 22548 → 22552 |

The directory entries without channel IDs were matched by title and provider path. These checks establish playlist movement only. Content, language, playback, distribution rights and availability in other regions remain unverified. Kuwait Sports and Trace Sports also returned advancing sequences on existing hosts. The reviewed paths appeared to be quality variants of existing streams and were left out. A beIN route contained an apparent session identifier and was excluded.

## National Geographic

The [East](https://abc.com/watch-live/0826a9a3-3384-4bb5-8841-91f01cb0e3a7), [West](https://abc.com/watch-live/91456580-f32f-417c-8e1a-9f82640832a7), [Wild](https://abc.com/watch-live/239b9590-583f-4955-a499-22e9eefff9cf) and [Investigates](https://abc.com/watch-live/8c872c59-614f-47d0-b6e3-6a70a3d287eb) pages published Uplynk HLS links. All four returned HTTP 404 in both observations. Two [regional directory entries](https://github.com/kilirushi/iptv/blob/master/cate/documentary.m3u) on TVkaista and Orange failed with HTTP 403 and TLS errors respectively in both observations.

The [Arabic page](https://www.natgeotv.com/ae) yielded no direct manifest in its static HTML. The [first](https://t.me/ipsatnews/9201) and [second](https://t.me/ipsatnews/9555) Abu Dhabi listings on the Mangomolo hosts admdn2ta and admdn2 failed DNS resolution twice each on this network. The latest dated entry visible on the [Farsi archive](https://t.me/s/OfficialNatGeoFarsi) was 30 December 2019. No direct National Geographic stream met the inclusion criteria.

## Exclusions

The [Irani Live directory](https://www.irani.live/live-channels/) supplied two further Telewebion sports leads. The 480p, 720p and 1080p manifests advanced. The project's pinned blocklist excludes both numbered stations under [issue 6973](https://github.com/iptv-org/iptv/issues/6973). Neither station was added. No new Telewebion sports path ships in this version.
