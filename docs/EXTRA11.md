# Additional official Persian timetables

The [collector](../tools/extra11.py) requests two public HTML pages from the export runner. Each request uses the existing 768 KiB limit, a seven-second socket timeout and no redirects. Only titles and times enter the guide. Run `python -B tools/test_extra11.py` for synthetic offline checks.

The [Nour timetable](https://nourtv.net/information/schedule) identifies the Persian service `NourTV.ae`. Its [live page](https://nourtv.net/live) references the same endpoint as the catalog. Each row must have an explicit +03:30 date and time, a matching displayed start and a later published end. Gaps remain empty.

The [Mohabat timetable](https://mohabat.tv/tvguide/) labels the current week in Iran time. The collector checks the page generation date against today in Tehran, verifies the weekday and requires seven ordered Monday through Sunday panels. It stops at Sunday. It uses only consecutive published starts up to three hours apart and omits the unbounded last item. The Iranian listing goes to `MohabatTV.ir` only. The separate US catalog entry has no independently verified timetable.

At 2026-12-28 16:34:14 UTC the two live pages supplied 76 Mohabat and six Nour entries within the collection window. Each station had one current and at least one upcoming listing. This measures the source responses only. On the same date, Persiana's December 28 and 29 arrays were empty and Setareh's latest dated listing was November 16. Neither observation supports reusing old events.
