# Sports review for Kashi Live 0.32.0

On 30 December 2026 the [playlist sampler](../tools/manifest24.py) tested 80 distinct HTTPS manifest addresses. The first batch contained 48 public sports leads from the discovery report and the second contained 32 from previously collected public directories. Each check read playlist metadata twice, with at least 20 seconds between rounds. No media segments, credentials or player-specific headers were used.

## Results

- The [IPTV-org stream directory](https://iptv-org.github.io/api/streams.json) lists an unassigned ge Fast stream on the Globo Amagi TCL Brazil hostname. The sequence advanced from 2058683 to 2058689. The catalog's geTV.br address uses the Amagi/Globo/GE_Fast_BR path. The [supplement](../tools/sports32.json) assigns the additional route to that existing station based on the title, provider and Brazilian edition. Both addresses depend on Amagi. A second host does not guarantee independent recovery.
- FloRacing and World of Freesports had increasing sequences, but both were fixed 1080 renditions on the same hosts as their existing master playlists. They were excluded.
- The remaining 77 addresses yielded no advancing, eligible playlist pair on the test network. This includes empty variant playlists and public directories with stale addresses. No additional sports station qualified.

The review establishes playlist progress only. Station identity beyond provider metadata and sustained Android video playback were not independently verified.
