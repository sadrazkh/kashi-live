# GEM backup review for 0.11.0

Checked 28 December 2026 UTC. The catalog already contains 13 GEM stations. No second public HTTPS playlist passed this review. No public GEM backup was added.

- The [FATV directory](https://fatv.live/fa/watch/gem-fit-gemhuj) still lists the same ABN endpoints. A sample of the existing Life playlist returned a media sequence. This does not establish playback.
- [Parsa TV](https://www.parsatv.com/) listed 12 matching stations. We checked the direct HLS addresses published inside the corresponding player links. [Food](https://www.parsatv.com/name=GEM-Food) returned HTTP 403. [Fit](https://www.parsatv.com/name=GEM-Fit), Bollywood, Classic, Comedy, Entertainment, Film, Junior, Kids, Life, Nature and Pixel returned HTTP 404. No separate Food 2 entry was identified. The [LiveFarsi Bollywood](https://www.livefarsi.com/live-tv/gem-bollywood.html) variant on the same host also returned 404.
- The [OneTV directory snapshot](https://m3u.20204.qzz.io/list/o_all.list) lists query tokens. The [older Life address](https://github.com/iptv-org/iptv/issues/13852) and the [archived CloudFront Fit address](https://github.com/iptv-restream/mxtv/blob/main/countries/GEM%20ONLINE.txt) failed DNS resolution here.
- [GEM Group](https://www.gemgroup.tv/en/channel-details/gem-fit) supplied station details without an eligible direct playlist. [Ktime](https://ktime.app/live-tv/gem-fit-10338/) describes account-based viewing.

These checks covered public directory pages and text playlists only. No access token, custom header, relay or media segment was used for the direct checks. Availability can vary by network. Authorized personal alternatives are described in the [playlist guide](PLAYLIST.md#gem-identifiers).
