# Live 0.26.0 release review

The base catalog gained 11 distinct stations and 10 alternate paths. Persian coverage rose from 241 to 247, short of 301 by 54. No unverified language reclassification, radio, quality variant or mirror contributes to that increase. See [GEM](GEM26.md), [other Persian services](FARSI26.md) and [sports and documentaries](SPORT26.md) for sources and limitations.

## Discovery

- Regular runs cover 63 pre-existing inputs and a narrow parser for the FaTv public JSON directory. Only non-VIP records with simple paths matching the two reviewed hosts can become leads. Referer and origin settings from lists are never sent.
- Weekly or manual runs add the Free-TV country files and up to 210 additional playlists from three fixed public Git trees. The local trial identified 96 Free-TV country inputs and 210 additional distinct paths. Of those 210, 175 yielded eligible rows and 35 had no compatible entries. This measures files, not independent providers. Exact results can vary. A separate repository search reports names only. Newly found repositories and media addresses require review.
- Ordinary and expanded scans compare fingerprints against separate cached snapshots. A missing row can reflect an upstream outage. The report neither removes stations nor installs third-party lists. A feed lookup now joins the directory by station ID instead of the local feed label.
- Three additional Persian leads remain outside the app. PRO Sport International and VOX1 failed DNS checks twice. ITV Life timed out twice. The manifest job retries only the reviewed addresses and labels the results separately.
- The twice-daily sample retains at most 14 half-day slots per route. Reports show observations, advances and expected samples for 24, 48 and 168 hours. Only priority paths are sampled every run. Missing samples remain unknown. Seven days of uptime cannot be inferred at release.
- Reviewed daily additions and optional packs still use the existing publication workflow. This version's bundled additions require updating the APK or host sources. No new backend or Android discovery jobs are required.

## Playback

Failure recovery now remembers a frozen video source for demotion only after a compatible alternative has delivered sustained playback. A named language selection preserves the audio or subtitle role across label changes when an equivalent track exists. The player recognizes pes as Persian. No background network probing was added to the box.

A progressing HLS sequence is a metadata check. It does not establish geographic availability, successful decoding, uninterrupted playback or broadcaster endorsement.
