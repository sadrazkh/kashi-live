import unittest
from contextlib import redirect_stdout
from io import StringIO
from unittest.mock import patch

import gemwatch14 as watch


class GemDiscovery(unittest.TestCase):
    def test_qualified_ids_and_persian_plus_editions(self):
        data = """#EXTINF:-1 tvg-id="GEMTV.tr@SD",GEM TV
https://tv.example.org/live.m3u8
#EXTINF:-1 tvg-id="GemTV.in",GEM TV
https://wrong.example.org/live.m3u8
#EXTINF:-1 tvg-id="GEMSeries.tr@SD",جم سریس
https://series.example.org/live.m3u8
#EXTINF:-1,جم ریور پلاس
https://river.example.org/live.m3u8
#EXTINF:-1 tvg-id="GEMTV.tr",GEM TV Plus
https://wrong.example.org/plus.m3u8"""
        self.assertEqual(list(watch.matches(data, watch.inventory())), [
            ("GEMTV.tr", "tv.example.org", 2),
            ("GEMSeries.tr", "series.example.org", 6),
            ("GEMRiverPlus.tr", "river.example.org", 8)])

    def test_only_spaces_can_be_encoded_and_paths_must_not_conflict(self):
        data = """#EXTINF:-1,GEM TV Plus
https://tv.example.org/IR%20-%20GEM%20TV%20Plus/playlist.m3u8
#EXTINF:-1,GEM Series
https://series.example.org/IR%20-%20GEM%20Series%20Plus/playlist.m3u8
#EXTINF:-1,GEM Fit
https://relay.example.org/https%3A%2F%2Ftv.example.org/live.m3u8"""
        self.assertEqual(list(watch.matches(data, watch.inventory())),
                         [("GEMTVPlus.tr", "tv.example.org", 2)])

    def test_fit_before_other_leads_and_mirrors_combined(self):
        data = """#EXTINF:-1,GEM Film
https://tv.example.org/film.m3u8
#EXTINF:-1,GEM Fit
https://tv.example.org/fit.m3u8"""
        output = StringIO()
        with patch.object(watch, "DIRECTORIES", {"A": "a", "B": "b"}), \
                patch.object(watch, "read", return_value=data), redirect_stdout(output):
            watch.audit()
        report = output.getvalue()
        self.assertIn("Distinct candidate hosts: 1", report)
        self.assertEqual(report.count("GEMFit.tr"), 1)
        self.assertIn("2 lists", report)
        self.assertLess(report.index("GEMFit.tr"), report.index("GEMFilm.tr"))
