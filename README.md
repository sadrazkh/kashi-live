# Kashi Live

Kashi Live is a standalone, Persian-first live TV client for Android boxes. The viewer launches it from Kashi TV or the system app list. The app has no Home role or embedded browser. Boot restores future alarms without launching a screen. A foreground service runs during user-requested recording. Package ID is `ir.kashi.live`.

![Kashi Live home rendered from native Android views](docs/screenshots/home.png)

[Search results](docs/screenshots/search.png) · [On-screen keyboard](docs/screenshots/keyboard.png)

There is also a version for [Samsung and LG TVs](docs/SMART-TV.md), made from the same channels.

## First run

Install the preview APK on an Android 8.0+ box. In Kashi, open the apps list, select **کاشی لایو** and optionally pin the app to a tile. No change to Kashi TV is required. Open the search field to use the built-in keyboard, or focus the editable field and send text through the existing paired Kashi phone. Down selects the first card. OK starts playback. The results page and the search text are retained while viewing a stream.

During playback, Up and Down change channels. Press OK or tap the picture to show controls. Select the source picker for alternate feeds, including languages and resolutions when available. Back closes the source selector, controls and player in order. Back from browsing clears a query or filter before exiting. Home leaves playback and releases the player.

## Version 0.32.1 preview

Playback comes back by itself after an internet outage, also while the Wi-Fi or a VPN stays connected. A channel that was playing is tried again for about a quarter of an hour. [How and how long](docs/BACKUPS.md#coming-back-after-an-outage). The catalog is that of 0.32.0. The Samsung and LG app does not have this yet.

## Version 0.32.0 preview

The [catalog update](docs/STATUS32.md) includes 41 new stations and 17 additional addresses. Open Channel categories and select New channels. The total is 6,825 stations with 259 tagged Persian. The discovery job now groups unassigned international feeds for review.

## Version 0.31.0 preview

- Channel categories now includes a combined Persian, Dari and Tajik filter. The union contains 288 stations. The [Persian count](docs/FARSI31.md) remains 259.
- The player detects both silent video freezes and sustained low frame rates on the two [GEM backup paths](docs/GEM31.md). When an equivalent working route is available it can switch back automatically.
- The catalog contains 6,784 stations and 9,830 addresses. [Ocean Vibes and two documentary alternatives](docs/NATURE31.md) passed playlist checks. No direct National Geographic feed qualified.
- [Update and test notes](docs/STATUS31.md) cover discovery, reviewed delivery, compatibility and limitations.

## Version 0.30.0 preview

- Press OK and choose Quality to inspect the current picture and select a supported height. Save a channel exception or change the default. [Playback and test instructions](docs/STATUS30.md) explain automatic selection, data saver and usage estimates.
- The catalog has 6,783 stations, including 259 tagged Persian. [Nima TV 24](docs/FARSI30.md), six [GEM mirrors](docs/GEM30.md) and one [sports alternate](docs/SPORT30.md) were added. GEM Food 2 and Kids still lack verified progressive alternatives. No direct National Geographic feed passed review.
- No new runtime libraries, components, permissions or servers. The debug test generator and media stay out of the preview.

## Version 0.29.0 preview

- [Three arrivals](docs/FARSI29.md) bring the catalog to 6,782 stations including 258 tagged Persian. Ten Persian and five [sports and nature](docs/SPORT29.md) paths supplement existing or newly added stations.
- [GEM Food 2 and Kids](docs/GEM29.md) each played for two minutes at 720p in the Android 14 emulator. Their interlaced fallback paths remain device-dependent. Direct National Geographic playback remains unverified.
- [Release notes](docs/STATUS29.md) cover decoder selection, source reviews and 30-day playlist observations. No new runtime dependencies, permissions or components.

## Version 0.28.0 preview

- [Nine arrivals](docs/FARSI28.md) bring the catalog to 6,779 stations including 255 tagged Persian. Three [sports alternatives](docs/SPORT28.md) increase the path count to 9,801.
- GEM Food 2 and Kids require a successful on-device test before their interlaced backups can enter automatic recovery. Manual testing remains available.
- [Release notes](docs/STATUS28.md) cover the reviewed path update, local rollback, development ledger and emulator checks. No additional Android dependencies or host callbacks.

## Version 0.27.0 preview

- 6,770 bundled stations, 9,789 paths in the database. Persian stays at 247 and sports at 291. The 16 extra paths cover [GEM](docs/GEM27.md), [Persian stations](docs/FARSI27.md) and [Stadium](docs/SPORT27.md). The most recent new stations remain in Arrivals.
- 108 Persian stations have multiple addresses for the same feed and language. This includes mirrors on shared infrastructure. ASports, PTV Sports and Ten Sports Pakistan now appear under Cricket.
- [Playback verification and discovery](docs/STATUS27.md). National Geographic still requires a personal stream.

## Version 0.26.0 preview

- 6,770 bundled stations with 9,773 catalog paths. The 247 Persian and 291 sports stations overlap. The 6 daily and 74 optional additions are separate.
- [GEM](docs/GEM26.md) now has 18 stations, including TV, Series, Drama, River and Rubix. Nine have an additional provider, including Fit and both Food channels. [Ekran Movies and Didaniha](docs/FARSI26.md) bring the Persian total with alternate paths to 96.
- [Four sports channels and one documentary service](docs/SPORT26.md) were added. National Geographic still requires a personal stream. [Discovery and playback notes](docs/STATUS26.md) describe what was verified.
- Use [the integration notes](docs/INTEGRATION.md) for host compatibility.

## Version 0.25.0 preview

- Open **New channels** for Futbol Network and AyM Sports. IRIB 3 and Varzesh have two additional paths in total. The APK includes 6,759 stations, with 241 Persian and 287 sports entries. With all four packs and daily additions the count reaches 6,839.
- [Weekly discovery and health reports](docs/STATUS25.md) add country playlists, station priorities, advertised track information and 24/48-hour sample counts. The documentary guide covers more regions. National Geographic UK and Wild UK still require matching personal streams. No independent GEM route was confirmed.

## Version 0.24.1 preview

This patch fixes the catalog input checksum that failed verification on GitHub for v0.24.0. The rebuilt database matches the committed line endings of farsi24.json. Channel IDs, playback URLs, search terms and user settings are unchanged. Integrators can update the Live submodule to v0.24.1 and set live_version to 0.24.1. There are no new Android dependencies, components or permissions.

## Version 0.24.0 preview

- The APK includes 6,757 stations with 241 tagged Persian and 285 tagged sports. Daily additions and all optional packs bring the total to 6,837. The five new IDs are Telewebion Sport 1 and [Ganj e Hozour 2–5](docs/FARSI24.md). Four existing stations gained a sports tag. [Two sports alternates](docs/SPORTS24.md) supplement existing stations.
- [Automatic discovery](docs/DISCOVERY24.md) now checks public lists, unassigned entries, linked playlist references and rotating samples of reviewed channels. Publication requires review. The [GEM report](docs/GEM24.md) covers 13 current and 20 missing stations. No independent GEM backup was confirmed.
- The guide includes selected English documentaries. For **National Geographic UK** or **Nat Geo Wild UK**, import an authorized M3U playlist with the matching edition. Refresh the guide after import. The UK listings do not provide live access. See [availability](docs/NATGEO24.md) and [matching rules](docs/DISCOVERY24.md).
- Automatic source selection takes observed picture height into account when startup and buffering are similar. Manual quality choices are respected.

## Version 0.23.0 preview

- Open **Settings → Channel packs**. Choose Europe (25), North America (39), Azerbaijan (2) or More countries (8), then select **Save and download**. Clearing a selection and saving removes only the optional additions on the next successful sync. Close settings to see the updated list. Automatic updates run during use on an unmetered connection when enabled. [Pack inventory](docs/PACKS23.md)
- The APK includes 6,752 stations, 236 tagged Persian and 280 tagged sports. Six daily additions and 74 optional stations bring the total to 6,832. This release adds 20 bundled stations, including [Persiana Sports 1–4](docs/SUPPLEMENT23.md). The directory lists these four feeds as Iran only. See the [Afghan service review](docs/DARI23B.md), [multilingual review](docs/FARSI23.md) and [sports and international additions](docs/SPORTS23.md).
- Open channel categories for Iranian and European football, Turkish and Arabic sports, billiards and Olympic sports. Search for **دری**, **تاجیکی**, **فرمول یک** or **موتورسواری**. Additional GEM name variants can be suggested for approval when matching a personal playlist. [GEM monitoring](docs/GEM23.md) and the [follow-up review](docs/GEM23B.md) found no verified second provider for the 13 GEM stations.

## Version 0.22.0 preview

- The APK includes 6,732 stations, with 232 tagged Persian and 274 tagged sports. See the [Persian](docs/FARSI22.md), [sports](docs/SPORTS22.md) and [international](docs/FREE22.md) reviews. These count 101 new station IDs and two additional Persian paths. The separate [GEM review](docs/GEM22.md) found no independent new backup.
- The [daily channel update](docs/LINEUP22.md) can add six more services to this build. It runs while Live is open on an unmetered connection. Open **Channel categories → New channels** after the check. The built-in catalog works offline.
- Search **فوتبال ترکیه**, **ورزش فارسی**, **دری**, **ورزش عربی دارای پشتیبان**, **football Turkey** or **Arabic sports with backups**. A recently successful station can move ahead of matches of the same type. Exact name matches keep priority over prefixes. Saved list order remains under viewer control.

## Version 0.21.0 preview

- Open **Channel categories → New channels** for the 100 additions. The first ten are [nine Persian services and one Arabic service](docs/FARSI21.md), followed by [27 sports channels](docs/SPORTS21.md) and [63 international channels](docs/FREE21.md). The full catalog now has 6,631 channels, including 231 in Persian and 268 in sports.
- Select **Football clubs**, **Volleyball**, **Baseball**, **Pro wrestling**, **Esports** or **Rugby**. Whole searches such as **بسکتبال**, **motorsport** and **ورزش الکترونیک** open sports collections. The lineup includes themed, archive and geographically limited streams. Check the broadcaster for a specific match.
- Iran Press has a second address. [GEM checks](docs/GEM21.md) covered the 13 bundled stations and 15 public directories. No independent GEM backup qualified. A playlist advancing across two requests alone cannot establish continuous playback.
- This release keeps the existing automatic guide and source refresh. The release list ships in the APK. The guide goal of 81 Persian services remains open. See [verification](docs/VERIFICATION.md).

## Version 0.20.0 preview

- In **Settings** choose the channel list, the last watched station or the first favorite at startup. The list is the default. Automatic playback requires opening Live and a matching saved station. Turning off history disables resume.
- In **Settings → Channel status** select a channel from the current page. Check the stream count, recent playback, observed HD, recording sample results and current or upcoming listing before choosing Play. All of these checks use local data.
- Timed live recording remembers the last accepted duration. Scheduled programmes can end five minutes late and start two minutes early. **My recordings** shows remaining time, interruptions and changes between writing sources.
- See the [guide measurements](docs/GUIDE20.md) and the [GEM review](docs/GEM20.md). This update improves listings for existing stations. The playback catalog is unchanged.

## Version 0.19.0 preview

- Open **Categories** for listings in the coming day, tested recording samples, multiple same-language sources or successful recent playback. Search for **مستند حیات وحش** or **wildlife**. Append **با کیفیت بالا** or **high quality** to filter by advertised or recently observed HD. An unknown quality will not qualify.
- Player controls show the decoded dimensions and the rate of the last qualifying media transfer. Copies in **My recordings** show progress and support cancellation. The app can show available bytes when the selected external storage provider reports them.
- The [guide publisher](docs/GUIDE19.md) adds Qazvin and Persiana Asia and reports missing station IDs. The [GEM review](docs/GEM19.md) covers 13 primary playlists and ten public directories. No independent new GEM source was verified.
- See [build and test results](docs/VERIFICATION.md) and [host notes](docs/INTEGRATION.md).

## Version 0.18.0 preview

Choose **تنظیمات → زبان برنامه** or **Settings → App language** for Persian, English or the device language. Persian remains the default. The choice is local to Live. Search works in either script. Channel and programme names depend on broadcaster data.

[English home](docs/screenshots/home-en.png) · [English settings](docs/screenshots/settings-en.png) · [Persian settings](docs/screenshots/settings-fa.png) · [Recordings](docs/screenshots/recordings.png)

- **Record** shows the selected folder, duration and size estimate. **My recordings → Copy** exports all parts of a private recording and verifies every file. See [recording and USB storage](docs/RECORDINGS.md).
- **Categories** can filter to stations with listings in the next day or a successful local recording sample in the past day. A successful sample checks media tracks. It cannot guarantee uninterrupted playback.
- The [local guide check](docs/GUIDE18.md) found 56 Persian stations in the next day. The goal of 81 is open. The [three additions](docs/FREE18.md) bring the catalog to 6,531 stations. No additional public GEM backup or UK Sky Sports shortcut was added.
- See [verification](docs/VERIFICATION.md) and [host integration](docs/INTEGRATION.md).

## Version 0.17.0 preview

Open **دسته‌بندی** at the bottom of the home screen. Choose from 12 sports filters, five children and animation filters, and five documentary filters. The [41 new entries](docs/FREE17.md) bring the catalog to 6,528 stations, including 240 sports entries. The sports menu is native. Sky Sports UK and NOW shortcuts have been removed. The [source review](docs/SOURCES17.md) did not identify a direct, free UK Sky Sports feed or an independent GEM origin.

Choose a team to search the local timetable. Long-press one of the six team buttons to pin it for the next visit. Sports views cover now, today and tomorrow when the guide has data. Sports reminders from today and tomorrow can fire up to five minutes early while Live is open. The guide may include highlights and miss fixtures without recognizable titles.

The [online list](docs/PLAYLIST.md) setting accepts one public HTTPS M3U address. A valid update replaces only its own entries. Personal results appear in unfiltered text search. User-selected alternatives can now include DASH and HLS. The public guide adds [Quran TV](docs/DOMESTIC17.md) and [three satellite channels](docs/SATELLITE17.md) when current source checks pass. See [verification](docs/VERIFICATION.md) and [integration](docs/INTEGRATION.md).

## Version 0.16.0 preview (historical)

Select **ورزش** on the home screen to open six channel groups and two programme views. Find live sports and upcoming fixtures by title in the guide, including English and Persian team names. Select a future entry to set a reminder, or use recording mode for compatible streams. The catalog has 6,487 entries including 218 sports services. The [sports review](docs/SPORTS16.md) explains the four new entries.

The external sports links in 0.16 were removed in 0.17.

The [regional fallback](docs/REGIONAL16.md) and [satellite bulletins](docs/GEM16.md) added 14 stations to an overnight check. Automatic coverage reached 43 in the next 24 hours. The sustained 81-station goal and independent public GEM backup remain open. See the [guide audit](docs/VERIFICATION.md) and [integration notes](docs/INTEGRATION.md).

## Version 0.15.0 preview

Open **دسته‌های بیشتر** to browse 13 GEM and 23 Persiana services. The source menu distinguishes past successes, failures and untested sources. Guide settings show current and current-plus-later coverage. Automatic quality recovery waits longer after repeated stalls. An established recording can wait up to 60 seconds in total for a lost network before spending its retry budget. Missing segments may still leave gaps.

The [automatic publisher](docs/AUTO-GUIDE.md) now reads multi-image Persiana bulletins and two more GEM layouts. At the [verification snapshot](docs/VERIFICATION.md), automatic and merged feeds each covered 29 of 222 Persian stations in the next 24 hours. Neither sustained coverage of 81 nor a second independent public GEM source was verified. The catalog is unchanged. See [integration notes](docs/INTEGRATION.md).

## Version 0.14.0 preview

- Browse current or evening programmes in the timeline. The home search tries programme titles when a channel search has no results. The player schedule shows the last local import for that station when available.
- The [guide publisher](docs/AUTO-GUIDE.md) runs every four hours. It can read dated [Persiana and GEM cards](docs/CARDS14.md) and a daily ICC Plus bulletin. A matching card is required for GEM renewal. OCR runs on GitHub Actions only. The [local snapshot](docs/guide-0.14.csv) had 43 stations with listings, 28 current and 24 current plus upcoming. Coverage changes with the clock and remains below 81.
- The offline directory adds Nahade Azadi and Sun Music, bringing the Persian total to 222. There are still 84 with matching alternatives. The [GEM watch](docs/GEM14.md) found no independent public backup. A successful alternative on this device can take priority over retrying an interrupted feed. The recorder skips sources that signal incompatibility before any output.
- [Integration](docs/INTEGRATION.md) uses the existing Android dependencies and host contract. See [verification](docs/VERIFICATION.md) for the build and network checks.

## Version 0.13.0 preview

- The [dated schedule review](docs/GEM13.md) adds five GEM stations, 13 Persiana stations and [Baran](docs/PROVINCES13.md). The [local snapshot](docs/guide-0.13.csv) has 44 Persian stations with unexpired listings, including 28 with both current and future shows. Picture schedules expire and need human review. The goal of 81 remains open.
- The directory still has 220 Persian stations and 84 with same-edition alternatives. All 13 GEM stations share a single public origin. Viewers can now review [personal backup matches](docs/PLAYLIST.md#reviewing-personal-matches) by Persian and English name.
- Choose three audio priorities, opt into Persian subtitles for non-Persian audio, or adjust synchronization in 25 ms steps. Cards show previously observed languages. Playback controls show active language information and progress for the current scheduled programme.
- The [standalone build and integration notes](docs/INTEGRATION.md) cover the existing host contract. No new Android permission, service or runtime dependency is required.

## Version 0.12.0 preview

- Player settings remember the audio and subtitle selection for each channel. Automatic audio prefers Persian. Enable automatic Persian subtitles or select a supported text track. Load local UTF-8 SRT or WebVTT captions and adjust their appearance and timing. See [captions](docs/CAPTIONS.md).
- Search for **فیلم دوبله فارسی** or **شبکه ترکی با زیرنویس فارسی** after viewing channels. These filters use supported tracks seen during playback. An audio language does not establish whether the soundtrack is dubbed.
- The recording player can select tracks already present in the recording. Established transfers allow additional bounded reconnect attempts. External HLS renditions and local subtitle files are not remuxed into recordings.
- The Persian feed accepts up to 72 hours of published programmes, including the [Iran-e Farda weekly grid](docs/AUTO-GUIDE.md). The [December 28 audit](docs/guide-0.12.csv) found current and upcoming listings for 25 Persian stations. The 81-station target remains open. A separate [GEM check](docs/GEM12.md) runs on the publisher. All 13 GEM stations still have one public origin. There are 220 Persian-tagged channels and 84 with matching alternatives.

## Version 0.11.0 preview

- Settings reports local Persian coverage, expired listings and matching public alternatives. A listed URL can still be offline.
- The compact guide includes [Nour and Mohabat](docs/EXTRA11.md), [Shabakeh 7](docs/FOREIGN11.md) and additional [broadcaster schedules](docs/AUTO-GUIDE.md) when available. The device can also fetch iFilm Persian independently of iFilm 2.
- Add an optional [personal backup for GEM and other stations](docs/PLAYLIST.md#optional-catalog-alternatives) with an exact guide ID. This is off by default. The catalog includes 220 Persian stations and 84 with same-edition alternatives. The [local measurement](docs/guide-0.11.csv) found 23 stations with both current and later programmes. Coverage above 80 and a [second public GEM provider](docs/GEM11.md) remain open.
- Recording prefers the selected compatible source and then recently verified sources for the same edition and network route. Manual source changes can save completed replay segments first.

## Version 0.10.0

- The [catalog](docs/CHANNELS.md) includes 216 Persian-tagged stations. There are 15 more [backup links](docs/BACKUPS.md) and 82 stations with matching alternatives. The 13 GEM stations still have one source each.
- The [compact Persian guide](docs/AUTO-GUIDE.md) updates every six hours through GitHub Actions. Direct feeds remain available. The delayed IRIB archive is excluded. Programme availability varies by time and provider.
- Source ranking separates direct and remote DNS routes. Interrupted recordings retain the playable parts and are marked partial. See [host notes](docs/INTEGRATION.md).

## Version 0.9.0

- Find **جم** or **GEM** directly in the built-in catalog. The [24 new channels](docs/CHANNELS.md) include GEM Fit, GEM Food and GEM Food 2. Persian audio tags now cover 197 stations. The app can check a [small GitHub supplement](docs/REFRESH.md) alongside the public stream directory.
- Add personal [M3U files](docs/PLAYLIST.md) one at a time. Exact duplicate links keep their original title and order. A separate button replaces the entire list.
- Repeated interruptions can trigger a [same-edition switch](docs/BACKUPS.md) when another source is available. The app uses playback events and keeps a single player.
- See [integration notes](docs/INTEGRATION.md) and [verification](docs/VERIFICATION.md) for host requirements and test limits.

## Version 0.8.1

The standalone launcher requests a hidden system keyboard when the window gains focus. The built-in TV keyboard and Kashi phone input remain available. **تنظیمات** displays the Live version from the `live_version` string. Hosts using the source as a submodule should read the [integration notes](docs/INTEGRATION.md) before enabling proxy-side DNS for recording and personal guides.

## Version 0.8.0

- Choose **بازپخش** on a playing channel to enable [time shift](docs/TIMESHIFT.md) for 5, 15, 30 or 60 minutes. Reopen the control for 30-second jumps, live playback, saving or clearing the window. Temporary replay starts off.
- Open **ضبط** to choose a bitrate target, check an eligible sample or schedule a transfer. [Background recording](docs/RECORDINGS.md) supports clear muxed TS and fragmented MP4. The library can keep separate files in playback order after reconnecting. Automatic deletion requires explicit opt-in.
- [Domestic schedules](docs/DOMESTIC.md) add Namayesh and [satellite schedules](docs/SATELLITE.md) add BBC Persian and SAT-7 PARS. Guide search recognizes «فوتبال امشب», «مسابقه فردا» and «مستند حیوانات». Dates follow local time. Selecting the timeline with a time-qualified query carries that query into the schedule. Language filters use the station's audio labels.
- The [directory](docs/CATALOG.md) includes Koza TV and Imam Hussein TV 1. See the [verification report](docs/VERIFICATION.md) for measured schedule coverage, limitations and playback samples.

## Version 0.7.0

- Press **ضبط** in playback or the remote Record key for an immediate or timed [recording](docs/RECORDINGS.md). Use **انتخاب ضبط** in the programme timeline to schedule an event. **ضبط‌های من** opens the [recording library](docs/screenshots/recordings.png). Supported sources deliver clear HTTPS HLS with multiplexed TS segments.
- Browse the [seven collections](docs/CHANNELS.md) for Turkish, Azerbaijani, English, documentary, football, Persian movies and series. The filters use the local directory. Additional filters are on **دسته‌های بیشتر**.
- In the source picker choose **آزمایش منابع** to try the station’s feeds in the player. This uses live data and temporarily changes playback. The [test report](docs/VERIFICATION.md) separates host checks from box tests.
- In **ضبط‌های من** open **منابع جدول** to configure up to three [extra XMLTV feeds](docs/EXTRA-GUIDE.md). The default build requires no dedicated backend.

## Version 0.6.0

- The [programme timeline](docs/TIMELINE.md) includes Today, Tomorrow, starting movies, today's sports and upcoming favorites. Cards show the number of source choices. The check mark reflects a successful session in the last 24 hours on this device.
- The [domestic](docs/DOMESTIC.md) and [satellite](docs/SATELLITE.md) adapters add 13 dated broadcaster sources. Automatic updates contact providers directly while browsing. Dates and available listings can vary by region and time.
- [Backup sources](docs/BACKUPS.md) increase the number of Persian-tagged stations with an alternative URL from 14 to 77. A separate host can use the same provider. Use **منبع پخش** to select a source. **اولویت دادن** prefers the current choice on the next tune and **گزارش خرابی** locally demotes a failed source. Nothing is reported to a server.
- See the [programme grid](docs/screenshots/timeline.png), [source controls](docs/screenshots/sources.png) and [test report](docs/VERIFICATION.md). The previews use sample data and an empty video surface.

## Version 0.5 highlights

- Try `shabake se`, `bbc parsi` or `iran intl` in the search bar. The home shortcuts look for current sports, film/series and news titles. Search for **فوتبال الان** to find scheduled football. See [local query matching](docs/SEARCH.md).
- Choose **علاقه‌ها** in the timeline to narrow the schedule to saved stations. The [domestic schedule reader](docs/AUTO-GUIDE.md) and the [Persiana reader](docs/PERSIANA.md) add sources. Listings depend on freshness, matching station IDs and the box clock.
- Type a channel number during playback, then press OK or wait 1.5 seconds. Numbers follow the current results, including filters and pages. The last-channel key and **آخرین شبکه** toggle the previous selection in this session. The controls show video dimensions and available now/next titles. A check mark indicates a recent successful stream on this device.
- [Playback recovery](docs/SOURCES.md) uses rendered-frame counters and a temporary quality limit. Device memory determines buffer targets and decoded image size. No new runtime dependency, account or companion server is needed.

## Guide and artwork

![Kashi Live guide on a TV grid with illustrative data](docs/screenshots/now.png)

- The grid shows the current title, remaining minutes, progress and next broadcast when schedule data is available. Channels with no schedule keep their language and country. A missing schedule does not prevent playback.
- Open **الان چی پخش می‌شه؟** or press Guide on the home screen. Search by programme title, use the hour controls to look ahead, choose a station to play or select a future show to toggle a reminder. Reminders appear only while Live is open. See [timeline controls](docs/TIMELINE.md) and [preview with sample data](docs/screenshots/timeline.png).
- Automatic guides and logos default to on. Previously saved logo settings are respected. The two controls in **تنظیمات** are independent. Guide and logo downloads require no camera, microphone, location or storage permission. See [recording permissions](docs/RECORDINGS.md) for scheduled transfers.
- The app requests [regional schedules](docs/AUTO-GUIDE.md) while browsing, beginning with Persian sources. Selecting a country requests its regional file on demand. Use **تازه‌سازی** in the timeline for a manual check. The most recent valid data remains usable through a failed refresh. A manually imported schedule takes priority for its matching channels.
- A fresh installation uses public upstreams directly. A direct stream-directory check can run on an unmetered network once per day. Channel lists can also be refreshed by importing personal M3U files. Deployments configured for a [static mirror](docs/STATIC.md) can replace the bundled catalog and logo references from a trusted publisher without an APK update. The default APK uses the small GitHub supplement instead of a full catalog mirror.
- Image and schedule providers can see the user's network address and the image path or requested region. Search terms and history remain local. Third-party coverage and freshness vary. Review publisher permissions before distribution.

## Version 0.3 highlights

- Enter a name on the TV keyboard to see up to three suggestions. Press Up from the number row and select a suggestion to start playback. **دیدن نتایج** still opens the full results. The existing phone text field updates the grid as you type.
- In **تنظیمات**, enable **لوگوها** for on-demand [channel artwork](docs/LOGOS.md). Version 0.3 defaulted to off. Version 0.4 defaults to on. Requests go directly to image hosts. The app bundles 4,916 references and displays initials when no image is available.
- Open **تنظیمات** → **فهرست و جدول پخش** to import a personal [M3U playlist](docs/PLAYLIST.md) or a recent [XMLTV guide](docs/GUIDE.md) through the Android file picker. Open **فهرست من** to search personal channels and group names. Imports work without an account. A supported system file picker is required.
- During playback, press Info or select **جدول پخش** for up to 12 current and upcoming programmes. Version 0.4 also supports automatic guide downloads. Import your playlist before the guide to include its custom channel IDs.
- In **علاقه‌مندی‌ها**, choose **چیدمان**, select a card and move it or assign it to one of three groups. Select **همهٔ علاقه‌ها** repeatedly to cycle through groups. Group membership and order are local.
- With history enabled, the player [learns which sources worked](docs/SOURCES.md) within the selected language and edition. Manual selection remains available. Clearing or disabling history resets this learning.

[Programme guide with sample data](docs/screenshots/schedule.png) · [File imports](docs/screenshots/imports.png) · [Organize favorites](docs/screenshots/favorites.png)

## Version 0.2 highlights

- Type **اخبار انگلیسی**, **ورزشی فارسی**, **ترکیه ورزشی**, **فیلم فارسی** or **France 24 Arabic**. The search engine understands channel aliases, languages, genres and countries. A language request also moves matching sources to the front. Full channel names take precedence over inferred filters.
- Select **کشورها** for a searchable country picker. Use a Persian name, English name or two-letter code. Country means registration or origin, independently of spoken language. Selecting a country starts a fresh search within that country.
- Use **گفتاری** when the device has a speech recognition activity. This launches the system provider with a Persian language hint. The provider may process audio online. The app requests no microphone permission and sends no voice data to its own server. Typed input works without the provider.
- During playback choose **مرور شبکه‌ها** or the Guide/Menu key to browse the current list over the video. Select another network or close the list without restarting the original stream.
- In the player settings select automatic quality, data saver, 480p, 720p or 1080p. Limits are preferences for streams with adaptive renditions. A single rendition can exceed the requested cap. Audio and text subtitle tracks depend on the source. Bitmap subtitles are unsupported.
- In home settings, disable future history writes, clear existing history with confirmation or inspect local timings. Last search measures input to result binding, including debounce. Time to first picture measures selection to the playing callback after a rendered frame. Neither includes a remote latency guarantee.
- **تازه‌سازی لینک‌ها** checks the GitHub supplement and public stream directory on demand in the default build. It can adjust paths and order for existing channels and origins. The full database and aliases still ship with app updates. See [refresh policy](docs/REFRESH.md).

[Country picker](docs/screenshots/countries.png) · [Settings](docs/screenshots/settings.png) · [Quick list over an empty test surface](docs/screenshots/quick-list.png)


## Architecture and data

- Native Android views and Kotlin. A fixed eight-card TV grid with explicit paging limits view allocation. Theme 9 colors and Vazirmatn align with Kashi. The launcher does not supply its active theme.
- A versioned SQLite asset provides local search, country and language metadata, Persian aliases and bounded typo matching. A single worker serializes interactive queries. A separate short-lived worker handles manual updates. Older requests cannot overwrite later selections.
- Favorites and recent channel IDs stay in the app's private storage. No sign-in, analytics or dedicated server. Live playback sends requests to media providers, which can see the device's IP address.
- Media3 1.5.1 uses one player and a system media session. It can retry a temporary failure or switch to another URL for the same edition and language. The 4, 8 or 12 MiB target for the media buffer is separate from total app and decoder memory.
- The packaged directory is a development snapshot. Coverage and link availability change. Review rights and territory constraints before distributing any stream list. See [catalog provenance and rebuilding](docs/CATALOG.md). The APK includes the Vazirmatn [font license](app/src/main/assets/OFL-Vazirmatn.txt).

## Build

Use JDK 17 or 21, Android SDK platform 35 and build tools 35.0.0. Set `ANDROID_HOME` or a local SDK path in `local.properties`. The wrapper pins Gradle 8.11.1. Android Gradle plugin 8.9.2 and Kotlin 2.1.20 are pinned. Initial dependency resolution requires internet access.

```sh
python -B tools/test_catalog.py -v
python -B tools/test_static_feed.py -v
python -B tools/test_backups.py -v
./gradlew testDebugUnitTest assemblePreview
```

On Windows run `gradlew.bat testDebugUnitTest assemblePreview`. For a pre-cached Robolectric SDK set `ROBOLECTRIC_JARS` to the directory containing the API 35 instrumented Android jar. Leave it unset for a standard networked build.

The optimized test build is `app/build/outputs/apk/preview/app-preview.apk`. It is signed with the local Android debug certificate for sideload testing. Preserve the local test keystore for in-place test updates. A different key cannot update an existing installation. Use your own protected signing setup for public releases. Keys and machine-specific paths must stay out of Git.

## Verification

[Verification results](docs/VERIFICATION.md) · [Roadmap](docs/PLAN.md) · [Device checks](docs/DEVICE-CHECKS.md) · [Catalog](docs/CATALOG.md)

Run the JVM tests to exercise the packaged database, Kashi-style input and accessibility clicks, remote keys, player controls, recovery and lifecycle cleanup. Playback tests use a deterministic engine. They do not validate real decoders or certify the Kashi installation on a particular box. The standard CI workflow builds a preview and saves test artifacts. The separate static site workflow requires explicit repository configuration.
