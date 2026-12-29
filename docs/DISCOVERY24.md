# Discovery and programme data in Live 0.24

## Public source review

The [workflow](../.github/workflows/discovery.yml) runs twice daily at 03:39 and 15:39 UTC. It compares fresh directory data, the built-in catalog and the reviewed packs. The [cross-reference tool](../tools/discovery24.py) indexes explicit IDs and unambiguous normalized names, including the global unassigned pool. It skips known paths, blocked and closed IDs, credentials, custom playback headers and embedded relays. It records the source, reference line or JSON item position, candidate ID, host and URL fingerprint. Candidate streams are never contacted by this step. Ambiguous names and contradictory labels need manual review.

The extra Sunday run at 04:19 UTC and manual runs also check the public README files of watched GitHub repositories for additional raw playlist links. These are suggestions. Adding a new source requires review. A playlist or host appearing in several lists does not establish independent distribution.

The initial trial against the saved 0.23 inputs and 63 directory locations inspected 715 eligible unassigned paths after removing known and disallowed routes. Of 769 distinct leads, 451 had another hostname, 133 shared a known host, 124 suggested an absent ID, 37 lacked an ID and 24 had conflicting matches. These are global route counts across languages and categories. Four repositories linked to 22 candidate lists before deduplication across repositories. The reported split is a snapshot before subsequent conflict handling and catalog changes. No candidate becomes a live entry without review.

## Health checks

A rotating group of up to 52 reviewed Persian, sport and documentary routes is sampled twice per run with a 20 second gap. Each group remains in rotation for two UTC days, giving four scheduled observations. The existing independent GEM checks continue. No media, authentication, redirects or cross-origin variant requests are needed. The general manifest cap is 96 KiB. The limit for long Telewebion DVR playlists is 768 KiB. The reports expire after 28 days. Missing evidence can indicate an unsupported playlist or regional access. It does not automatically remove a working channel.

Live still prefers pinned paths and compares only the same feed and language. Actual startup, playback stalls and buffering influence local ranking. When the player is on automatic quality and is not restricting resolution for recovery, an observed lower resolution carries a small cost. One stall costs more than the largest picture difference. This reuses bounded preferences and performs no background device probing.

## Documentaries

The guide runner reduces the [US guide](https://dearbulut.github.io/iptv/epg/us.xml.gz) to English documentary entries with exact catalog IDs. It extracts programme titles and timestamps from the [UK National Geographic schedule](https://www.natgeotv.com/uk/schedule/natgeo) and [UK Wild schedule](https://www.natgeotv.com/uk/schedule/natgeowild). No bulk US file is downloaded to the device by this new collector. The compressed additions travel with the existing guide subject to its existing 500,000-byte cap. Persian coverage metrics still count Persian stations only.

The local run on 29 December 2026 retained 530 listings, including 42 UK National Geographic and 34 UK Wild listings. The test delta with an empty base guide was 10,138 compressed bytes. The remaining 16 US services include Documentary+, Get.factual and Danger TV. Counts vary with schedule updates.

For personal M3U lists, preserve the provider's tvg-id. The two UK schedule IDs are NationalGeographic.uk and NationalGeographicWild.uk. When an ID is absent, explicit labels such as National Geographic UK or Nat Geo Wild UK HD receive the matching ID on import. Ambiguous labels do not inherit the UK schedule. Reimport an older list to rebuild its name index. Other regional feeds require their own schedules. The APK contains no playable Nat Geo channel without a user-supplied stream.

## Catalog changes

The [Shayanline playlist](https://github.com/shayanline/iptv-iran/blob/main/playlists/iran-all-streams.m3u) listed Telewebion Sport 1. The direct 1080p playlist advanced from 1798526736889699 to 1798526736889711 in two samples. Its rolling playlist contained 3,600 entries. This is a single Persian sports service. Other HLS renditions do not count as new stations. The [four additional numbered channels](FARSI24.md) have their own provider labels, with programme overlap unverified. Two new [sports alternates](SPORTS24.md) are linked to their original IDs. Four existing entries now have a sports tag, NRT Sport, Women's Sports Network, eSports Max TV and e.tv News & Sport. IRIB Mostanad now has an explicit documentary tag.
