# Channel collections

## Persian additions in 0.11.0

The [reviewed entries](../tools/persian11.json) add Didaniha, Khatereh, Omid e Javedan and Radio Shemroon. The [FATV directory](https://fatv.live/) supplied the URLs. Khatereh uses the existing directory ID. The others use local IDs. Two HTTPS samples on December 28, 2026 confirmed increasing sequence numbers in media playlists or same-host renditions. These checks did not retrieve media segments. All 13 GEM entries introduced in 0.9 remain in the catalog.

## Persian additions in 0.10.0

The [19 new entries](../tools/persian10.json) raise the Persian count to 216. The first 13 come from [IPTV Iran](https://github.com/shayanline/iptv-iran) with the existing MIT attribution. Six come from the [FATV directory](https://fatv.live/) with locally assigned .live IDs and no inferred country. Each playlist or its same-host rendition advanced between two samples on December 28, 2026. No segments were downloaded. This is a metadata check, with no guarantee of playback or regional availability. The file digest is recorded as persian10 in the pinned catalog. The version 0.9 update file remains backward compatible.

## Persian additions in 0.9.0

The bundled catalog adds 24 channels for a total of 197 tagged with Persian audio. The 13 GEM channels are Fit, Food, Food 2, Film, Classic, Comedy, Bollywood, Entertainment, Life, Nature, Pixel, Kids and Junior. Try **جم فیت**, **GEM Fit**, **جم فود**, **GemFood** and **جم فود ۲**. The two cooking channels have separate IDs and search keys.

The other additions are 4U Family, Iran Film TV, Persiana China, Persiana Voyage, Persiana Podcast, Persiana SetMix, IranWire, TODAY TV, Novin TV, Nour TV and Derakhte Zendegi TV. Language and country tags support discovery. Some stations carry several languages or instrumental material. A country filter for Iran excludes many Persian-language broadcasters based abroad.

The [reviewed supplement](../tools/reviewed9.json) contains one public HTTPS manifest and bilingual metadata per entry. [FATV’s channel directory](https://fatv.live/fa/watch/gem-food-hvxgi0) supplied the manifest links. Additional references include [GEM Fit](https://www.gemgroup.tv/en/channel-details/gem-fit), [GEM Food](https://gemgroup.tv/en/channel-details/gem-food), [4U Family](https://4utv.tv/4utvfamily/), [Persiana](https://www.persianagroup.tv/channels.html), [Iran Film](https://www.aparatchii.com/farsi-film-tv/iran-film) and [Persiana Podcast](https://www.aparatchii.com/farsi-scientific-tv/persiana-podcast).

Each of the 24 media playlists returned HTTP 200 over HTTPS and an increasing HLS media sequence in two samples at least 12 seconds apart on 28 December 2026. No media segments were requested. This check establishes playlist activity at that time. Device playback, long-term uptime, geographic availability, audio tracks and redistribution rights remain unverified. GEM Sport was excluded under the directory blocklist. Manoto was marked closed in the directory. No replacement was assumed.

The builder applies this supplement only to the four pinned upstream exports. It uses the existing directory IDs where available and local IDs for GEM Food 2, 4U Family, Iran Film TV, Persiana Voyage, Persiana Podcast, Persiana SetMix and IranWire. Reconcile these IDs and the blocklist before migrating the supplement to a new upstream snapshot. The builder normalizes the older Persian language tag on Persiana China and retains its Chinese tag. The optional approved-pair list still restricts the final output. A full build stores the SHA-256 of the LF-encoded JSON under the provenance key `supplement`.

## Collections introduced in 0.7.0

The first sidebar page contains Turkish, Azerbaijani, English, documentaries, football and two Persian film and series collections. **دسته‌های بیشتر** opens the remaining filters, including general sports. **دسته‌های اصلی** returns. Personal lists and **ضبط‌های من** stay accessible on both pages. The channel grid still uses eight reusable cards.

The 0.7.0 directory contained 144 Turkish-tagged, 15 Azerbaijani-tagged, 1,627 English-tagged and 78 documentary-tagged channels. These sets overlap. The Azerbaijani collection includes three Iranian regional stations (Sahand, Sabalan and Eshragh) that can air multiple languages. The documentary collection also includes IRIB Mostanad. These group assignments do not modify audio labels. Search **شبکه مستند** for the broadcaster or **مستند** for the collection.

The football collection uses 13 explicit IDs, including IRIB 3, Varzesh, A Spor, TRT Spor, CBC Sport, FIFA+ and club stations. Some carry other sports and commentary. The Persian movie and series collections group stations likely to carry relevant programming, including iFilm, Namayesh, Tamasha, AVA, Afra and Persiana services. Station inclusion cannot establish the origin of every production or guarantee live match coverage. Use the programme search for current broadcasts when schedules are available.

Search aliases include **خزر تی وی**, **سی بی سی اسپورت**, **تی آر تی ورزش** and **فیفا پلاس**. The local index resolves them to existing IDs. A later catalog that drops an ID automatically excludes it from the collections.

## Source review for 0.7.0

The December directory already contains TRT, ATV, Show TV, NOW, Az TV, Ictimai, Xezer, ARB 24 and CBC Sport. The candidate Kanal D, Star TV and TV8 URLs in the supplied stream export used query parameters outside the catalog's accepted format. The Sahar Azeri candidate from the reviewed backup playlist failed HTTPS hostname validation. Blocklisted channels were excluded. No additional channel URLs were accepted from those samples. No media was fetched for this collection review. See [catalog requirements](CATALOG.md) and [backup path checks](BACKUPS.md).
