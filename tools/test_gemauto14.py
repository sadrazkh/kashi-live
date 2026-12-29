import os
import unittest
from datetime import date, datetime
from hashlib import sha256
from unittest.mock import MagicMock, patch

from gemauto14 import TEHRAN, albums, classic_friday, collect, extend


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
        self.assertEqual({5,9,10,17,18,19}, {datetime.fromtimestamp(r[1],TEHRAN).hour for r in rows})
        self.assertNotIn((1,19), {(d.weekday(),d.hour)
                                  for _,t,_,_ in rows for d in [datetime.fromtimestamp(t,TEHRAN)]})
        self.assertEqual({8,16,20}, {datetime.fromtimestamp(r[1],TEHRAN).hour for r in extend("pixel_day",start,NOW)})
        self.assertEqual({8,16,17,20,21}, {datetime.fromtimestamp(r[1],TEHRAN).hour for r in extend("pixel_day",start,NOW,True)})
        self.assertEqual({10,11,18,19,22,23}, {datetime.fromtimestamp(r[1],TEHRAN).hour for r in extend("pixel_evening",start,NOW)})
        self.assertFalse(extend("pixel_day",start,NOW+86400*8))

    def test_paired_repeats_and_no_overlaps(self):
        start = date(2026,12,26)
        day = extend("pixel_day",start,NOW,True)
        evening = extend("pixel_evening",start,NOW,True)
        rows = sorted(day+evening)
        self.assertTrue(all(a[2] <= b[1] for a,b in zip(rows, rows[1:])))
        times = {datetime.fromtimestamp(r[1],TEHRAN).strftime("%H%M"):r[3] for r in rows}
        self.assertEqual(times["1000"], times["1800"])
        self.assertEqual("Bleach",times["1930"])
        self.assertNotIn("0900",times)
        self.assertNotIn("2330",times)
        bolly = extend("bollywood",start,NOW,True)
        hours = {datetime.fromtimestamp(r[1],TEHRAN).hour for r in bolly}
        self.assertEqual({5,6,9,10,11,17,18,19,20,21}, hours)
        self.assertFalse(any(datetime.fromtimestamp(r[1],TEHRAN).hour == 21
                             for r in extend("bollywood",date(2027,1,2),NOW+7*86400,True)))

    def test_classic_publication_and_expiry(self):
        url = "https://cdn3.telesco.pe/file/"+"x"*60+".jpg"
        page = f"""data-post="gemtvhub/22153"
            <a class="grouped_media_wrap" style="background-image:url('{url}')"
               href="https://t.me/gemtvhub/22154?single"></a>
            <time datetime="2026-12-27T13:04:35+00:00">"""
        self.assertEqual([(22154,date(2026,12,26),url)], list(albums(page,NOW)))
        self.assertFalse(list(albums(page.replace("12-27","12-25"),NOW)))
        self.assertFalse(list(classic_friday(NOW)))
        rows = list(classic_friday(NOW+2*86400))
        self.assertEqual([9000,9000], [r[2]-r[1] for r in rows])
        self.assertEqual(rows[0][2],rows[1][1])
        self.assertFalse(list(classic_friday(NOW+4*86400)))
        image = MagicMock(size=(640,800))
        reference = (date(2026,12,27),"classic_friday",sha256(b"reviewed").hexdigest())
        with patch.dict(os.environ, KASHI_OCR="1", TESSDATA_PREFIX="test"), \
             patch.dict("sys.modules", tesserocr=MagicMock()), \
             patch.dict("gemauto14.DATED", {22154:reference}), \
             patch("gemauto14.read",return_value=page), \
             patch("gemauto14.fetch",return_value=image):
            image.tobytes.return_value = b"reviewed"
            one_off = set()
            self.assertEqual(rows,list(collect(NOW+2*86400,delivery_only=one_off)))
            self.assertEqual(one_off,set(rows))
            image.tobytes.return_value = b"edited"
            self.assertFalse(list(collect(NOW+2*86400)))

    def test_disabled(self):
        with patch.dict(os.environ, {"KASHI_OCR": ""}):
            self.assertFalse(list(collect(NOW)))


if __name__ == "__main__":
    unittest.main()
