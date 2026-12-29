# Persian channel review for 0.22

## Accepted service

[Imam Hussein TV 6](https://iptv-org.github.io/channels/iq/ImamHusseinTV6) has a Persian main feed according to the station directory. Two public listings, [Iran IPTV](https://raw.githubusercontent.com/shahabfarshidi-cell/iran-gem-iptv/HEAD/iran.txt) and [Momo](https://raw.githubusercontent.com/Momo1530/iptv-iran/HEAD/playlists/momo.m3u), agreed on its direct broadcaster playlist. The existing station numbered 1 uses a different playlist. The [new row](../tools/farsi22.json) uses the pinned station ID, country, category and language.

On 29 December 2026 at approximately 12:05 UTC, two HTTPS manifest reads separated by at least 18 seconds gave media sequence numbers 27563 and 27567. The master on live.imamhossaintv.com pointed to the first variant on ak.imamhussein.live. Both were read without redirects or authentication. The check rejected ended playlists and explicit key tags. It downloaded no segments. Audio, continuous availability and playback on hardware remain unverified.

## Limits of discovery

Station listings, broadcaster sites and 24 public playlist inputs supplied candidate addresses. The three Telewebion sports services were excluded by the pinned [directory blocklist](https://github.com/iptv-org/iptv/issues/6973), including the variant name with a trailing 1. Their alternate addresses did not count as additions. Neither [Ariana Television's](https://www.arianatelevision.com/live/) listed HLS address nor [Negah TV's](https://negahtv.com/) address returned a working manifest during this review. A failed sample from one network cannot establish permanent unavailability.

The existing catalog already carries four services tagged with the legacy Dari code prd, namely Dunya Naw TV, RTA, Shams TV and Tamadon TV. They are excluded from the count of newly discovered stations. This review did not validate any new Dari service.

## Alternate paths

The [Iran GEM list](https://github.com/shahabfarshidi-cell/iran-gem-iptv/blob/HEAD/iran.txt) and [Momo](https://github.com/Momo1530/iptv-iran/blob/HEAD/playlists/momo.m3u) both identified the new Simaye Azadi path. Its playlist advanced from 1668129 to 1668136. The old playlist returned 403 here. Both paths use the same hostname. The [IPTV for Iran list](https://github.com/hodhodfarsi/iptv-for-iran/blob/HEAD/ir2.m3u) identified an Iran International CloudFront path. Its playlist advanced from 32741997 to 32742001. Neither existing primary playlist advertised the new variant URLs. Preserve the existing primary order for both stations. These observations do not establish independent infrastructure or matching content.

The iFilm 2 candidate was already a variant of the existing master. Omid e Javedan used two filenames for the same distribution path. Neither was added. A Hadi feed did not have enough evidence to identify a Persian edition.
