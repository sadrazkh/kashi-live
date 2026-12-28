import unittest
from datetime import datetime

from gemguide13 import TEHRAN, collect, reviewed, expand


def epoch(day, hour=0):
    return int(datetime(2026, 12, day, hour, tzinfo=TEHRAN).timestamp())


class GemGuide(unittest.TestCase):
    def test_review_scanner_only_accepts_public_group_photos(self):
        from gemcards13 import report
        image = "https://cdn3.telesco.pe/file/"+"x"*60+".jpg"
        html = (f"""<a class="grouped_media_wrap" style="background-image:url('{image}')"
                 href="https://t.me/gemtvhub/42?single"></a>""")
        result = report(html+html.replace("cdn3.telesco.pe","local.example").replace("42","43")
                        +html.replace("gemtvhub","other"), check=lambda url, flag: dict(found=url==image))
        self.assertEqual(result["cards"], [dict(post="https://t.me/gemtvhub/42", found=True)])
        self.assertTrue(result["review_required"])
        daily = html.replace("gemtvhub", "Persianatv").replace("grouped_media_wrap", "tgme_widget_message_photo_wrap")
        fixture = 'data-post="Persianatv/42" جدول پخش شبکه '+daily+' data-post="Persianatv/43" '+daily.replace("42","43")
        result = report(fixture, check=lambda *args: {}, channel="Persianatv")
        self.assertEqual(result["cards"], [dict(post="https://t.me/Persianatv/42")])

    def test_reviewed_file_is_valid(self):
        import json
        from pathlib import Path
        grid = json.loads(Path(__file__).with_name("gem13.json").read_bytes())
        rows = list(reviewed(grid))
        self.assertTrue(rows)
        self.assertEqual(len(rows), len({(c, start) for c, start, _ in rows}))
        self.assertTrue(list(collect(min(start for c, start, _ in rows))))

    def test_invalid_week_or_channel_fails_closed(self):
        span = dict(first="2026-12-25", through="2027-01-01", starts={"1400": "Example"})
        grid = dict(timezone="Asia/Tehran", source="https://t.me/gemtvhub/1", cards=[1],
                    stations={"GEMFit.tr": [span]})
        with self.assertRaises(ValueError):
            list(reviewed(grid))
        span["through"] = "2026-12-31"
        self.assertEqual(7, len(list(reviewed(grid))))
        grid["stations"] = {"unknown": [span]}
        with self.assertRaises(ValueError):
            list(reviewed(grid))

    def test_no_roll_forward_or_invented_intervals(self):
        grid = dict(timezone="Asia/Tehran", source="https://t.me/gemtvhub/1", cards=[1],
                    stations={"GEMNature.tr": [dict(first="2026-12-28", through="2026-12-29",
                      starts={"0100":"One", "0800":"Eight", "0900":None, "1000":"Last"})]})
        self.assertFalse(list(expand(epoch(31), grid)))
        self.assertFalse(list(expand(epoch(20), grid)))
        self.assertEqual(list(expand(epoch(28, 8), grid)),
                         [("GEMNature.tr", epoch(day,8), epoch(day,9), "Eight") for day in (28,29)])


if __name__ == "__main__":
    unittest.main()
