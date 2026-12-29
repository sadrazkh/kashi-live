# Public TV additions for 0.21

The first eight entries in [the supplement](../tools/farsi21.json) use direct Telewebion hosts. Their public [directory listings](https://github.com/Samhouston010/persiana-tv-epg/blob/main/final.m3u) pointed to ncdn.telewebion.ir. Each destination was reviewed and tested directly. The host assigned by Telewebion may change. Availability outside Iran is unverified.

The [satellite directory](https://github.com/shayanline/iptv-iran/blob/main/playlists/en/iran.m3u) lists the last two endpoints. [Israel Pars TV](https://pars-israel.com/) describes its news service as Persian, despite a Hebrew tag in that directory. Al Alam broadcasts in Arabic.

On 29 December 2026 UTC, two HTTPS playlist samples at least 18 seconds apart showed advancing HLS media sequence numbers. Checks used the first same-host variant where applicable, with a 1 MiB limit. Redirects, ended playlists and explicit key tags were rejected during sampling. No segments were requested. These checks do not establish continuous availability, picture quality or TV playback.

| Station | First | Second |
|---|---:|---:|
| IRIB 1 Plus | 1798192829926959 | 1798192829926969 |
| Karoon TV | 1798447671622215 | 1798447671622225 |
| Basij TV | 1798071271628536 | 1798071271628544 |
| Nesfe Jahan TV | 1798542719653528 | 1798542719653668 |
| Zaferan TV | 1798541440708284 | 1798541440708330 |
| Negarestan TV | 1798447604609610 | 1798447604609620 |
| Makran TV | 1798498069027978 | 1798498069027988 |
| Caspian TV | 1798440755893975 | 1798440755893985 |
| Israel Pars TV | 175125 | 175130 |
| Al Alam | 110018 | 110024 |
