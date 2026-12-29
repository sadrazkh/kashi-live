# Qazvin guide in 0.19

The [Qazvin TV daily bulletin](https://t.me/qazvintv/10140) supplied five unexpired intervals in a live check on December 29, 2026 at about 10:08 Tehran time. One was the 09:55 rerun of Khaneh Mehr. The others started at 20:00, 20:45, 22:45 and 23:00. This adds one eligible station at that instant. Future availability is unproven.

The publisher checks one 800 by 576 JPEG per date, the posting timestamp, weekday, station, Solar Hijri date and two readings of the printed date. Two clock masks must agree without conflicts. Adjacent timed rows bound each interval, with a three-hour maximum. A small set of reviewed programme titles requires repeated OCR agreement. The first clock of the left column was ambiguous and is excluded. Layout changes and unfamiliar titles may leave gaps. Images stay out of the repository and the Android app.

The [Sepehr export](https://github.com/Samhouston010/sepehr-irib-epg) still supplied 18 previously supported services at the check. Other entries lacked named current programmes. The alternate [IRIB export](https://github.com/kgkaku/IRIB-Live-Channels-Playlist) ended at 03:09 UTC before the check.

Run python -B tools/test_provincial19.py for the offline checks.
