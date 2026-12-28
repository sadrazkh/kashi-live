# 0.10.0 checkpoint

Unreleased local work on top of v0.9.0. The five-hour quota reached 10% remaining. Do not tag this checkpoint.

- Direct collectors in tools/domestic10.py and tools/satellite10.py expose collect(now_epoch_seconds) yielding (catalog_id, start, end, title). Observed 13 domestic and three satellite channels in separate checks. No verified GEM alternatives or current GEM schedule. No 81-station result.
- Added 15 alternate URLs to backups.tsv with offline build and replay checks. Verify playback on hardware. The old IRIB extractor showed Tehran air times labelled UTC and was retired from automatic checks.
- Android has multi-source guide slots, a conditional guide-v1/fa.xml.gz URL, route-specific health and interrupted recording state. The GitHub guide publisher is still missing. Wire collectors into tools/static_feed.py helpers, validate data and publish separately from main every six hours. Verify client fallback and cache behaviour.
- The local build and isolated Media3 compatibility compile were started. Inspect ../../work/v10main.log and ../../work/v10compat.log and rerun as needed. Check full test suite, current coverage, documentation, size and signature before publishing. No host changes.
