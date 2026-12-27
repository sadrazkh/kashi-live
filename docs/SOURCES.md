# Source selection on the box

A fresh channel request first applies [manual link updates](REFRESH.md) and the requested language. The catalog worker then ranks only the slots sharing the first source's language and feed. This keeps other editions in place and binds the picker and player to the same order. Selecting a source manually puts it first even during a cooldown. Retry uses that selection. No learning operation adds links, probes channels or starts a service.

## Learning rules

- The visible player records outcomes only when another distinct URL exists in the same feed and language.
- Ten uninterrupted seconds of playback after a rendered frame earn priority for 24 hours. More recent successes rank first. A subsequent qualifying failure replaces the success.
- An HTTP status error, invalid HTTP content type or malformed or unsupported manifest lowers priority for five minutes. Sources stay selectable. Unknown sources keep catalog order ahead of cooling sources.
- Offline detection, transport errors, timeouts, live-window drift, decoder errors, pausing, switching and closing do not penalize an endpoint. A clock rollback invalidates future timestamps for ranking.
- Learning takes effect on the next channel request. Recovery still has one shared 12-second budget per outage, at most one quick retry and up to two alternatives in the same edition and language. Real network conditions and provider restrictions can still prevent playback.

## Local privacy and limits

The private store holds at most 96 entries. Each entry consists of a truncated SHA-256 fingerprint of the language, feed and URL plus a signed timestamp for the latest outcome. A known catalog could be used to match a fingerprint. Treat this information as local viewing data. The store contains no raw addresses, channel names or queries. Expired outcomes are ignored on read and pruned on a later write. Clearing history or disabling it removes the store's contents. Disabled history prevents both learning and ranking.

To check on a box, choose an alternate in the same edition, keep video playing for at least ten seconds and reopen the channel. Verify the preferred choice, override manually, then clear history and check the default order. Repeat with Wi-Fi disconnected and reconnected. No outage should cause the app to switch language automatically.
