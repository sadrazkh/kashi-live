# Local subtitle files

The standalone reader handles plain text from UTF-8 SubRip and WebVTT documents, including a leading byte order mark, CRLF or LF, Persian letters and multiple lines. Use a blank line between cues. Identifiers are optional. Both comma and period millisecond separators are accepted. The start is inclusive and the end is exclusive. The reader strips common markup and decodes basic HTML entities. Layout instructions, embedded styles, voice labels and WebVTT metadata blocks are ignored.

Files are limited to 1 MiB and 5,000 usable cues. Each input line is limited to 2,048 UTF-16 code units, and the plain text of a cue to 512 units. The parser rejects invalid UTF-8, null bytes, documents with no usable cues and files exceeding those limits. It skips blocks with invalid timestamps. Up to four simultaneous cues are supported.

The caller opens the document on a worker and closes it after parsing. The immutable result uses binary search on each non-overlapping lane. A lookup accepts a millisecond position relative to the subtitle timeline. Negative positions, gaps and positions after the last cue return no text. This allows seeking in both directions without reading the file again. The parser performs no network requests and stores no file contents on disk.

## Player controls

Open Settings during playback. Audio defaults to Persian when supported. A selected language, role and label follow the channel across reconnects. Where no exact match exists, a supported track in the same language is preferred. Unavailable captions stay off. Unknown languages use the provider label or numbered track. Image subtitles are excluded. Streams may lack language metadata or additional soundtracks. No translation is performed.

Select Subtitles, then the file option to open the Android document picker. A local file begins at the current viewing point. Leaving the app for the picker releases playback and reconnects on return. Stop temporary replay before picking a file. The file remains in memory for the current viewing session only. Choose Off or an embedded track to unload it. The appearance menu offers text size, foreground, background, placement, local timing within ten seconds and a delay of up to five seconds for live captions. Live captions cannot be shown before receipt. Local playback timing follows the player position. Changing feeds may require resynchronization.

The recording player selects existing embedded tracks. Recording preserves the supported muxed stream. Separately delivered audio or subtitle renditions and sidecar files are not merged. A recording may have fewer tracks than live playback.

Search filters use supported audio and subtitle languages from the last observed track set for up to 256 channel IDs. The index stays on the device. No scanning or playback is triggered by search.

## Playback defaults in 0.13

Select up to three ordered audio preferences under Settings. Per-station choices take priority. Automatic Persian text for non-Persian audio is optional, requires a supported Persian track, and stays off for unidentified speech. Explicit subtitle choices including Off take precedence. Observed languages are historical hints from the existing 256-entry cache. Tracks may differ on another source.

A global synchronization adjustment advances or retards the presentation clock relative to audio by up to 250 ms in 25 ms steps. It applies to live and recording playback and leaves recorded bytes unchanged. Check lip synchronization and seeking on target hardware before relying on a nonzero offset.
