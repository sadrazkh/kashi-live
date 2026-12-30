# Documentary, nature and children's TV review for 0.32.0

On 30 December 2026 the [bounded metadata checker](../tools/manifest24.py) sampled 56 distinct candidate HTTPS playlists across two batches of 36 and 22, with two repeated entries. Each batch used two observations separated by at least 20 seconds. Catalog and backup URLs, known station IDs and excluded identifiers were filtered before sampling. No media, keys or session URLs were saved. None showed a progressing clear live playlist in both observations.

- A [cartoon directory entry labeled Net Geo wild](https://github.com/hmripon66/cartoon-iptv-by-TechEduByte/blob/main/Cartoon%20by%20techedubyte.m3u8#L154) returned HTTP 502 twice. This label alone does not establish the channel's identity.
- The [children's TV directory](https://github.com/THEROCKSSS/sorted-iptv/blob/main/playlists/categories/kids.m3u) yielded no qualifying new stations. The Roya Kids and Roya Kids Originals paths returned HTTP 404 or timed out. Spacetoon Arabic did not yield a supported playlist.
- Four [Tubi directory](https://github.com/iptvjs/m3u/blob/main/tubi_playlist.m3u) leads including Paws & Claws and Travel + Adventure redirected to URLs outside the accepted format. The redirect targets were excluded.
- Three additional public, plain Amagi destinations for Humanity Documentari, [Docurama and Real Stories](https://github.com/kilirushi/iptv/blob/master/cate/documentary.m3u) failed DNS resolution in two separate checks.

These results describe the test network and observation window. No new station or backup was selected from these batches. The earlier [National Geographic review](NATURE31.md) covers the other regional leads.
