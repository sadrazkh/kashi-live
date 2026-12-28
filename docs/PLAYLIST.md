# Personal playlists

Use the document picker to open a UTF-8 M3U file containing public HTTPS links you are authorized to watch. Choose a trusted file. Import reads the document locally. It never retrieves manifests, logos or remote guide references. Playback contacts the selected provider. The app retains a private SQLite snapshot outside Android backup. Clearing it leaves the original document untouched.

## Adding and replacing lists

Open **تنظیمات** → **فهرست و جدول پخش** and select **انتخاب فایل M3U**. Use **افزودن فایل M3U** for each additional file. Existing entries keep their titles, groups, guide IDs, favorites and order. New links appear at the end of **فهرست من** in file order. The import message counts only new links. A file containing only previously imported links leaves the saved list unchanged.

To start over, use **جایگزینی فهرست** and choose a complete replacement file. To clear the whole personal list, choose **حذف** in the playlist row and confirm. Import your XMLTV file after adding the channels so the guide importer can match all their IDs. A new XMLTV import still replaces the previous guide.

## Example

```text
#EXTM3U
#EXTINF:-1 tvg-id="Example.ir" group-title="News",Example TV
https://tv.example.org/live/index.m3u8
```

The example address is illustrative. The display title follows the comma outside quotes. The parser accepts double-quoted `tvg-id`, `group-title` and `tvg-name` attributes and the `#EXTGRP` directive. A bare link uses its hostname for display. Search matches normalized channel names or group labels. Each distinct accepted URL creates one entry in file order. Duplicate links retain the first accepted name. The `m3u:` identifier derives from the URL, so a rename preserves the saved reference and a changed URL creates a new identity.

## Import policy

- Accept ordinary HTTPS URLs ending in `.m3u8` or `.mpd`, using DNS-style hostnames and the default HTTPS port. Skip IP literals, common local suffixes, embedded user information, queries, fragments, encoded paths, credential markers and entries with custom request options. A URL alone cannot prove public reachability or identify every secret embedded in a path. Never import private account links.
- Reject HLS media or variant manifests as input. Only channel lists should be imported. Unsupported links in a mixed list are skipped. At least one eligible entry must remain.
- Each file is limited to 4 MiB, 40,000 nonempty lines, 4,096 characters per line and 10,000 candidate links. The combined list can hold 10,000 distinct links. The app copies the current snapshot on disk for a merge or starts a new database for replacement. It streams rows into the staging database in one transaction and publishes the result atomically. Cancellation, malformed UTF-8, an incomplete final metadata record, a limit violation or a file without eligible links preserves the previous snapshot.
- Membership of the bundled catalog, source refresh and provider availability are independent of personal imports. Local channels retain the source supplied in the file.
