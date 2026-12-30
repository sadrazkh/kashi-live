# GEM source and playback review for 0.28.0

On 30 December 2026 the GEM Group pages for [Film](https://www.gemgroup.tv/en/channel-details/gem-film), [Life](https://www.gemgroup.tv/en/channel-details/gem-life), [Nature](https://www.gemgroup.tv/en/channel-details/gem-nature) and [Pixel](https://www.gemgroup.tv/en/channel-details/gem-pixel) returned HTML without direct HLS addresses. Their shared [live link](https://www.gemgroup.tv/en/live/gem/gemtv) returned HTTP 404 with and without the www prefix.

The [FATV directory embedded on its Pixel page](https://fatv.live/fa/watch/gem-pixel-187ayp0) listed the existing ib.abntv.live routes for all four. The [myiptv playlist](https://github.com/mehrdad-dd/myiptv/blob/HEAD/core.m3u) repeated query-based relays and an opaque Tamashaland route. These third-party listings do not establish broadcaster authorization. No additional direct feed qualified.

## Adabmedia timing

Starting at approximately 13:18 UTC, each route received 11 playlist requests at six-second intervals over one minute. Each playlist supplied ten segments and one quality. A HEAD request for the second newest segment followed each observation. All 44 HEAD responses returned HTTP 200 and video/mp2t. The bit rates below use Content-Length times eight divided by the corresponding EXTINF duration. They estimate media demand without measuring transfer speed.

| Station | Host | Media sequence | Window in seconds | Age in seconds | Estimated Mbps |
| --- | --- | --- | --- | --- | --- |
| Food 2 | cp12 | 35792 to 35811 | 31.92–32.56 | 0–3 | 3.70–3.92 |
| Food 2 | cp13 | 35793 to 35809 | 31.92–32.64 | 0–6 | 3.68–3.92 |
| Kids | cp12 | 8980 to 8998 | 32.12–33.04 | 0–2 | 3.32–4.10 |
| Kids | cp13 | 8979 to 8998 | 32.12–33.04 | 0–3 | 3.68–4.08 |

All playlists declared `Cache-Control: max-age=2, must-revalidate`. Food 2 on cp13 reported an Age of five or six seconds on ten of eleven polls. Its sequence trailed cp12 by up to two segments. Each Food 2 host repeated a sequence once across successive polls, at different times. Kids advanced on every poll.

The observed windows contained no sequence gaps or conflicting entries. Both hosts gave identical filenames and durations for all overlapping sequence numbers, 26 for Food 2 and 28 for Kids. Food 2 segment durations ranged from 3.00 to 3.40 seconds and Kids from 3.00 to 3.44 seconds. Neither playlist advertised discontinuities.

The older Food 2 snapshots on cp13 could leave less buffer near the live edge. This sample gives no reason to prefer cp13 for freshness. Metadata alone cannot identify the cause of playback stalls, verify decoding or establish sustained throughput. No media payload was retrieved during this review.
