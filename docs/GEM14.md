# GEM and satellite source review for 0.14

On 28 December 2026 UTC, the 13 primary GEM playlists on ib.abntv.live advanced by three to five sequence numbers across two rounds separated by a 15-second pause. GEM Fit advanced from 33792 to 33797. GEM Food advanced from 227740 to 227744. No independent public backup passed this review. These are text playlist observations only. No segments were fetched. Sustained playback and station identity on a device remain untested.

## Other directories checked

- The [Shayanline all-streams list](https://raw.githubusercontent.com/shayanline/iptv-iran/main/playlists/iran-all-streams.m3u) generated at 13:02 UTC had no GEM match. The [IPTV-org Persian list](https://iptv-org.github.io/iptv/languages/fas.m3u), [Open TV Atlas](https://iman-py.github.io/open-tv-atlas/playlists/fas/all.m3u) and [Persiana TV EPG playlist](https://raw.githubusercontent.com/Samhouston010/persiana-tv-epg/main/final.m3u) also returned no GEM matches.
- The [Freepy list](https://www.freepy.cc/thread-9-1-1.html) listed plain HTTP addresses on a numeric host for Fit and Food. The [older satellite directory](https://danialbehzadi.github.io/plugin.video.persianiptv/Sat.html) provided no eligible HTTPS HLS endpoint. The [2019 Middle East list](https://ipradyotvdelisi.blogspot.com/2019/02/free-tv-middle-east.html) repeats the archived CloudFront lead covered in the [previous review](GEM11.md).

## Additional Persian candidates

Shayanline listed two distinct Persian-labelled services that passed the URL checks, local blocklist comparison and the same playlist progress test. Nahade Azadi progressed from 595223 to 595226. Sun Music progressed from 551650 to 551654. These observations do not establish distribution rights.

Royal TV, IranWire, Persiana Music and Persiana Rap reused catalog addresses under other IDs. The selected Imam Hussein 6 URL failed the playlist check. Several Telewebion responses exceeded the 128 KiB follow-up check. Their progress was inconclusive. Telewebion Sport 2 and 3 appear in the pinned blocklist. Keep those services excluded.

## Ongoing checks

The [watch](../tools/gemwatch14.py) compares five fixed public M3U directories with the reviewed GEM inventory during each publisher run. It reports the directory, station, possible host and line number for review. Candidate locations are never opened or automatically approved. A different hostname alone does not verify provider independence or programme identity. The initial run found zero candidates across all five directories.

Before promoting a source, verify the edition, rights, stable URL, public HTTPS origin and actual playback. The additive feed still accepts only existing approved path patterns. A new origin outside those patterns needs an app update. Viewer-approved local alternatives stay private. No GEM service has a second verified public stream in this release.
