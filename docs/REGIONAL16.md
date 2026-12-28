# Domestic and regional XMLTV fallback in 0.16.0

The [publisher adapter](../tools/regional16.py) reads the public [Sepehr community export](https://github.com/Samhouston010/sepehr-irib-epg) after the direct station sources. No extra Android requests or account credentials are needed. Only programme titles and bounded times are eligible for the shared feed.

The source describes a six-hour refresh. At 21:47 UTC on December 28, 2026 a live import yielded 648 intervals on ten stations, all ten with a current listing. Five were regional services absent from the nine earlier release snapshots (Aftab, Eshragh, Jahanbin, Khorasan Razavi and Hamoon). The others were IRIB 2, IRIB 3, Amouzesh, Nasim and Mostanad. These counts can overlap official listings during daytime and cannot guarantee overnight availability.

The 41 reviewed identities require unique nonempty IDs plus exact display names. Blank IDs were shared by many channels. Four stations had only clock ranges without titles. Those entries do not count. The reader clips overlapping intervals at the next published start before dropping ads, short inserts and placeholder titles. Accuracy still depends on the upstream times and metadata. Gzip input is capped at 2 MiB and decoded XML at 8 MiB.

The [national table](https://iribtv.ir/conductor?ch=tv1) for December 29 had no programme rows at the initial overnight check. The [other public export](https://github.com/kgkaku/IRIB-Live-Channels-Playlist) contained expired listings. No dates were shifted to fill the gap. Run the offline parser tests with `python -B tools/test_regional16.py`.
