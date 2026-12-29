# Additional Persian TV checks for 0.25

The review used public listings, broadcaster pages and playlist metadata only. No media segments were retrieved. These outcomes apply to the review network at the time of sampling.

- The three Jam-e Jam URLs in the [Free-TV Iran list](https://github.com/Free-TV/IPTV/blob/master/lists/iran.md) failed certificate verification twice.
- [Didgah TV](https://www.didgah.tv/) embedded the Stream Brothers player for station 8276. The public HTTPS playlist on its playback domain redirected twice. The alternate was on a nonstandard port outside the existing catalog rules.
- The [Valiasr live page](https://www.valiasr-aj.tv/ListLive) used an embedded player with a temporary signed address. No session credentials were retained in the report.
- The [Sedaye Iran directory](https://www.sedaye-iran.online/live-tv/didgah-tv) yielded two advancing routes for Didaniha and Payam Javan. The stations were already catalogued. The Didaniha route was a child playlist of the existing master. Khabarbin and the alternate Tin TV route timed out. Royal Time failed certificate verification. Three Lenz routes failed both probes.
- The [Nikoo live page](https://nikoo.tv/live) offered no qualifying URL in its static HTML.
