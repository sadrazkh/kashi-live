# Reviewed channel updates

The APK remains the complete offline starting point. The [publisher](../.github/workflows/lineup.yml) combines the existing [Persian supplement](../tools/reviewed9.json) and a [reviewed list](../tools/daily22.json) on changes to the publisher inputs on main or manual dispatch. The first publication contains 24 previously known stations and six new services in 5,154 bytes. They bring a standard 0.22 installation to 6,738 stations after sync. The 101 new IDs in the APK exclude these six. The feed is a small cumulative supplement, so retiring an optional entry removes it on the next successful install.

## Adding a station

Verify the station, country, language, rights exclusions, duplicate titles and direct HLS playback path before editing daily22.json. Keep evidence in the release notes. The publisher validates syntax, ID, URL, title, host and size against the bundled catalog. It makes no network requests for streams. Review is manual. Publication and delivery are automatic. A new provider outside the approved families requires client support. When promoting an entry into the next APK, maintain a compatible update path for earlier clients.

Run the following checks from the project root.

~~~sh
python -B -m unittest discover -s tools -p 'test_*.py'
python -B tools/lineup22.py channels.json
./gradlew testDebugUnitTest assemblePreview
~~~

## On the box

Live requests [channels.json](https://raw.githubusercontent.com/sadrazkh/kashi-live/lineup-v1/channels.json) during the existing unmetered foreground refresh. Successful checks wait 24 hours and errors wait one hour. A forced refresh skips the conditional request. After a successful response the client retains an ETag for the installed catalog generation when the server supplies one. A 304 skips the body. A matching SHA-256 skips rebuilding. The client reads at most 65,536 bytes and accepts up to 200 rows.

A changed file is applied to a fresh copy of the APK database in one SQLite transaction. Readers can finish with the old copy. Invalid data or cancellation preserves the prior catalog. Reset restores the bundled version. A valid new supplement becomes visible on an idle grid. This mechanism has no boot service, separate server, WebView or on-device crawler. A device that never opens Live does not update while idle.

## Daily discovery

A separate [read-only job](../.github/workflows/discovery.yml) compares [public directory metadata](https://iptv-org.github.io/api/) against both the packaged and daily lists. The seven-day artifact records potential new station IDs and alternate hostnames for review. It excludes closed, blocked, adult and known URL entries. No candidate stream is contacted or promoted by this job. A candidate may be a duplicate, a different edition or an unavailable station.
