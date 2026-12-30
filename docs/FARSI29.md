# Persian directory review for 0.29.0

On 30 December 2026, the [playlist checker](../tools/manifest24.py) sampled 32 candidate URLs in two rounds separated by a 20-second pause. Two returned advancing, clear HLS playlists. Both initial [selected URLs](../tools/farsi29.json) were absent from the existing catalog and backup lists.

| Station | First sequence | Second sequence | Evidence |
|---|---:|---:|---|
| Fun Plus | 1515739 | 1515747 | The [FaTv directory](https://github.com/DarkNamaTv/FaTv/blob/main/data/channels.json) lists فان پلاس and the direct playlist. A [Persian programming announcement](https://t.me/s/digisoft_tv?before=201) advertises a series on this channel. |
| TunnelZaman TV | 1098588 | 1098595 | The [FaTv directory](https://github.com/DarkNamaTv/FaTv/blob/main/data/channels.json) lists تونل زمان in movies and series and supplies the HTTPS source. It lists Khatereh TV separately, consistent with the distinct catalog path for Khatereh. |

Language labels are inferred from Persian listings. Evidence for TunnelZaman is limited to the directory, which leaves the language field empty. Neither entry assigns a country. Sampling used no credentials, redirects, custom playback headers, media or keys. Playlist advancement cannot establish audio language, distinct programming, rights, broadcaster affiliation or continued availability.

## Additional Persian addresses

The same FaTv listing supplied cp13.adabmedia.com mirrors for the two arrivals and eight existing services. The playlist sampler measured the following sequence changes. All ten share a provider with their cp12 route.

| Station | First sequence | Second sequence |
| --- | --- | --- |
| EkranMovies.ir | 6515 | 6521 |
| FX1.ir | 463457 | 463464 |
| FX2.ir | 119699 | 119705 |
| KhaterehTV.de | 46943 | 46950 |
| MBCPersia.ae | 27957 | 27964 |
| RaviTV.us | 332971 | 332978 |
| SL2.ir | 8828 | 8835 |
| YourTimeTV.ir | 311506 | 311509 |
| FunPlus.live | 1515788 | 1515795 |
| TunnelZamanTV.live | 1098633 | 1098640 |

In a 10-second Android 14 emulator run, the cp12 paths for Fun Plus and TunnelZaman rendered 251 and 243 additional frames after the first picture. Their cp13 mirrors produced video but rebuffered four and two times respectively. Both timed out before the sustained-playback check succeeded. The mirrors remain secondary.

## Telewebion Parseh

The [Fars broadcaster](https://t.me/s/farssima?before=21283) describes its separate web service. The archived public IRIB list in the Enigma2 review identified the Parseh TV slug. The public ncdn.telewebion.ir master routed requests to Telewebion edges. Two 720p observations advanced from 1798644847742018 to 1798644847742096. Only the public master is stored. The regular metadata job intentionally stops at redirects, so its 302 report alone cannot determine availability. An experimental Android run timed out before video initialization. Playback on a physical box is unverified. This entry refers to the Fars service and makes no claim about the separate heritage broadcaster with a similar name.
