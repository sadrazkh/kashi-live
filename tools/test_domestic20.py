"""Offline checks of the Persian iFilm host, including a repeated response."""
import json
import unittest
from unittest.mock import call, patch

import domestic20 as source


MIDNIGHT = 1798489800
TODAY = [
    {"Date": "/Date(1798569000000)/", "Time": "22:00", "GMT_Time": "18:30",
     "Title": "سرزمین مادری2 (1392)"},
    {"Date": "/Date(1798572600000)/", "Time": "23:00", "GMT_Time": "19:30",
     "Title": "دردسرهای عظیم 1 (1393)"},
]
NEXT = [{"Date": "/Date(1798576200000)/", "Time": "00:00",
         "GMT_Time": "20:30", "Title": "نمونه"}]


class PersianScheduleTests(unittest.TestCase):
    def test_repeated_day_and_final_boundary(self):
        with patch.object(source, "read", return_value=json.dumps(TODAY)) as read, self.assertLogs():
            rows = list(source.collect(MIDNIGHT))
        self.assertEqual(read.call_args_list, [
            call("https://fa.ifilmtv.ir/Schedule/GetItemInDay?strDate=2026-12-29%2000%3A00%3A00"),
            call("https://fa.ifilmtv.ir/Schedule/GetItemInDay?strDate=2026-12-30%2000%3A00%3A00")])
        self.assertEqual(rows, [("iFilmPersian.ir", 1798569000, 1798572600, TODAY[0]["Title"])])

    def test_cross_midnight_and_expiry(self):
        with patch.object(source, "read", side_effect=[json.dumps(TODAY), json.dumps(NEXT)]):
            self.assertEqual(list(source.collect(1798572600)), [
                ("iFilmPersian.ir", 1798572600, 1798576200, TODAY[1]["Title"])])

    def test_invalid_or_missing_day(self):
        for bad in [TODAY[::-1], TODAY * 2, [dict(TODAY[0], GMT_Time="22:00"), TODAY[1]],
                    [dict(TODAY[0], Time="22:01"), TODAY[1]], [None], []]:
            with patch.object(source, "read", side_effect=[json.dumps(bad), TimeoutError]), self.assertLogs():
                self.assertFalse(list(source.collect(MIDNIGHT)))

    def test_partial_outage_preserves_verified_tomorrow(self):
        second = dict(NEXT[0], Date="/Date(1798579800000)/", Time="01:00", GMT_Time="21:30")
        with patch.object(source, "read", side_effect=[TimeoutError, json.dumps(NEXT + [second])]), self.assertLogs():
            self.assertEqual(list(source.collect(MIDNIGHT + 3600)), [
                ("iFilmPersian.ir", 1798576200, 1798579800, NEXT[0]["Title"])])

    def test_reject_untitled_and_clock_only(self):
        for title in ("", "پخش زنده", "22:00 - 23:00", "https://example.org"):
            data = json.dumps([dict(TODAY[0], Title=title), TODAY[1]])
            with patch.object(source, "read", side_effect=[data, TimeoutError]), self.assertLogs():
                self.assertFalse(list(source.collect(MIDNIGHT)))


if __name__ == "__main__":
    unittest.main()
