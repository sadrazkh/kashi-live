# Persian and Dari discovery in 0.23

The [static page reviewer](../tools/broadcasters23.py) starts with 69 reviewed HTTPS page addresses from the [IPTV-org directory](https://iptv-org.github.io/api/channels.json). A single site can list several editions. The checks use up to five workers and one extra live page on the same host per starting page. Only public HTML under 768 KiB is parsed. Redirects are skipped. The report does not launch a player or open any discovered playlist. Channel identity, language, rights exclusions, duplicates and playback evidence still need independent review.

On 29 December 2026, 32 of the 69 starting pages returned qualifying HTML in this environment. Eight sites contained direct manifest references. Retrying on other networks can change these results. A missing page or failed probe does not establish a permanent outage.

## One additional multilingual Afghan service

The [Sada E Haq TV site](https://sadaehaqtv.com/) embedded an [HLS playlist](https://afghantv.app/hls4/sadaehaqtv/index.m3u8). A separate metadata check started at 12:27 UTC on 29 December 2026. Two HTTPS playlist rounds separated by at least 19 seconds showed increasing sequence numbers of 3058 and 3065. No segments were requested. Neither decoded playback nor language was observed.

The [new entry](../tools/farsi23.json) retains the pinned feed's primary code ara. Its directory language set also includes Dari (prd) and Pashto (pus). It adds zero stations to the strict fas total. Omid Javedan duplicated an existing distribution path. A Parnian listing reused the bundled Persiana Plus playlist. Several other listings were unavailable, required special access or could not be identified with confidence.
