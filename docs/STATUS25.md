# Live 0.25.0 checkpoint

Local work only. The last published version is 0.24.1. Do not tag the checkpoint as a completed release.

The weekly and manual discovery runs now enumerate flat playlist files from the [Free-TV repository](https://github.com/Free-TV/IPTV/tree/master/playlists) using its public contents index. Only matching paths on the exact reviewed origin are eligible. The ordinary twice-daily scan still runs on the 63 previous inputs. Each report lists distinct new and alternate IDs by interest. Conflicts stay out of those counts. No remote list is installed automatically.

The additional scan found 96 non-duplicate inputs, bringing the weekly total to 159. Of those additions, 88 produced eligible metadata. The trial yielded 50 URL leads including 18 absent sports IDs and four sports IDs with potential alternate routes. The one National Geographic ID used the same Abu Dhabi address that failed both DNS checks. See [origins](ORIGINS25.md), [sports](SPORTS25.md) and [Persian](FARSI25.md).

Two [reviewed alternate paths](../tools/routes25.json) from [Persian IPTV](https://github.com/sajjadshiasi/persian-iptv/blob/main/persian-tv.m3u) share Telewebion infrastructure with existing paths. IRIB 3 sequence advanced from 1797831123567104 to 1797831123567115. Varzesh advanced from 1797503841100287 to 1797503841100299. No player test yet. Catalog totals are 6,757 services, 9,750 streams, 241 Persian and 285 sports entries. No new station count is claimed.

Resume by verifying the 18 sports leads, resolving the unnumbered Telewebion Sport identity, expanding Persian discovery and checking independent GEM and public Nat Geo routes. Add quality and language evidence and 24/48 hour history. The on-device work, release checks and GitHub tag are pending. Run the offline tools, preview size and Android tests again before publication.
