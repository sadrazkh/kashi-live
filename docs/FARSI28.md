# Persian and Dari live directory review for 0.28.0

On 30 December 2026, the [metadata checker](../tools/manifest24.py) sampled the [nine selected playlists](../tools/farsi28.json) twice with a 21-second pause between rounds. All nine returned clear live playlists and increasing media sequences. No redirects, credentials, special headers, media downloads or key requests were used. The samples establish playlist activity only. They do not verify decoded video, content rights, affiliation or continuous availability.

| Station | First | Second | Evidence and caveats |
|---|---:|---:|---|
| TV 8 Farsi | 514263 | 514269 | [Persian film and series listing](https://t.me/ipsatnews/11784). The standard feed was selected. |
| City TV Farsi | 89281 | 89284 | [Persian station listing](https://t.me/ipsatnews/11785). One master playlist covers the station. |
| Araz News | 2715706 | 2715715 | [Araz's schedule](https://t.me/s/ArazNews/125966) includes a Persian bulletin. Also broadcasts in Azerbaijani. [Irani Live](https://www.irani.live/live/arazradio/) labels this a radio simulcast. |
| Gulf Movies Farsi | 285485 | 285491 | [Directory listing](https://t.me/ipsatnews/11655) and [broadcaster's channel](https://www.youtube.com/channel/UCspG3L1Lwp5VDl17R5XP2yA) identify Persian programming alongside subtitled films. |
| Dr Pal Farsi | 284939 | 284945 | [Persian service](https://t.me/ipsatnews/11654) and [playlist](https://github.com/Enigma402/Iptv/blob/main/1.m3u) distinguish this feed from the pinned Arabic and English service. |
| Balochistan TV | 581204 | 581211 | [Station page](https://www.irani.live/live/balochistantv/) and [Persian language listing](https://t.me/s/Yahsatt?after=27474). |
| Romantico TV Show | 2426432 | 2426436 | [Persian TV and radio simulcast](https://t.me/ipsatnews/11677), described as experimental. |
| Hambastegi TV | 239795 | 239800 | [Persian TV listing](https://t.me/ipsatnews/11105). A separate retry advanced from 239818 to 239822. The manifest advertises 1280x720. |
| Iman TV | 8839 | 8847 | [Broadcaster](https://iman-tv.com/) lists Dari programs. [Afghan service playlist listing](https://github.com/Enigma402/Iptv/blob/main/1.m3u). The pinned feed records Pashto. This entry is separate from the eight Persian services. |

All selected URLs were absent from the bundled primary and backup lists. Countries were left empty where the broadcaster's registered location was uncertain. Some services may be regionally limited. Language and service labels rely on published descriptions. In particular, the station listings cannot establish that two similarly named services always carry distinct programming.

Meraj TV, My Dot, Mohajer and Lux TV returned HTTP 403 twice. The working ICC route was identified as ICC Plus, and the See TV route already appeared in the backup list. The 24/7 Music listing described foreign music without Persian programming.
