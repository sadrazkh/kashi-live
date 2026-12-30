# Persian and Afghan television review for 0.31.0

On 30 December 2026, the [playlist checker](../tools/manifest24.py) sampled 31 addresses from public listings twice, 20 seconds apart. The only increasing sequence in this batch, 43869 to 43880, came from a [radio listing](https://t.me/ipsatnews/9587). It was excluded from television totals. No media segments, keys, credentials or player relays were used.

- The [current Afghan list](https://iptv-org.github.io/iptv/countries/af.m3u) and [Amu TV](https://amu.tv/live/) yielded no qualifying new URLs after comparison with the catalog and its backup list. Nonstandard ports were excluded.
- The [Afghan directory](https://t.me/ipsatnews/11064) routes for ATN News, ATN International, ATN National and Bahar TV returned HTTP 404 in both rounds. [AF Sport](https://t.me/ipsatnews/11602) returned HTTP 403.
- The advertised [Iran One News](https://t.me/ipsatnews/11586) and [ITV Persian](https://t.me/ipsatnews/11492) streams returned HTTP 404. The [Jam-e Jam](https://t.me/ipsatnews/11165) and [film and series](https://t.me/ipsatnews/11410) addresses failed DNS resolution on the test network.

In a separate five-address check, the embedded CloudFront playlist on [Ariana Television's own page](https://www.arianatelevision.com/live/) returned HTTP 404 twice. Of four [Manoto search results](https://t.me/s/ipsatnews?q=manoto), three failed DNS resolution and the Iranvids address returned HTTP 403. No channel from this sample qualified. These results describe one network and time window.

## Additional cross-checks

Nine [FaTV](https://github.com/DarkNamaTv/FaTv) candidates were checked twice. Only the address labeled DarisTV advanced. It is already in backups.tsv for Datis TV. An additional 29-address review of Persian directory leads yielded three advancing routes. The VOA entry was a lower-level rendition of the existing master. Two [Persian IPTV](https://github.com/sajjadshiasi/persian-iptv) Telewebion sports labels lacked station IDs and matched exclusions in the [source directory](https://github.com/iptv-org/iptv/issues/6973). The discovery tests now cover these local labels. No new Persian station qualified.

The combined category queries language metadata for fas, prd and tgk in one paginated SQL query. It includes 259 Persian, 14 Dari and 15 Tajik stations in this snapshot. They remain separately searchable. These tags can include multilingual stations and do not establish the language of a particular broadcast.
