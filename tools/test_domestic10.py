"""Offline checks based on reduced 2026-12-28 publisher responses."""
from datetime import date, datetime, timezone
import json
import unittest
from unittest.mock import patch

import domestic10 as domestic


DAY = date(2026, 12, 28)
FILM = [
    {"Date": "/Date(1798403400000)/", "Time": "00:00", "GMT_Time": "20:30", "Title": "دخترم نرگس (1398)"},
    {"Date": "/Date(1798407000000)/", "Time": "01:00", "GMT_Time": "21:30", "Title": "خانه ما (1379)"},
]
TAMASHA = """<html><title>جدول پخش شبکه تماشا - 1405/10/07</title>
<div id="inlineDatepicker" data-date="2026-12-28"></div>
<tr><div class='text-center'>00:00</div><div class='program-name'>
<a href='' title='نشان برنامه'></a></div><div>00:00:47</div></tr>
<tr><div class='text-center'>00:00</div><div class='program-name'>
<a href='' title='افسانه شیان - بازپخش - قسمت 5'></a></div><div>00:24:04</div></tr>
<tr><div class='text-center'>00:24</div><div class='program-name'>
<a href='' title='نشان شبکه'></a></div><div>00:00:05</div></tr>
</html>"""
MIDNIGHT = 1798403400


class DomesticTests(unittest.TestCase):
    def test_tehran_midnight(self):
        self.assertEqual(datetime.fromtimestamp(MIDNIGHT, timezone.utc).isoformat(),
                         "2026-12-27T20:30:00+00:00")
        day = domestic.film_day(json.dumps(FILM), DAY)
        self.assertEqual(list(domestic.film_rows([day], MIDNIGHT)), [
            ("iFilmPersian.ir", MIDNIGHT, MIDNIGHT + 3600, FILM[0]["Title"])])
        self.assertFalse(list(domestic.film_rows([day], MIDNIGHT + 3600)))

    def test_reject_repeated_day_time_mismatch_and_duplicate(self):
        with self.assertRaises(ValueError):
            domestic.film_day(json.dumps(FILM), date(2026, 12, 29))
        for data in [FILM * 2, [dict(FILM[0], GMT_Time="00:00")], [dict(FILM[0], Time="00:10")]]:
            with self.assertRaises(ValueError):
                domestic.film_day(json.dumps(data), DAY)

    def test_portal(self):
        rows = list(domestic.portal_rows(TAMASHA, "tamashatv", MIDNIGHT))
        self.assertEqual(len(rows), 2)
        self.assertEqual(rows[0][:3], ("Tamasha.ir", MIDNIGHT, MIDNIGHT + 24 * 60))
        self.assertIn("افسانه شیان", rows[0][3])
        self.assertFalse(list(domestic.portal_rows(TAMASHA, "tv1", MIDNIGHT)))
        self.assertFalse(list(domestic.portal_rows(TAMASHA, "tamashatv", MIDNIGHT + 86400)))
        self.assertFalse(list(domestic.portal_rows(TAMASHA[:-8], "tamashatv", MIDNIGHT)))

    def test_collect_partial_outage(self):
        def read(url):
            if url.startswith(domestic.PORTAL):
                return TAMASHA
            if "2026-12-29" in url:
                raise TimeoutError
            return json.dumps(FILM)

        with patch.object(domestic, "read", read), self.assertLogs(level="WARNING"):
            rows = list(domestic.collect(MIDNIGHT))
        self.assertEqual([row[0] for row in rows], ["iFilmPersian.ir", "Tamasha.ir", "Tamasha.ir"])


if __name__ == "__main__":
    unittest.main()
