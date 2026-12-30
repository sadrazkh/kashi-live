# Afghan and Persian TV source review for 0.32.0

The [AfghanStream directory](https://afghanstream.tv/) and [FATV's public channel list](https://fatv.live/fa/watch/ariana-tv-1uiexbl) exposed 22 and 218 distinct simple HTTPS playlist addresses respectively. After comparison with the existing catalog and backup table, 13 candidate addresses were sampled twice, at least 20 seconds apart. These checks used the project manifest sampler without credentials, player-specific headers, redirects or segment downloads. An increasing sequence is evidence of an updating playlist. It does not guarantee sustained decoding or availability in every region.

## Reviewed candidates

RTA World was withheld after both emulator attempts timed out. RTA News passed the repeat. The catalog adds one news station and three alternate addresses.

| Listing | Source | Sequence | Role |
| --- | --- | --- | --- |
| RTA World | [AfghanStream](https://afghanstream.tv/) and [FATV](https://fatv.live/fa/watch/rta-world-19pdx1a) | 63098562 → 63098567 | New service on RTA-5. AfghanStream identifies both Dari and Pashto. |
| RTA News | [FATV](https://fatv.live/fa/watch/rta-news-vrv0tp) | 63098563 → 63098568 | New service on RTA-2. The pinned feed record identifies Pashto. |
| Amu TV | [AfghanStream](https://afghanstream.tv/) | 1279235 → 1279237 | Another path on the existing provider. The address selects the 720 rendition. |
| Pamir TV | [AfghanStream](https://afghanstream.tv/) | 7927 → 7931 | Alternate on the station's domain. |
| Afghanistan International | [FATV](https://fatv.live/fa/watch/afghanistan-intl-bcmc0g) | 230618 → 230621 | Alternate on a different host with a fixed rendition. |

The two new channels use different playlist paths from the existing RTA-1, RTA-3 and RTA-4 services. They do not increase the Persian-only count. Alternate entries retain the catalog's existing station identity and language tags for matching. A second hostname alone cannot establish that providers operate independently.

## Other results

Ariana TV and Zhwandoon TV returned HTTP 404 twice. Ayneh TV and Solh Sports returned HTTP 403 twice. The Persiana Plus alternate failed certificate validation. The other three advancing entries were BBC Persian, already served by eight catalog paths, an ambiguous BBC Afghanistan label and an Oromo-language listing. None justified adding a Persian station. Directories returning HTTP 403 were left untouched.
