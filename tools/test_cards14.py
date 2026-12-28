import os
import unittest
from datetime import datetime
from unittest.mock import patch

from cards14 import TEHRAN, captions, collect, events


DAY = datetime(2026, 12, 29, tzinfo=TEHRAN).date()
NOW = int(datetime(2026, 12, 28, 22, tzinfo=TEHRAN).timestamp())


class Cards(unittest.TestCase):
    def test_no_native_dependencies_by_default(self):
        with patch.dict(os.environ, {"KASHI_OCR": ""}):
            self.assertEqual([], list(collect(NOW)))

    def test_dated_publisher_and_image_only(self):
        url = "https://cdn3.telesco.pe/file/" + "x"*60 + ".jpg"
        page = f"""data-post="Persianatv/12"
            <a class="tgme_widget_message_photo_wrap" style="background-image:url('{url}')"
               href="https://t.me/Persianatv/12"></a>
            جدول پخش شبکه پرشيانا فمیلی <br/> سه شنبه - 8 دی ماه 1405
            <time datetime="2026-12-28T15:45:55+00:00">"""
        self.assertEqual([(DAY, "فمیلی", 12, url)], list(captions(page, NOW)))
        for before, after in [("1405", "1404"), ("8 دی", "9 دی"), ("سه شنبه", "جمعه"),
                              ("فمیلی", "گلوبال"), ("cdn3.telesco.pe", "example.org")]:
            self.assertFalse(list(captions(page.replace(before, after), NOW)))
        self.assertFalse(list(captions(page, NOW+172800)))

    def test_gaps_duplicate_starts_and_footer(self):
        def sample(date, clocks):
            with patch("cards14.layout", return_value=[(t, "text") for t in clocks]), \
                    patch("cards14.agree", side_effect=[date]+clocks), \
                    patch("cards14.title", return_value="Film"):
                return events(unittest.mock.Mock(), DAY, "فمیلی", 12, NOW, None, None)

        clocks = ["10:00", "", "12:00", "13:00"]
        rows = sample("December 29", clocks)
        self.assertEqual(1, len(rows))
        self.assertEqual("PersianaFamily.fr", rows[0][0])
        self.assertEqual(12, datetime.fromtimestamp(rows[0][1], TEHRAN).hour)
        self.assertEqual([], sample("December 28", clocks))
        self.assertEqual([], sample("December 29", clocks+["13:00"]))


if __name__ == "__main__":
    unittest.main()
