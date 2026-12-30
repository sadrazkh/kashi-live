# Kashi Live 0.29.0 preview

## Catalog and playback results

The bundle contains 6,782 stations, 9,819 database addresses and 291 sports stations. Of 258 Persian-tagged stations, 111 have more than one address for the same language and feed. Three are new stations, Fun Plus, TunnelZaman TV and Telewebion Parseh. Reaching 301 would require 43 more distinct stations. A mirror can improve reachability but shares infrastructure with the original. Neither an address nor a language label proves that the viewer can receive a channel.

- [Persian directory review](FARSI29.md) describes the evidence for the three new stations and ten additional addresses.
- [Sports and nature review](SPORT29.md) covers five additional paths. National Geographic still has no verified direct feed.
- [GEM playback](GEM29.md) covers both 120-second Android runs, slow starts, and the unresolved interlaced backups. No additional progressive GEM feed passed review.

## Runtime changes

The two affected GEM primaries have a longer initial load budget. When there is evidence that data is arriving, playback can continue preparing once for six more seconds. Other streams retain the previous startup budget. Media3 may try a second installed decoder on initialization failure. On Android 10 or later, an eligible hardware AVC decoder can qualify an unproven interlaced backup for a last-resort attempt. A rejected trial is suppressed for up to 24 hours within the bounded device history. Manual testing remains available. Disabling history turns off these automatic trials.

There is no new library, permission, service, activity or server requirement. The host integration uses the tagged Live sources and assets together and supplies live_version 0.29.0. The emulator activity remains confined to explicitly enabled debug builds.

## Developer checks

- The directory job reads static [Irani Live](https://www.irani.live/live-channels/) TV buttons in addition to existing lists. It ignores radio labels. No JavaScript or embedded player is run. The report counts unique and shared candidate addresses and station matches by directory using up to eight recorded attributions per address. Every lead still requires review.
- The metadata job tracks up to 60 half-day slots. The route ledger stores advancing and observed slots in that order for one, seven and thirty days. Unobserved slots are missing evidence. Shorter histories gradually fill after the upgrade. A cache reset can erase observations.
- Completed local probes can be imported with the [existing ledger command](STATUS28.md). The latest diagnostic includes the Android API, decoder, video MIME type, AVC frame-only flag when available, audio and caption language tags, startup time, frame gaps, stalls and error codes. For AVC, false permits interlaced coding. The probe does not infer the language from audio or store media. A failed test cannot replace the last successful playback timestamp.
- The rolling checks, source research and debug probes run outside the release APK. No diagnostics are uploaded by the Android player.
