# Persiana schedule adapter

The [broadcaster's schedule page](https://persianagroup.tv/schedule.html) uses a public JSON day feed at `https://persianagroup.tv/api/v1/programs?date=YYYY-MM-DD`. When enabled, a direct request reveals the network address and requested UTC day to the broadcaster. No query, viewer identity, authentication headers or viewing history are sent. No media, scripts, poster files or web views are loaded by this adapter.

The reader streams today and tomorrow, adding yesterday before 06:00 UTC to retain midnight carry-over. Unix seconds in `starts_at` and `ends_at` are authoritative. Only rows whose start falls within the requested day and whose end follows within six hours are kept. Expired entries, distant broadcasts and unknown channel IDs are skipped. The Persian title is preferred, then English. A title made entirely of placeholder characters is ignored.

The mapping covers 19 exact broadcaster identifiers. The public identifier `turkey` maps to `PersianaTurkiye.fr` and `plus` to `PersianaPlus.fr`. Version 0.9 adds three stations using the exact case of the broadcaster's December 27 channel directory.

| Broadcaster ID | Catalog ID |
| --- | --- |
| `Podcast` | `PersianaPodcast.fr` |
| `Voyage` | `PersianaVoyage.fr` |
| `setmix` | `PersianaSetMix.fr` |

The captured daily schedules had no entries for these three stations. Coverage depends on the broadcaster publishing current rows. Persiana China remains unmapped because the captured channel directory did not confirm its schedule ID. A key in the site's brand palette alone is insufficient.

Each daily response is capped at 1 MiB. A batch reads at most 2,400 programme rows with an 18-second cooperative deadline and no redirects. Valid nonempty imports use the existing bounded guide store under the internal key `persiana`. Version 0.8 validates each response independently. A failed day cannot contribute partially parsed rows. Another valid day in the same batch can still update the guide. A wholly failed, cancelled or entirely stale batch leaves the previous snapshot intact. A successful check waits six hours and a failed one waits one hour, except on manual refresh.

## Verification

The captured December 25, 2026 export contained 155 input entries for nine stations. The December 26 export contained 68. The December 27 and 28 files returned empty arrays during verification. Successful historical replay does not guarantee a live listing. To repeat that replay, set `KASHI_PERSIANA_EXPORT` to the local December 25 JSON file before running the Android JVM tests. No provider data ships in the APK. Review publisher permissions before distribution.
