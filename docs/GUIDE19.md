# Persian listings in 0.19.0

The [local check](guide-0.19.csv) compares all inputs at 06:38:18 UTC on December 29, 2026. Each station must have at least one valid interval overlapping the coming 24 hours. One unique ID is counted per service. Listing totals include up to 72 hours.

| Input | Stations in 24 h | Current and later | Listings | Compressed bytes |
| --- | ---: | ---: | ---: | ---: |
| Automatic sources only | 57 | 31 | 2,294 | 33,643 |
| Merged with reviewed and unexpired prior entries | 58 | 34 | 2,391 | 37,484 |
| Previous public file at the same instant | 55 | 31 | 1,825 | 31,357 |

[Qazvin](PROVINCIAL19.md) and [Persiana Asia](SATELLITE19.md) are new automatic readers. Tamasha was also available locally. Provider availability varies between network locations and times. A successful parse today does not guarantee tomorrow's card will be readable. The publisher now reports empty or failed readers, changes in station IDs since the previous publication even within the same four-hour slot, and progress toward 81. Dropped stations may simply reflect a schedule expiring. Review the corresponding logs and source layout before adjusting a parser.

At this local measurement 24 further services were needed to reach 81 automatically. The seven-day requirement also needs all 42 successive windows above 80. No dated card was shifted into another day. Automatic coverage excludes manual transcriptions and rows from previous publications. Checks run on the existing GitHub workflow. Android receives the same compact XMLTV format and needs no OCR dependency or dedicated server.
