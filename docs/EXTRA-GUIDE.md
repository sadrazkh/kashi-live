# Personal XMLTV supplements

Kashi Live 0.7.0 accepts up to three distinct direct public HTTPS links to XMLTV guides. Separate them with spaces or newlines. Use a trusted source that allows on-device schedule retrieval. A typical shape is `https://example.org/guides/fa.xml.gz`. The example is illustrative. The app starts with an empty list.

Use paths ending in `.xml`, `.xml.gz`, `.xmltv` or `.xmltv.gz`. The app normalizes host names and the standard port, removes duplicates and checks the whole list before replacing the previous configuration. It rejects IP literals, local host suffixes, credentials, nonstandard ports, redirects, query parameters, fragments, escaped paths and common secret-bearing path patterns. Avoid private links and tokenized URLs. Never place a password or subscription key in a path.

The URL list resides in private app preferences. Each selected provider can see the box's public address, request time and requested path. The app sends no viewing history or channel search to these hosts. By default it checks for non-public address resolutions before opening the HTTPS connection. With [proxy-side DNS](INTEGRATION.md), the proxy must perform that check. This check cannot guarantee that a hostname will never change address. Select only providers you trust.

## Updates and storage

Foreground updates run through the existing guide controls. Disabled automatic updates prevent regular retrieval. An explicit manual refresh bypasses the timer. Personal sources run one at a time with 3.5-second connect and 4.5-second read timeouts and a cooperative 15-second limit per source. An ongoing read can take until its timeout to stop. Existing import limits apply, including 4 MiB for a transfer and 16 MiB for expanded gzip data.

Each slot has its own database and retry time. Successful updates wait six hours, failures one hour. XMLTV identifiers and unambiguous names use the existing station map. A failed or stale refresh leaves the prior snapshot intact. A changed or removed slot drops its old snapshot, including when URLs change order. Submit an empty list to remove all three. Imported manual guides remain separate. Personal data shares the automatic guide storage limit and can be evicted.

## Verification

`ExtraGuideTest` uses synthetic responses to check atomic configuration validation, duplicate handling, cooldowns, cancellation, cleanup and preservation of a previous successful snapshot when one server fails.

The public [FreeEPG Iran listing](https://www.free-epg.de/countries/ir) was checked against its direct `/api/epg/ir.xml.gz` export on December 27, 2026. The returned XMLTV payload had only three channel identifiers and 118 entries. None provided a confirmed match to the Persian-tagged catalog. Older community files had expired in June. These checks yielded no additional default Persian listings. A personal source can expand coverage only when it contains fresh data for matching stations.
