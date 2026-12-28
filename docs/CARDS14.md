# Persiana card fallback

The publisher invokes the [collector](../tools/cards14.py) after reviewed data. Enable KASHI_OCR=1 on the collector job with Pillow, tesserocr 2.13.0 and Tesseract English and Persian language data. Tests run without these optional packages. No Android or host change is required.

Read up to three [public broadcaster pages](https://t.me/s/Persianatv). Only the first photo in the newest matching post for each station and day qualifies. Require publication in the past 48 hours, an exact Iranian date and weekday for today or tomorrow, a known station name, a matching 640 by 800 layout and footer colour, and matching English month and day. Fetch public JPEGs only from restricted Telegram CDN hosts with redirects disabled. The outer loop stops starting new cards after 105 seconds.

Use the large clock column. Each field requires identical results from two image scales and thresholds, each scoring at least 78 mean OCR confidence. Require at least three readable clocks in increasing order. Only adjacent starts establish boundaries, with a maximum duration of three hours. Skip uncertain titles, small repeats, missing boundaries and final events. The fallback may preserve a printed English title. Two OCR passes can agree on the same mistake. Audit against the publisher's original images when the visual template changes.

On the initial December 29, 2026 image replay, 13 primary cards yielded 23 intervals across nine stations. All overlap the manually reviewed day. No coverage increase is inferred. The test used the earlier downloaded public cards with local OCR and did not exercise the hosted workflow. Run python -B tools/test_cards14.py for synthetic offline checks.

## GEM date renewal

The [GEM reader](../tools/gemauto14.py) uses the same opt-in environment. It accepts [official weekly albums](https://t.me/s/gemtvhub) posted on Friday in Tehran within the last eight days. Up to three pages and 24 images are considered. The reader stops starting new cards after 85 seconds.

A SHA-256 checksum of the full grayscale schedule area must equal the reviewed image checksum. A second checksum binds the corresponding reviewed station mapping. Tesseract must independently read the printed Saturday and Friday day numbers and ending English month at two scales with confidence at least 80. The publication date determines the expected week including year rollover. Recompression, changed images, newly printed titles, shifted dates or layout changes may require manual review. No image ships with the app.

The three reference cards matched on local replay. At 22:00 Tehran on December 28 the 72-hour window yielded 72 Food, 72 Food 2 and 51 Nature intervals already in the reviewed data. A new week requires a new dated matching card. Run python -B tools/test_gemauto14.py for offline checks.
