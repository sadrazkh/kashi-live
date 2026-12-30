# Sports and nature review for 0.30.0

On 30 December 2026 no new sports or nature station passed both the direct playlist checks and the identity review. The [supplement](../tools/sport30.json) adds one alternate for the existing XtremeOutdoorHistory.us channel.

The [stream directory](https://iptv-org.github.io/api/streams.json) calls the Wurl route History Channel Xtreme Outdoor. Its encoded path label reads Vizio_SkillsAndThrills_HLS, matching the existing Samsung route's aenetworks_skills_thrills_1. The clear playlist sequence advanced from 337568 to 337574. This confirms playlist movement only. The match relies on the directory title and provider paths, without comparing video.

## National Geographic

The [ABC East](https://abc.com/watch-live/0826a9a3-3384-4bb5-8841-91f01cb0e3a7), [West](https://abc.com/watch-live/91456580-f32f-417c-8e1a-9f82640832a7), [Wild](https://abc.com/watch-live/239b9590-583f-4955-a499-22e9eefff9cf) and [Investigates](https://abc.com/watch-live/8c872c59-614f-47d0-b6e3-6a70a3d287eb) pages each advertised an Uplynk playlist. Each returned HTTP 404 twice. The [Abu Dhabi listing](https://database.freetuxtv.net/webStream/9098) failed DNS resolution twice on this network. The [regional site](https://www.natgeotv.com/ae) contained no direct HLS URL in the HTML reviewed. The most recent visible [Farsi archive](https://t.me/s/OfficialNatGeoFarsi) entry was dated 30 December 2019.

All 25 National Geographic titles in the [stream directory](https://iptv-org.github.io/api/streams.json) failed the catalog's URL or client requirements before sampling. The pinned blocklist also excludes the two Canadian National Geographic IDs. These findings apply to the reviewed listings and network only.

## Sports and nature candidates

The [sampler](../tools/manifest24.py) compared clear HTTPS playlist sequences at least 20 seconds apart without fetching media or keys. The [Free-TV Mongolia listings](https://github.com/Free-TV/IPTV/blob/master/playlist.m3u8#L2534) included two moving playlists worth a second check.

| Listing | First pair | Repeat pair | Reason for exclusion |
| --- | --- | --- | --- |
| N Sports | 94646226 → 94646233 | 94646250 → 94646255 | Both the listing ID and SkyGO path say ONTV. The [channel directory](https://iptv-org.github.io/api/channels.json) lists ONTV as general and N Sports separately. |
| Auto TV | 94646227 → 94646233 | 94646249 → 94646255 | The title and path agree, but neither establishes a sports or documentary schedule. |

Rally.TV FAST+ and History Xtreme Outdoor correspond to existing catalog brands. Wildest Wish TV is a [music and lifestyle channel](https://www.roku.com/whats-on/movies/wildest-wish-tv?id=d83d6be7b341627a684370f9b85070a2). The German SPORT BILD TV listing in [Kodinerds](https://github.com/jnk22/kodinerds-iptv/blob/master/iptv/clean/clean_tv.m3u) returned HTTP 401 on the first check. No credentials were supplied.

## National Geographic follow-up

[Abu Dhabi Media Network](https://www.admn.ae/ar/Article/4619110/under-a-strategic-partnership-with-abu-dhabi-media-adtv-cont) lists National Geographic Abu Dhabi among the live channels moving to STARZPLAY. The [Arabic](https://starzplay.com/ar/admn/movies/national-geographic-abu-dhabi/720335400128) and [English](https://starzplay.com/en/admn/movies/national-geographic-abu-dhabi/720335400128) pages identified the same channel under ID 720335400128. Neither page exposed a direct HLS playlist in its HTML. The [ADMN landing page](https://starzplay.com/en/admn) contained HLS links but no matching channel ID or name, so those links were excluded.

The sampled [Pluto TV](https://github.com/BuddyChewChew/pluto/blob/main/pluto_all.m3u), [Plex, Roku and Samsung TV Plus](https://github.com/BuddyChewChew/app-m3u-generator/tree/main/playlists) and [Nexonic](https://nexonic-technologies.github.io/nexonic-iptv/playlists/all.m3u) lists had no matching National Geographic or Nat Geo name. This review covers only the published listings checked. No additional direct playlist qualified for sampling.
