# Persian channel review for 0.26.0

The 30 December 2026 review compared listings with the bundled catalog, its separate backup file and the pinned channel and exclusion records. One pass examined 27 public files from GitHub repositories. Files overlap and can contain international, radio or private entries. The count measures discovery inputs only. Separate checks covered Afghan listings and earlier Iranian leads.

## Reviewed routes

The [FaTv directory](https://github.com/DarkNamaTv/FaTv/blob/main/data/channels.json) supplied the channel labels and route candidates. The [metadata checker](../tools/manifest24.py) made two HTTPS playlist checks with a 20-second pause between rounds. It sent no credentials, custom referrer or player-specific user agent. No media segments or keys were retrieved in this review.

| Station | Provider host | First sequence | Second sequence | Decision |
|---|---|---:|---:|---|
| Ekran Movies | cp12.adabmedia.com | 273 | 277 | New station |
| Ekran Movies | cp13.adabmedia.com | 284 | 288 | Same provider, omitted |
| Didaniha TV | 932y493eljv8-hls-live.5centscdn.com | 13442 | 13449 | Additional path |

The [IPTV-org entry for Ekran Movies](https://iptv-org.github.io/channels/ir/EkranMovies) and the pinned feed identify the Iranian Persian-language movie channel. FaTv labels this route for Iran and lists it as a free option. Its optional referrer was unnecessary during sampling. The host is a third-party distribution origin. A directory listing and playlist activity establish neither broadcaster endorsement nor redistribution rights. Regional access, decoded playback and long-term availability remain separate checks.

Didaniha uses a separate playlist under the same CDN host as the existing primary. It cannot provide protection against a host outage. Three further advancing paths for Datis TV, FX 1 and Persiana Reality already appeared in the bundled backup file.

## Exclusions and follow-up

- The [operator's Fun Plus post](https://t.me/s/digisoft_tv?before=204) described app-exclusive availability. Tunnel Zaman and MusicVideo24 had advancing playlists but insufficient independent evidence of the station language and identity.
- Four Grand listings returned HTTP 403. The unnumbered Jam TV playlist redirected. The two observed Abalfadhl targets returned HTTP 403 and 404. The directory entry for Persiana Plus One is closed.
- The [Afghan Live listings](https://afghanlive.tv/) yielded an Ariana address shared with Ariana News that returned HTTP 404. The Chekad endpoint failed TLS verification. A Bahar address in a [public Afghan playlist](https://gist.github.com/bilalsar/c2410218e2f69b3878896d37ebd16e17) returned HTTP 404.
- Language metadata alone cannot revive a station. Khalij TV's bundled path failed certificate verification. WiseHumanTv returned HTTP 404 and its [directory language](https://iptv-org.github.io/channels/ir/WiseHumanTv) is ambiguous in context. Both outcomes repeated on the review network.
