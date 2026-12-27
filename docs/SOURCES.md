# Source selection on the box

A fresh channel request first applies [link updates](REFRESH.md) and the requested language. The catalog worker then ranks only the slots sharing the first source's language and feed. This keeps other editions in place and binds the picker and player to the same order. Selecting a source manually puts it first even during a cooldown. Retry uses that selection. No learning operation adds links, probes channels or starts a service.

## Learning rules

- The visible player records an outcome even for a single source, allowing a recent-success indicator for channels with no alternatives. A recent success says nothing about the network's current availability.
- Ten uninterrupted seconds with recent video counter progress or playing audio on an audio-only stream earn priority for 24 hours. A qualifying endpoint failure replaces the success.
- The local ordering favors faster startup, fewer mid-stream buffering events and less total buffering on the last sustained attempt. One point accrues per 100 ms of startup (up to 12 seconds), per 100 ms of rebuffering (up to 24 seconds) and 50 per interruption (up to eight). Each point reduces ranking by the equivalent of ten minutes of age. The deduction is only for sorting. No penalty changes the 24-hour expiry.
- An HTTP status error, invalid HTTP content type or malformed or unsupported manifest lowers priority for five minutes. Sources stay selectable. Unknown sources keep catalog order ahead of cooling sources.
- Offline detection, transport errors, timeouts, live-window drift, decoder errors, pausing, switching and closing do not penalize an endpoint. A clock rollback invalidates future timestamps for ranking.
- Learning takes effect on the next channel request. Recovery still has one shared 12-second budget per outage, at most one quick retry and up to four alternatives in the same edition and language. Real network conditions and provider restrictions can still prevent playback.

## Playback controls and recovery

A visible surface with selected video and a rendered frame is sampled every two seconds while actively playing. Media3 decoder counters track rendered buffers even during a static shot. Eight seconds without progress trigger an attempted quality reduction and normal bounded recovery. The detection interval precedes the recovery budget. Missing counters, a hidden or invalid surface and audio-only media disable detection. Pause, close, suppression and rebuffering clear the observation window. Very sparse video and unusual hardware counters require on-box checks.

On video rebuffering, a temporary quality ceiling one step below the current resolution or selected cap is requested. The visible user's preference remains saved. The ceiling resets after 30 seconds of sustained playback with frame progress, on an explicit quality selection, manual retry or channel change. A fixed rendition can exceed the cap. Automatic failover retains the reduced cap. The reported dimensions come from Media3's video size event.

The visible engine retains a single player and uses the device profile's buffer byte target. Platform decoder and other app allocations are separate. For a device check, observe actual resolution during a bandwidth drop and recovery, pause longer than ten seconds, leave the app during playback and verify that no unwanted reconnect occurs.

## Preferred source and local failure reports

The source picker shows the active index, source count and last qualifying success time for the active URL. The time is local and expires after 24 hours. **اولویت دادن** saves the active choice for a matching language and edition. **لغو اولویت** restores learned ranking. A failed URL loses priority during its cooldown even if pinned.

**گزارش خرابی** removes the active source's pin and gives it a five-minute cooldown. The player attempts another source of the same edition and language where possible. There is no external report. With history off a manual switch can still occur, but pins and outcomes are disabled. A separate private preference file holds at most 96 channel and source fingerprint pairs. Clearing or disabling history removes these pairs.

## Local privacy and limits

The private store holds at most 96 entries. Each entry consists of a truncated SHA-256 fingerprint of the language, feed and URL plus one packed integer containing a signed timestamp and a bounded quality cost. Earlier timestamp-only results remain readable. A known catalog could be used to match a fingerprint. Treat this information as local viewing data. The store contains no raw addresses, channel names or queries. Expired outcomes are ignored on read and pruned on a later write. Clearing history or disabling it removes the store's contents. Disabled history prevents both learning and ranking.

To check on a box, choose an alternate in the same edition, keep video playing for at least ten seconds and reopen the channel. Verify the preferred choice, override manually, then clear history and check the default order. Repeat with Wi-Fi disconnected and reconnected. No outage should cause the app to switch language automatically.
