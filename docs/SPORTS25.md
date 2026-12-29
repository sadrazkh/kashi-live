# Sports discovery in 0.25

The [Free-TV country playlists](https://github.com/Free-TV/IPTV/tree/master/playlists) yielded 15 sports-related rows from the readable inputs. Ten remained after name and URL comparison. Two further entries were filtered by the existing ID and exclusion checks.

The remaining four HLS listings were checked twice with a 20-second interval between rounds. Both rounds returned HTTP 403 for Top Calcio 24 (Italy), a certificate verification failure for DeporTV (Argentina), HTTP 302 for Deportes13 (Chile), and HTTP 400 for Racing.com (Australia). The Italian path also refers to Telelombardia, so its identity requires confirmation. The four Greek ERT Sports entries used DASH. A separate manifest check returned HTTP 307 for each.

No redirect was followed and no media was fetched. None of these routes showed direct, advancing playback evidence on the test network. No new entry was admitted from this batch. Results are network-specific.
