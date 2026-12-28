# Persiana image reading in 0.15

The publisher accepts up to three consecutive images from one dated Persiana bulletin. Each image must carry the matching English calendar date and the expected channel layout and footer colour. Adjacent, readable, increasing main starts can now bound programmes across page breaks. Missing pages never bridge to later pages. Ambiguous duplicate terminal starts are discarded together. No repeat clock or inferred duration fills missing data.

The reader can retry a failed clock or footer with a tighter crop. Iranian, Podcast and Voyage have Persian-only title layouts. For these, two distinct mask and scale passes must agree after normalizing Arabic kaf and yeh. Each pass still requires a minimum mean confidence of 78. This method can miss shows and cannot rule out identical OCR errors. The device requires no new dependencies.

## Local replay

The December 29, 2026 replay used 15 public schedule images across 13 matching stations. At 22:00 Tehran on December 28, extraction produced 32 intervals spanning all 13 stations, compared with 23 across nine in the previous replay. All 32 start and end pairs agreed with the [reviewed main starts](../tools/persiana13.json). Four more stations supplied at least one interval in the replay, including Comedy, Iranian, Podcast and Voyage. These programme counts overlap the reviewed data and do not establish future availability. Verify the clean feed again after dates roll over.

Run python -B tools/test_cards14.py for offline checks. See [publisher setup](CARDS14.md) for the unchanged dependency and input limits. The earlier first-photo restriction no longer applies.
