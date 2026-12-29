# GEM discovery in 0.24

The [watcher](../tools/gemwatch14.py) now checks the 13 catalogued services for a second provider and 20 missing GEM IDs for a first route. The latter may use the current provider. The ambiguous GEM TV listing shares a normalized title with GemTV.in and is excluded from this pass. A lead needs manual identity, eligibility and playback review. No candidate URL is opened automatically.

Nine additional public inputs bring the total to 63. The sources are [Kakhademi](https://github.com/kakhademi/Persian-New-2025.09.25-IPTV), [Sorted IPTV](https://github.com/THEROCKSSS/sorted-iptv), [AdeelWajid](https://github.com/AdeelWajid/iptv_validated_list) and [Shovo](https://github.com/shovo127/IPTV-By-Shovo). Multiple country and language extracts can repeat the same upstream.

## Sample on 29 December 2026

The local run parsed 62 of 63 inputs. IPTV-org TR had no EXTINF entries. The report contained 22 unique station and host pairs. Twelve were missing channels and ten were alternate leads. All 12 missing services and the Fit and Food leads in [GEM Online](https://github.com/iptv-restream/mxtv/blob/main/countries/GEM%20ONLINE.txt) pointed to d2e40kvaojifd6.cloudfront.net. Sorted IPTV repeated the Pixel lead on glserver1.tamashaland.com. Neither host resolved on the review network. This result does not establish a worldwide outage.

The broadcaster's [Fit](https://www.gemgroup.tv/en/channel-details/gem-fit) and [Food](https://gemgroup.tv/en/channel-details/gem-food) pages had no literal HLS URLs. The [Farsinama Series page](https://farsinama.com/gem-series-tv/) referenced a GLWiZ URL with query parameters. Public OneTV listings for Fit and Food included token parameters. These routes were excluded. No new route qualified for timed sampling. No media was downloaded and the APK inventory was unchanged.
