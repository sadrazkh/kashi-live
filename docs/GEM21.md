# Public backup review for 0.21.0

## Iran Press

The [IPTV Iran directory](https://github.com/shayanline/iptv-iran/blob/main/playlists/fa/iran.m3u) lists the [Iran Press master playlist](https://ip2stream.iranpress.com/hls/ip2.m3u8) under `IranPress.ir` with quality `SD` and languages `fas;eng`. The catalog's existing entry uses `live.presstv.ir` and `fas`. The additional address uses the broadcaster's own domain.

On December 29, 2026, all three relative playlists on the same host returned HTTP 200. The [sequence checker](../tools/check_alternates10.py) found these media sequence numbers in two samples.

| Playlist | 11:15:36 UTC | 11:15:50 UTC |
| --- | ---: | ---: |
| ip2_high.m3u8 | 1675133 | 1675134 |
| ip2_mid.m3u8 | 1671147 | 1671148 |
| ip2_low.m3u8 | 1665996 | 1665997 |

The check requested only playlist metadata. No keys, media segments or special headers were needed. The station match relies on directory labels. These results cannot establish the spoken language, matching programmes, provider independence or playback on a device. A separate address listed by Free-TV on `live1.presstv.ir` failed DNS resolution twice on this network.

## GEM

At 11:24 UTC on 29 December 2026 the separate [primary playlist check](../tools/gem12.py) found advancing sequence numbers for all 13 existing services on the same provider. No media segments were fetched. The [directory watch](../tools/gemwatch14.py) only inspects metadata.

| Existing service | First | Second |
| --- | ---: | ---: |
| GEMFit.tr | 9881 | 9885 |
| GEMFood.tr | 238068 | 238071 |
| GEMFood2.tr | 260890 | 260894 |
| GEMFilm.tr | 78106 | 78110 |
| GEMClassic.tr | 9897 | 9901 |
| GEMComedy.tr | 70382 | 70386 |
| GEMBollywood.tr | 260887 | 260891 |
| GEMEntertainment.tr | 260891 | 260894 |
| GEMLife.tr | 44934 | 44938 |
| GEMNature.tr | 260891 | 260895 |
| GEMPixel.tr | 9902 | 9906 |
| GEMKids.tr | 9896 | 9900 |
| GEMJunior.tr | 260888 | 260892 |

On December 29, 14 of 15 directories contained EXTINF records. The [IPTV-org GEM list](https://github.com/iptv-org/iptv/blob/master/streams/tr_gem.m3u) had none. Only the previously reviewed Pixel host appeared in the filtered results, twice across two lists. No independent Fit, Food or Food 2 source qualified.

The [watcher](../tools/gemwatch14.py) now includes [MyIPTV Iran](https://github.com/mehrdad-dd/myiptv/blob/main/core.m3u) and [IPTV for Iran](https://github.com/hodhodfarsi/iptv-for-iran/blob/main/ir2.m3u). Both listed Fit and Food through Workers with query parameters. The second repeated the [previous Pixel lead](GEM20.md) at line 133. A separate [archived list](https://github.com/lashkari20/iptv) used plain HTTP for Fit and Food. No candidate GEM address was requested.

A separate check of the public [Fit](https://www.gemgroup.tv/en/channel-details/gem-fit) and [Food](https://www.gemgroup.tv/en/channel-details/gem-food) HTML found no direct HLS URLs. Their shared [live navigation target](https://www.gemgroup.tv/en/live/gem/gemtv) returned HTTP 404 during the check. This observation is limited to this environment and time.

Run `python -B tools/test_watch14.py` offline or `python -B tools/gemwatch14.py` to read the public directories. Pages without EXTINF records now count as unavailable, so an empty response no longer looks like a successful search.
