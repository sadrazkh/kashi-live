# Persian TV review for 0.30.0

The [playlist checker](../tools/manifest24.py) sampled six public HTTPS addresses in two rounds with a 20-second pause. The [selection](../tools/farsi30.json) contains one new station. The review compared station names and addresses against the catalog, backups and pinned blocklist.

## Nima TV 24

The [broadcaster](https://nimatv.com/about-us/) identifies Nima TV 24 as a Persian-language television service. [FATV](https://fatv.live/fa/watch/nima-tv-1de56w) lists its player separately from Iran Nama. The directory supplied the address on nimatv.loclx.io. This third-party host may change and its affiliation with the station is unconfirmed.

The media sequence advanced from 375368 to 375374. Media playback and audio language remain unverified.

## Exclusions

The [Ayas broadcaster feed](https://t.me/s/ayaskLive?before=2846) published five routes on stream.ayas.ir and cdn.ayas.ir. All five returned HTTP 404 in the first round. Three repeated that result and two timed out in the second round.

Three Telewebion leads (nama, iraneman and jam) redirected. They supplied no verified direct playlists in this review. The blocklist excludes Telewebion Sport 2 and 3. Neither was added.

The API 34 emulator played this third-party path at 1920×1080 for 30 seconds after the first picture. It rendered 813 additional frames without rebuffering. This is a playback sample on one network.

## Additional directory checks

The [Parsa TV directory](https://www.parsatv.com/) lists T2 America, T2 International and T2 Movies separately. Each public origin on ca-rt.onetv.app returned HTTP 403 in both rounds. No intermediary player was used. The checker rejected the listed [Didgah TV](https://www.parsatv.com/name=Didgah-TV) and [Iran TV Israel](https://www.parsatv.com/name=Iran-TV-Israel) addresses before fetching them because they use ports 1936 and 3730 respectively. The catalog requires HTTPS on port 443.

The [Irani Live FX Cartoon listing](https://www.irani.live/live/fxcartoon/) uses the existing FX2 address. FX Movies also matched an existing backup. Parsa TV's Cinex and Iran Comedy listings reuse the Grand Cinema and Iran Nama addresses. No additional channels were counted for these labels.

The [Khabarbin TV listing](https://www.parsatv.com/name=Khabarbin-TV) timed out in both rounds and again in a second pair of checks. WiseHumanTv from the [Persian playlist](https://github.com/shayanline/iptv-iran/blob/main/playlists/fa/iran.m3u) returned HTTP 404 twice.
