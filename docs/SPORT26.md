# Sports and documentary review for Live 0.26.0

The [supplement](../tools/sport26.json) contains four sports stations and one documentary listing. The five IDs were absent from the 0.25.0 catalog, daily supplement and optional packs. Their URLs passed the catalog checks and did not match existing streams or backups. All five IDs appear in the pinned channel directory. The current and pinned exclusion lists, closed channels and adult flags were checked.

## HLS observations

On 30 December 2026 the [bounded sampler](../tools/manifest24.py) checked direct HTTPS manifests twice, waited at least 20 seconds between requests for each URL and repeated the exercise in a second batch. Each pair below shows initial and final media sequence numbers. Advertised sizes come from the master playlist.

| Directory entry | First pair | Repeat pair | Largest advertised size |
| --- | --- | --- | --- |
| [A Sports](https://github.com/iptv-org/iptv/blob/master/streams/pk.m3u#L174) | 216882 → 216900 | 217014 → 217027 | 1280×720 |
| [PTV Sports](https://github.com/iptv-org/iptv/blob/master/streams/pk.m3u#L176) | 216801 → 216819 | 216934 → 216947 | 1280×720 |
| [Ten Sports Pakistan](https://github.com/iptv-org/iptv/blob/master/streams/pk.m3u#L180) | 216950 → 216966 | 217014 → 217027 | 1280×720 |
| [ge Fast](https://github.com/iptv-org/iptv/blob/master/streams/br.m3u#L184) | 2050574 → 2050580 | 2050594 → 2050599 | 1920×1080 |
| [ClickTV Chile](https://github.com/THEROCKSSS/sorted-iptv/blob/HEAD/playlists/categories/documentary.m3u#L63) | 441278 → 441283 | 441300 → 441304 | 1280×720 |

The three Pakistan listings use separate channel paths on a shared third-party host. A Sports and Ten Sports shared sequence numbers in the second batch. The source lists distinct services, but the programme content was not compared. The Brazilian directory identifies ge Fast as an alias of [Globo's ge TV](https://ge.globo.com/getv/ao-vivo/ge-tv-assista-ao-canal-com-24-horas-de-esporte.ghtml). [ClickTV Chile](https://clicktvchile.cl/programacion/) has a mixed schedule and retains the directory's documentary classification.

No account, special request headers, redirects, segments or keys were used in these checks. Public responses on this network do not verify regional availability, long-term uptime, actual playback, audio language, coverage of specific matches or redistribution rights.

## National Geographic

The current [stream export](https://iptv-org.github.io/api/streams.json) contained 24 entries with IDs beginning NationalGeo or NatGeo. None passed the existing direct URL and client-header checks. The [additional documentary list](https://github.com/THEROCKSSS/sorted-iptv/blob/HEAD/playlists/categories/documentary.m3u#L217) contained two Turkish listings on saran-live.ercdn.net. Both [National Geographic](https://www.ssportplus.com/canli-tv/nat-geo-canli-izle/) and [Wild](https://www.ssportplus.com/canli-tv/nat-geo-wild-canli-izle/) returned HTTP 401 in both rounds. No credentials were requested.

The [US live page](https://www.nationalgeographic.com/tv/watch-live) and [Persian page](https://www.natgeotv.com/farsi) returned identical regional landing pages on this network. The public [Farsi archive](https://t.me/s/OfficialNatGeoFarsi) still ended on 30 December 2019. The [UK page](https://www.natgeotv.com/uk) contained no literal HLS address. There was no verified new public National Geographic feed. The personal UK schedules remain separate from playback.
