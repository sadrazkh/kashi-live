# Local subtitle files

The standalone reader handles plain text from UTF-8 SubRip and WebVTT documents, including a leading byte order mark, CRLF or LF, Persian letters and multiple lines. Use a blank line between cues. Identifiers are optional. Both comma and period millisecond separators are accepted. The start is inclusive and the end is exclusive. The reader strips common markup and decodes basic HTML entities. Layout instructions, embedded styles, voice labels and WebVTT metadata blocks are ignored.

Files are limited to 1 MiB and 5,000 usable cues. Each input line is limited to 2,048 UTF-16 code units, and the plain text of a cue to 512 units. The parser rejects invalid UTF-8, null bytes, documents with no usable cues and files exceeding those limits. It skips blocks with invalid timestamps. Up to four simultaneous cues are supported.

The caller opens the document on a worker and closes it after parsing. The immutable result uses binary search on each non-overlapping lane. A lookup accepts a millisecond position relative to the subtitle timeline. Negative positions, gaps and positions after the last cue return no text. This allows seeking in both directions without reading the file again. The parser performs no network requests and stores no file contents on disk.
