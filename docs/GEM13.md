# Timetable review and GEM links in 0.13

## Dated programme data

The publisher combines the reviewed data with other programme sources and retains valid previous intervals in gaps. The app reads the existing compressed feed. No schedule cards, image processing code or credentials ship in the app. No dedicated server is required.

The [GEM Group weekly cards](https://t.me/gemtvhub/22145) and [Pixel cards](https://t.me/gemtvhub/22149) supply the [dated Tehran starts](../tools/gem13.json) for Food, Food 2, Nature, Bollywood and Pixel. The December 25 publication covers dates between December 26, 2026 and January 1, 2027 with different start and end dates per card. Include explicit daily repeats where unambiguous. Omit gaps over an hour and unbounded final events. A null entry marks only a known boundary. Do not map GEM TV, Drama, Series, River or Rubix to different stations.

The [Persiana daily cards](https://t.me/Persianatv/77718) and [additional listings](https://t.me/Persianatv/77722) contain 13 matching stations for December 29. Five [December 28](https://t.me/Persianatv/77700) evening intervals were still usable during collection. The [review file](../tools/persiana13.json) records each source post. Use the large printed Tehran starts and the next main start on the same card day. Omit intervals over three hours, ambiguous boundaries, repeats and the last unbounded programme. Exclude Asia and Global without exact catalog matches. Keep the [direct adapter](PERSIANA.md) for dated JSON when available.

## Updating the cards

As of 0.14 the [read-only draft job](../.github/workflows/gem-review.yml) runs on manual dispatch for both providers. Routine extraction runs in the guide publisher. It runs Tesseract with English and Persian data on temporary runners. Reports contain post references, hashes and draft text for at most 24 images per provider. Download failures are recorded per card. Reports expire after seven days. The card parser was exercised on public HTML, including 16 GEM album images and 21 Persiana schedule image candidates. The hosted OCR job still needs a live run.

Compare the date, station, title, weekday rule, clock and any repeated starts against the original image. Update the two JSON files only after review. Run python -B -m unittest discover -s tools locally. Committing a data change triggers the normal publisher. Past dates cannot roll forward automatically. Neither OCR output nor personal links are accepted by the publisher as programme data.

## Playback review

At 19:13 UTC on December 28 all 13 reviewed GEM media playlists advanced between checks. The monitor never downloads video. The [Jawal TV Food page](https://jawaltv.com/online/persian/watch/tv/gemfood.php) led to a 403 response. Additional directory results used the same host, relays or token-bearing links. The [previous review](GEM11.md) still applies. There is no verified independent public GEM backup. Personal links require opt-in and are excluded from catalog counts.
