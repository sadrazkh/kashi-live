import os
import unittest
from datetime import date, datetime
from unittest.mock import patch

from gemauto14 import TEHRAN, albums, collect, extend


NOW = int(datetime(2026, 12, 28, 22, tzinfo=TEHRAN).timestamp())


class GemCards(unittest.TestCase):
    def test_week_selection(self):
        url = "https://cdn3.telesco.pe/file/"+"x"*60+".jpg"
        raw = f"""data-post="gemtvhub/15"
                  <a class="grouped_media_wrap" style="background-image:url('{url}')"
                     href="https://t.me/gemtvhub/18?single"></a>
                  <time datetime="2026-12-25T16:40:00+00:00">"""
        self.assertEqual([(18,date(2026,12,26),url)], list(albums(raw,NOW)))
        self.assertFalse(list(albums(raw,NOW+7*86400)))
        self.assertFalse(list(albums(raw.replace("12-25", "12-24"),NOW)))

    def test_bounded_friday_exception(self):
        start = date(2027,1,2)
        now = int(datetime(2027,1,8,17,tzinfo=TEHRAN).timestamp())
        rows = extend("GEMFood.tr", start, now)
        self.assertIn("مسترشف", rows[0][3])
        self.assertFalse(extend("GEMFood.tr", start, now+86400))
        self.assertFalse(extend("GEMFood.tr", date(2027,1,3), now))

    def test_only_confirmed_card_intervals(self):
        start = date(2026,12,26)
        rows = extend("bollywood", start, NOW)
        self.assertTrue(rows)
        self.assertEqual({17,18,19}, {datetime.fromtimestamp(r[1],TEHRAN).hour for r in rows})
        self.assertEqual({16}, {datetime.fromtimestamp(r[1],TEHRAN).hour for r in extend("pixel_day",start,NOW)})
        self.assertEqual({16,17}, {datetime.fromtimestamp(r[1],TEHRAN).hour for r in extend("pixel_day",start,NOW,True)})
        self.assertEqual({18,19}, {datetime.fromtimestamp(r[1],TEHRAN).hour for r in extend("pixel_evening",start,NOW)})
        self.assertFalse(extend("pixel_day",start,NOW+86400*8))

    def test_disabled(self):
        with patch.dict(os.environ, {"KASHI_OCR": ""}):
            self.assertFalse(list(collect(NOW)))


if __name__ == "__main__":
    unittest.main()
