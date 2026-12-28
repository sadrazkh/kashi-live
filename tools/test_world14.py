import unittest
from datetime import datetime

from world14 import parse, TEHRAN

PAGE = """<div data-post="iccplustv/1">
<div class="tgme_widget_message_text js-message_text">📺 امروز در آی سی سی — دوشنبه ۷ دی<br/>
۱۴:۰۰  فیلم<br/>۱۵:۳۰  سریال<br/>۱۶:۳۰  خبر<br/>ساعت‌ها به وقت تهران<br/>
https://iccplustv.com/schedule</div><time datetime="2026-12-28T09:00:00+00:00"></time></div>"""
NOW = int(datetime(2026, 12, 28, 15, tzinfo=TEHRAN).timestamp())


class ICCTest(unittest.TestCase):
    def test_tehran_and_no_unbounded_final_event(self):
        self.assertEqual([("ICCplus.us", NOW-3600, NOW+1800, "فیلم"),
                          ("ICCplus.us", NOW+1800, NOW+5400, "سریال")], list(parse(PAGE, NOW)))
        self.assertFalse(list(parse(PAGE, NOW+5400)))

    def test_date_station_and_order(self):
        for old, new in [("۷ دی","۸ دی"), ("iccplustv/1","other/1"), ("۱۵:۳۰","۱۴:۰۰"),
                         ("تهران","لندن"), ("2026-12-28","2026-12-27")]:
            self.assertFalse(list(parse(PAGE.replace(old,new), NOW)))


if __name__ == "__main__":
    unittest.main()
