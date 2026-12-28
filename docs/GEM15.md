# GEM public source review for 0.15

On December 28, 2026 at approximately 21:04 UTC, all 13 reviewed primary playlists advanced between two samples. They still share ib.abntv.live. No independent public alternative passed. The audit read playlist metadata only. Playback, station identity, media decoding and failover on a device remain untested.

## Additional leads

- The [official Nature page](https://www.gemgroup.tv/en/channel-details/gem-nature) and [official Pixel page](https://www.gemgroup.tv/en/channel-details/gem-pixel) provided no direct HLS playlist in the retrieved HTML. Their shared [live link](https://www.gemgroup.tv/en/live/gem/gemtv) returned HTTP 404 from the review network.
- The current [TVizle Fit listing](https://tvizle.tr/en/watch/gem-fit) directed viewers to the broadcaster. Its live HTML differed from the search result and contained no direct HLS address.
- The [TVAtlas Nature listing](https://tvatlas.app/channel/GEMNature.tr), [IPTV-org Pro Fit listing](https://iptv-org.pro/channels/tr/gemfit/) and [GEM social directory](https://many.link/gemgroup) returned HTTP 403. No attempt was made to bypass restrictions. These responses do not establish availability in another region.
- All five inputs to the [directory watch](../tools/gemwatch14.py) were accessible and returned zero candidate matches under its current rules. This is a bounded sample. No new source was promoted or added to the catalog.

## Schedules

The [broadcaster feed](https://t.me/s/gemtvhub) remains useful for dated cards. The [older 1404 listing](https://najvafact.com/21514/gem-tv-schedule/) cannot establish a current broadcast time. Short social livestream notices do not establish a linear schedule or an alternate full-time stream. No additional dated multi-station provider was confirmed here.

Repeat the two checks separately with `python -B tools/gemwatch14.py` and `python -B tools/gem12.py --check-live`. Keep any future candidate out of the app until the broadcaster permits use, station and edition match, the upstream is independent and playback survives a controlled primary outage.

## Automatic readings

The publisher now checks the reviewed Bollywood first page and Pixel daytime and evening pages alongside Food, Food 2 and Nature. Only matching dates and reviewed grid pixels qualify. Pixel can use the evening boundary for its last daytime interval only when both pages refer to the same week. Missing or changed cards are skipped. These listings do not provide stream redundancy.
