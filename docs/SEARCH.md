# Channel and programme search

The app uses the existing local SQLite channel index. A compact alias map handles frequent Persian and Finglish spellings. The same parser is used for the full catalog and saved IDs. No model weights, extra runtime libraries, server queries or per-keystroke network calls are required.

- Try **شبكه ٣**, **سه سیما**, `shabakeh seh`, `shabake se`, `irib 3` and `tv3`. Regional and language filters still apply.
- Try **شبکه آلمان**, **فیلم فارسی**, **اخبار انگلیسی** and **ترکیه ورزشی**. A bare name with an exact indexed alias takes precedence over inferred filters. Words such as **شبکه** and **کانال** can prefix a filter.
- After a miss, an unambiguous single-edit correction can recover a mistake near the start of a known alias. Digit-bearing and plus-bearing candidates are excluded from this extra correction. The existing bounded dictionary fallback remains available. Unknown Finglish words have no general transliteration engine.
- **جم** maps to Persian-language GEM entries. The original catalog's Tamil news channel and English shopping channel have similar English names. Their names alone do not identify Persian GEM channels. Results require real matching entries.

## Programme intent

`ProgrammeQuery` extracts a live-only flag, language and category hints, up to three title substring candidates from the first keyword, and grouped aliases for a final check. **فوتبال الان** recognizes current football titles in either script. **فوتبال استقلال** additionally needs the team name. A programme is current from its start up to, and excluding, its end.

The home shortcuts use a single current-time scan per available schedule, limited to 2,048 rows per file and 256 results. A current sports query includes football, volleyball and other explicit sport names. A current movie query also accepts series. The earlier three-candidate lookup is used for title queries without a live flag. The player reuses the current results and their ordering when switching channels. A deferred OK during search only launches the same station at the same index.

Matches depend on the guide's title, language hints and current clock. Genre labels on channels only describe their usual content. A sports station can show other material, and a programme search can miss translated titles, alternative spellings or descriptions absent from a source. The repository's offline tests cover alternate spelling, mistaken initial letters, channel numbers, saved lists, filters, current-time boundaries and basic programme intent. Real input latency still needs measurement on the target TV box.
