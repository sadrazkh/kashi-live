# Sports and National Geographic review for 0.28.0

On 30 December 2026 the [supplement](../tools/sport28.json) added three alternate routes to existing US sports stations. None of the three URLs appeared in the previous catalog or backup list. The [sampler](../tools/manifest24.py) read clear HLS metadata in two batches with at least 20 seconds between the observations in each pair.

| Listing | First sequence pair | Repeat pair |
| --- | --- | --- |
| [MTRSPT1](https://github.com/nicolofajette/Canali/blob/main/Italia.m3u#L429) | 672038 → 672042 | 672043 → 672048 |
| [beIN SPORTS XTRA en Español](https://github.com/bugsfreeweb/LiveTVCollector/blob/main/LiveTV/Brazil/LiveTV.m3u#L36) | 10394112 → 10394117 | 10394118 → 10394123 |
| [Fite](https://iptv-org.github.io/api/streams.json) | 5 → 10 | 11 → 15 |

The Amagi paths identify MTRSPT1 on SportsTribal and beIN XTRA ESP on Local Now. The latter directory uses a generic beIN XTRA label. The Spanish edition was inferred from the provider hostname. The KlowdTV path identifies Fite 24/7. No media, keys or credentials were used. Sequence changes alone cannot establish content, language, actual playback, regional availability, long-term reliability or redistribution rights.

## National Geographic

The US ABC listings for [East](https://abc.com/watch-live/0826a9a3-3384-4bb5-8841-91f01cb0e3a7), [West](https://abc.com/watch-live/91456580-f32f-417c-8e1a-9f82640832a7), [Wild](https://abc.com/watch-live/239b9590-583f-4955-a499-22e9eefff9cf) and [Investigates](https://abc.com/watch-live/8c872c59-614f-47d0-b6e3-6a70a3d287eb) each published distinct Uplynk addresses. All returned HTTP 404 on this network in four HLS observations and a DASH check. A temporary QA hostname in Wild metadata was excluded.

The [Arabic broadcaster](https://www.natgeotv.com/ae) links to ADtv. The [separately listed STARZPLAY address](https://www.mobasher24.com/live/national-geographic-abudhabi-channel/) returned HTTP 403 four times. The [Persian public archive](https://t.me/s/OfficialNatGeoFarsi) still ends on 30 December 2019. No public Persian or Wild Persian relaunch was verified. No National Geographic stream was added.
