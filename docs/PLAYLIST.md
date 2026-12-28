# Personal playlists

Use the document picker to open a UTF-8 M3U file containing public HTTPS links you are authorized to watch. Choose a trusted file. Import reads the document locally. It never retrieves manifests, logos or remote guide references. Playback contacts the selected provider. The app retains a private SQLite snapshot outside Android backup. Clearing it leaves the original document untouched.

## Online list in 0.17.0

In **تنظیمات** open **فهرست و جدول پخش**, enter one trusted public HTTPS address ending in .m3u or .m3u8, then select **دریافت و ذخیره**. The source must contain a channel list. Never paste passwords, session URLs, subscription keys or tokens. Credentials, queries, fragments, redirects, local destinations, unusual ports and sensitive path patterns are rejected. The provider sees ordinary connection metadata. The client uses the existing proxy and DNS policy.

The client downloads at most 4 MiB to a temporary cache file before parsing. Only a successful import installs the address and its managed rows into a private snapshot. Updating the same list or changing the address preserves locally imported URLs. A valid partial list can remove missing managed entries. A malformed or empty update retains the previous file. Use **قطع اتصال** to remove the address and its managed rows. Replacing or clearing the entire personal playlist also disconnects it.

Automatic checks are eligible every six hours during foreground browsing with updates enabled on an unmetered connection. A failed download normally delays another attempt by one hour. Use the save button for a manual refresh. Personal matches precede catalog matches in plain unfiltered text search. Guide matching uses the existing tvg-id mapping. No remote logos, credentials or DRM licenses are fetched from playlist directives.

## Adding and replacing lists

Open **تنظیمات** → **فهرست و جدول پخش** and select **انتخاب فایل M3U**. Use **افزودن فایل M3U** for each additional file. Existing entries keep their titles, groups, guide IDs, favorites and order. New links appear at the end of **فهرست من** in file order. The import message counts only new links. A file containing only previously imported links leaves the saved list unchanged.

To start over, use **جایگزینی فهرست** and choose a complete replacement file. To clear the whole personal list, choose **حذف** in the playlist row and confirm. Import your XMLTV file after adding the channels so the guide importer can match all their IDs. A new XMLTV import still replaces the previous guide.

## Optional catalog alternatives

In **فهرست و جدول پخش**, focus **منبع جایگزین از فهرست من** and press OK to switch between **خاموش** (off, the default) and **روشن** (on). This setting persists across imports. Enable it only for trusted lists. Playback can then contact a matching personal stream automatically when another source fails.

Use the exact, case-sensitive catalog ID as the entry's `tvg-id`, for example `tvg-id="GEMFit.tr"`. Titles and groups never establish a match. The catalog must already supply a source and all its sources must share one feed and language. Matching HTTPS HLS and DASH links are appended in import order, skipping duplicate URLs, up to five sources total. No quality is inferred. Recording still requires a supported HLS source.

The next source lookup uses the latest saved list. Replacing or clearing the list removes old alternatives. Switching the option off keeps the personal channels available separately.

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

## GEM identifiers

In a trusted playlist, use the exact value in the second column as the tvg-id attribute. GEM Food and GEM Food 2 have separate identities. The viewer supplies the authorized stream URLs.

| Channel | Guide ID |
| --- | --- |
| GEM Bollywood | `GEMBollywood.tr` |
| GEM Classic | `GEMClassic.tr` |
| GEM Comedy | `GEMComedy.tr` |
| GEM Entertainment | `GEMEntertainment.tr` |
| GEM Film | `GEMFilm.tr` |
| GEM Fit | `GEMFit.tr` |
| GEM Food | `GEMFood.tr` |
| GEM Food 2 | `GEMFood2.tr` |
| GEM Junior | `GEMJunior.tr` |
| GEM Kids | `GEMKids.tr` |
| GEM Life | `GEMLife.tr` |
| GEM Nature | `GEMNature.tr` |
| GEM Pixel | `GEMPixel.tr` |

## Reviewing personal matches

Open the import screen after loading a trusted M3U. Select تطبیق نام‌ها to compare normalized Persian and English station names locally, including simple quality and TV suffixes. The dialog displays at most 200 suggestions with the destination station, ID and source hostname. Verify the edition and host before selecting a row. A playlist item can belong to one selected station. Saving a selection also enables the existing exact-ID fallback feature. Disable personal alternatives to stop using both kinds of links. Replacing or clearing the playlist clears name approvals.

The existing public HTTPS URL checks, five-source limit, single-edition requirement and playback health checks remain in force. A name match alone cannot verify a stream. Local approvals never modify the public list.
