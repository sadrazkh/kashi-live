# Satellite schedules in 0.8.0

The [BBC Persian schedule](https://wspartners.bbc.com/schedules/bbc_persian_tv/day/2026-12-27) is read using the public BBC Partners dayBroadcasts query for today and tomorrow UTC. A fixed channel identifier and calendar date are sent via HTTPS POST to the BBC. Programme brands and UTC transmission instants come from the broadcast rows. Episode titles can contain earlier transmission dates and never determine airtime. Off-air records and wrong-day starts are ignored.

The [SAT-7 PARS schedule](https://sat7pars.com/Page/Broad-cast-schedule) uses the active Gregorian date on the provider's default page. Its unpersonalized clock matched UTC in two independent live-marker observations on December 27. A timezone or layout change at the provider could invalidate this assumption. Each start is paired with its following boundary up to three hours away, including a possible midnight crossing. No final duration is invented. Only the current UTC day is requested.

The adapter requests two Tehran calendar days from the public [iFilm 2 schedule](https://fa2.ifilmtv.ir/Schedule) and [VOA Persian TV schedule](https://ir.voanews.com/schedule/tv/86). It contacts each provider directly over HTTPS. Providers can see the requesting IP address and calendar date. The adapter does not send search queries, favorite IDs or viewing history. It does not load videos, images or scripts.

The iFilm 2 day endpoint supplies a per-programme Unix timestamp in milliseconds and a local Time field. The site's alternate GMT_Time field is displayed as Kabul time. The parser checks the timestamp against the requested Tehran day and start time and infers the end from the next listed start up to three hours apart. A show without a closing boundary is omitted. VOA provides both ends of the broadcast. The selected Gregorian date must match the requested day. A previous evening broadcast carried into the day and repeated across pages is counted only once. Both sources currently use Tehran local time at UTC+03:30. Review this assumption if civil time rules change.

Requests run serially, up to seven responses of 192 KiB each. Each response accepts up to 96 slots. The deadline for starting another request is 22 seconds. In-flight requests can outlast that window. A failed page does not block the other provider. The shared XMLTV importer applies the device profile and storage limits. Successful batches wait six hours. Unsuccessful attempts wait one hour. Manual refresh can bypass those intervals.

## Verification and limits

The December 27 and 28, 2026 samples contained 24 iFilm 2 starts and eight VOA entries per day, including a repeated overnight event. The optional replay uses a December 27 noon UTC clock. Set `KASHI_SATELLITE_DIR` to a directory containing the two dates in `sat6-filmfa2.txt`, `sat6-fa2tomorrow.txt`, `sat6-voa.txt` and `sat6-voa2.txt`, respectively. No downloaded pages ship with the app.

Optional replay of the new feeds uses `sat8-sat.txt` for December 27 and `sat8-broadcast27.txt` and `sat8-broadcast28.txt` for the corresponding BBC days in the same folder. The BBC files had 36 and 38 input records, respectively. The SAT-7 page carried 40 starts including boundary entries.

The separate [Persiana adapter](PERSIANA.md) still processes the broadcaster's published dates. Its December 27 response remained empty during this check. The primary iFilm site also returned empty day lists in the sample. The iFilm 2 schedule must never be assigned to that channel. The checks did not establish a dependable dated, machine-readable schedule for AVA or MBC Persia. Review provider terms and permissions before public deployment.
