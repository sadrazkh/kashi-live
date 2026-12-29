# Live 0.25.0 source and playback review

Changes are relative to 0.24.1. This review distinguishes directory results, manifest activity and actual player tests.

The weekly and manual discovery runs now enumerate flat playlist files from the [Free-TV repository](https://github.com/Free-TV/IPTV/tree/master/playlists) using its public contents index. Only matching paths on the exact reviewed origin are eligible. The ordinary twice-daily scan still runs on the 63 previous inputs. Each report lists distinct new and alternate IDs by interest. Conflicts stay out of those counts. No remote list is installed automatically.

The additional scan found 96 non-duplicate inputs, bringing the weekly total to 159. Of those additions, 88 produced eligible metadata. The trial yielded 50 URL leads including 18 absent sports IDs and four sports IDs with potential alternate routes. The one National Geographic ID used the same Abu Dhabi address that failed both DNS checks. See [origins](ORIGINS25.md), [sports](SPORTS25.md) and [Persian](FARSI25.md).

Two [reviewed alternate paths](../tools/routes25.json) from [Persian IPTV](https://github.com/sajjadshiasi/persian-iptv/blob/main/persian-tv.m3u) share Telewebion infrastructure with existing paths. IRIB 3 sequence advanced from 1797831123567104 to 1797831123567115. Varzesh advanced from 1797503841100287 to 1797503841100299.

[Two Mexican sports services](SPORT25B.md) passed metadata checks. The catalog contains 6,759 channels and 9,752 stream rows, including 241 Persian and 287 sports stations. The sport and Persian sets overlap. The optional packs and daily feed add 80 services. See the separate [Persian review](PERSIA25.md) and [GEM and Nat Geo review](PROVIDERS25.md) for unresolved leads. No independent GEM backup, new Persian service or directly playable Nat Geo entry was verified.

The [historical directory](https://github.com/iptv-org/iptv/blob/c52671674a/streams/ir_telewebion.m3u) labels the unnumbered Telewebion Sport with slug twsport. The entry that predates this release has slug sport1. No new Telewebion service is included. Identical programme identity across the two slugs remains unconfirmed. Two further sport listings remain excluded.

## Scheduled checks

The manifest job checks the 13 GEM addresses and four reviewed routes in addition to rotating samples. The local two-round trial advanced on all 17 priority routes. Reports include video sizes and audio and subtitle language codes declared by the master playlist, when available. No measured resolution, playback or uptime follows from those declarations.

A bounded Actions cache stores URL fingerprints and progression flags for four UTC half-day slots. The 24-hour and 48-hour reports distinguish expected observations from actual checks and progressing samples. Repeating a failed slot cannot hide a failure. Empty slots stay unknown after cache eviction or a missed job. No observation automatically changes the released catalog. Two days of production history were not available for this preview.

## Documentary listings

The Actions runner reduces 13 regional XMLTV files to documentary entries in the matching country with exact IDs. It selects an English title if available and allows the regional title in additional regions. The UK broadcaster schedules still require matching personal streams. The local trial retained 1,250 listings on 42 services, including the two UK personal editions, at 23,996 bytes compressed against an empty guide. Same device feed and 500,000-byte compressed limit as before. Network availability, refreshed counts, title language and regional differences may affect the result.
