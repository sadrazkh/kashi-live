import unittest
from datetime import datetime
from provinces13 import baran, solar, TEHRAN


POST = """<div data-post="TV_BARAN/1">
<div class="tgme_widget_message_text js-message_text">جدول پخش #شبکه_باران دوشنبه ۰۷ دی ۱۴۰۵
📺 A ۶:۴۵ 📺 B 8:00 📺 C 11:00 📺 D ۱۷:۰۰ 📺 E 18:00 🌐 لینک
📺 https://sepehrtv.ir/live/baran</div>
<time datetime="2026-12-28T02:30:00+00:00"></time></div>"""
NOW = int(datetime(2026,12,28,7,tzinfo=TEHRAN).timestamp())


class BulletinTest(unittest.TestCase):
    def test_latest_correction_and_skip_gaps(self):
        rows = list(baran(POST+POST.replace("A ۶","Better ۶"), NOW))
        self.assertEqual([r[3] for r in rows],["Better","B","D"])
        self.assertEqual(rows[0][:3],("BaranTV.ir",NOW-900,NOW+3600))

    def test_identity_date_and_order(self):
        for before,after in (("باران","فارس"),("۰۷","۰۸"),("۱۷:۰۰","۱۱:۰۰"),
                             ("TV_BARAN","OTHER"),("2026-12-28","2026-12-26")):
            self.assertFalse(list(baran(POST.replace(before,after),NOW)))

    def test_nowruz(self):
        self.assertEqual(solar(datetime(2027,3,21)),(1406,"فروردین",1))
        self.assertEqual(solar(datetime(2028,3,20)),(1407,"فروردین",1))


if __name__ == "__main__":
    unittest.main()
