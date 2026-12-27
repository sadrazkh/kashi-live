# Satellite schedules in 0.6.0

The adapter requests two Tehran calendar days from the public [iFilm 2 schedule](https://fa2.ifilmtv.ir/Schedule) and [VOA Persian TV schedule](https://ir.voanews.com/schedule/tv/86). It contacts each provider directly over HTTPS. Providers can see the requesting IP address and calendar date. The adapter does not send search queries, favorite IDs or viewing history. It does not load videos, images or scripts.

The iFilm 2 day endpoint supplies a per-programme Unix timestamp in milliseconds and a local Time field. The site's alternate GMT_Time field is displayed as Kabul time. The parser checks the timestamp against the requested Tehran day and start time and infers the end from the next listed start up to three hours apart. A show without a closing boundary is omitted. VOA provides both ends of the broadcast. The selected Gregorian date must match the requested day. A previous evening broadcast carried into the day and repeated across pages is counted only once. Both sources currently use Tehran local time at UTC+03:30. Review this assumption if civil time rules change.

Requests run serially, up to four responses of 192 KiB each. Each response accepts up to 96 slots. The cooperative deadline is 16 seconds plus the completion time of an in-flight operation. A failed page does not block the other provider. The shared XMLTV importer applies the device profile and storage limits. Successful batches wait six hours. Unsuccessful attempts wait one hour. Manual refresh can bypass those intervals.

## Verification and limits

The December 27 and 28, 2026 samples contained 24 iFilm 2 starts and eight VOA entries per day, including a repeated overnight event. The optional replay uses a December 27 noon UTC clock. Set `KASHI_SATELLITE_DIR` to a directory containing the two dates in `sat6-filmfa2.txt`, `sat6-fa2tomorrow.txt`, `sat6-voa.txt` and `sat6-voa2.txt`, respectively. No downloaded pages ship with the app.

The separate [Persiana adapter](PERSIANA.md) still processes the broadcaster's published dates. Its December 27 response remained empty during this check. The primary iFilm site also returned empty day lists in the sample. The iFilm 2 schedule must never be assigned to that channel. The checks did not establish a dependable dated, machine-readable schedule for BBC Persian, AVA or MBC Persia. Review provider terms and permissions before public deployment.
