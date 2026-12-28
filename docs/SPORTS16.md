# Sports metadata review for 0.16

The [four candidates](../tools/sports16.json) come from unassigned titles in the pinned [public stream export](https://iptv-org.github.io/api/streams.json). IDs are local, language and country are editorial estimates for those editions. The [RYZ network](https://ryzsportsnetwork.com/) and [SPEED SPORT 1](https://speedsport1.com/) provide sports programming. Public metadata alone cannot establish redistribution permission, exact content or region availability.

On December 28, 2026 UTC two HTTPS manifest samples separated by a 15-second pause showed increasing media sequences for RYZ (3021245 to 3021250), SPEED SPORT 1 (548469 to 548473), MSG SportsZone (295215 to 295219) and Leaderboard Sports News (4071268 to 4071272). Only the first same-host variant was eligible. No redirects were followed or media segments requested. Verify picture, sound, rights and identity separately.

Of 25 existing first-ranked sports entries sampled, 13 advanced (A Spor, ESPN8, Eurovision Sport, F1 Channel, FIFA+, FIFA+ Women, Fubo Sports, GEM Fit, Inter TV, Persiana Fight, Red Bull TV, Sky Racing 1 and beIN SPORTS XTRA). Six returned 403, four redirected, Real Madrid TV returned 404 and one variant was ineligible. These results describe one network.

[Sky](https://www.skygroup.sky/article/sky-sports-to-make-icc-women-s-t20-world-cup-2026-available-to-all) has made selected events free. No general free authorized UK Sky Sports linear manifest was confirmed. The [TRT Spor Yildiz](https://www.trtspor.com.tr/canli-yayin-izle/trt-spor-yildiz) candidate returned 403.

## Playback boundaries

The [new sports panel](../app/src/main/java/ir/kashi/live/SportsPanel.kt) lists official destinations separately. Main Event, Premier League, Football, News, Tennis, Cricket, Golf and Mix returned matching page titles on the review network. The F1 watch page redirected to Darts at the time of review and is omitted. The catalog's F1 Channel is unrelated to Sky Sports F1. The [UK NOW package](https://play.google.com/store/apps/details?id=com.bskyb.nowtv.beta) may be unavailable on a particular box. [Device support](https://www.nowtv.com/gb/help/article/what-set-top-boxes-streaming-devices-can-i-use-to-watch), [subscription](https://www.nowtv.com/gb/help/article/sports-memberships) and [territory](https://www.nowtv.com/gb/help/article/watch-abroad/) apply.

The sports guide uses title matching. It can miss matches with unrecognized titles or include highlights and sports news. No external sports API is queried. Programme selection, recording and reminders reuse the existing guide. Opening an external destination does not register a successful playback.
