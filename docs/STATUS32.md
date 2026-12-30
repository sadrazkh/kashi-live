# Kashi Live 0.32.0 preview

The 6,825-station catalog adds 41 stations and 17 extra paths to the previous edition. The 9,888 stream records exclude separate bundled backups. The Persian-only count remains 259. No direct National Geographic feed or new progressive GEM backup qualified. Host integration requires updated Live sources, assets and live_version 0.32.0. No new runtime dependencies, services or permissions are needed.

## Public directory review

The [IPTV-org directory](https://iptv-org.github.io/api/streams.json) was compared with the pinned directory, catalog, optional packs and backup addresses. Two international batches considered 198 and 114 candidate URLs. Of 312, 92 clear HLS playlists advanced between checks at least 21 seconds apart. Review retained 81 for further testing, grouping duplicate brands and provider variants as alternatives. [The selected rows](../tools/global32.json) include provider labels with no directory channel ID. Local IDs ending in .live leave the country unspecified. Unknown languages use und. Some addresses have regional restrictions and availability varies by network.

The three supplements together initially contained 87 candidate URLs. Of those, 44 returned HTTP 200 to a same-host segment HEAD request. Another 17 did not fit that restricted check. The remaining 26 returned 403 or 404 and were excluded. Three additional stations were withheld after emulator timeouts. A playlist check alone cannot confirm video playback or identity. The app displays newly bundled IDs in Channel categories under New channels.

## Playback checks

On a dedicated Android 14 emulator, Real Crime, batteryPOP, Property & Reno and Chrono produced sustained pictures. RTA News passed after receiving more startup time for its separate audio and video requests. The trial also verified additional routes for Amu TV, Afghanistan International and ge TV. RTA World, English TV and Power Rangers timed out and were withheld. CBC Toronto, Storm Vibes and In Depth with Graham Bensinger also failed playback and were among the 26 excluded addresses. These checks sampled a subset of the catalog on one emulator.

## Recurring checks

The discovery report now groups unassigned entries from reviewed provider domains. It excludes known aliases and paths and reports title, row, host, regional flag and URL fingerprint. Review remains separate from publication. The existing scheduled sampler rotates through the international supplement over eight days. No extra directory traffic runs on the TV.

See [regional sources](FARSI32.md), [sports](SPORT32.md) and [nature and children](NATURE32.md) for the other searches.
