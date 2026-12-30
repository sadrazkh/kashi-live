# National Geographic and nature review for 0.31.0

On 30 December 2026 the [metadata sampler](../tools/manifest24.py) checked 50 distinct HTTPS manifests, then repeated the three successful checks. Each of the 53 pairs used observations at least 20 seconds apart. The sampler followed no redirects, downloaded no video or keys, and used no credentials or client-specific headers. Results apply to the test network.

## National Geographic

Eleven candidate addresses failed both observations. The public listings below provide provenance for the labels. Playback was insufficient to confirm identity.

| Public directory | Candidate labels | Results |
| --- | --- | --- |
| [IranFilmPlus](https://github.com/IranFilmPlus/tv/blob/main/Doc.m3u#L4-L17) | National Geographic, Russian, two Arabic feeds and Wild HD Russian | FPT Play returned HTTP 403. MobileTV and ID TV timed out. Both Mangomolo hosts failed DNS resolution. |
| [Kilirushi](https://github.com/kilirushi/iptv/blob/master/cate/documentary.m3u#L50-L53) | Finland and Abu Dhabi | TVkaista returned HTTP 403. Orange failed TLS validation. |
| [Turkey and Azerbaijan listings](https://github.com/Yusiff0/IPTV-Azerbaycan-ve-Turkiye-kanallari/blob/main/az_tr.m3u#L491-L498) | National Geographic and three Wild entries | Both Saran URLs returned HTTP 401. One other response failed the clear live HLS check and the remaining host failed DNS resolution. |

The [Iran selection](https://github.com/IR-Playlist/Selection/blob/main/Iran-Selection.m3u) contained a US East label with a nonstandard port. No new direct Persian feed was identified. The [earlier review](SPORT30.md) covers the official Farsi archive, US listings and regional platform change. National Geographic remains absent.

## Added sources

The [supplement](../tools/nature31.json) adds one ambient station and two documentary alternatives. All three URLs were absent from the previous catalog and backup list. The advertised video heights come from the manifests. Metadata checks cannot establish regional availability, decoder compatibility, audio language or long-term playback.

| Station | First sequence pair | Second sequence pair | Evidence |
| --- | --- | --- | --- |
| Ocean Vibes | 2574277 → 2574282 | 2574288 → 2574291 | [Nexonic](https://nexonic-technologies.github.io/nexonic-iptv/playlists/all.m3u) and [IPTV-org](https://iptv-org.github.io/api/streams.json) associate this title with SONOS45. [Samsung TV Plus](https://www.samsungtvplus.com/assets/STVP_Channel-List.pdf) lists channel 4505. The manifest advertised 720, 1080 and 2160. Categorized as relaxation with undetermined spoken language. |
| The Explorers | 10425706 → 10425714 | 10425721 → 10425728 | Nexonic lists the same master path and both identifiers as the existing SoFast route, on a different hostname. A provider outage can affect both. The existing station metadata is retained. |
| PBS Genealogy | 401837 → 401842 | 401846 → 401851 | The IPTV-org title and Amagi PBS Vizio US host indicate an alternate for the existing station. It advertised heights from 240 to 1080. |

IPTV-org flags Ocean Vibes and the PBS path as geographically restricted. Availability outside the sampled network is uncertain. Other FAST candidates included MagellanTV Wildest, Life Downunder, FREE Vibes Scenery and WBTV Science Is Amazing. None passed a pair of direct clear playlist checks.
