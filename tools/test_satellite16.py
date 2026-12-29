import unittest
from datetime import datetime
from unittest.mock import patch, Mock

import satellite16 as sat


class SatelliteTest(unittest.TestCase):
    def test_fight_requires_full_album_and_matching_date(self):
        now = datetime(2026,12,28,6,tzinfo=sat.TEHRAN)
        url = "https://cdn1.telesco.pe/file/"+"a"*40+".jpg"
        page = 'data-post="EPGnews/77"> #جدول_پخش شبکه پرشیانا فایت دوشنبه 7 دی 1405'
        for i in range(77,80):
            page += f"""<a class="tgme_widget_message_photo_wrap" href="https://t.me/EPGnews/{i}"
                        style="background-image:url('{url}')"></a>"""
        page += '<time datetime="2026-12-27T20:34:00+00:00">'
        self.assertEqual(list(sat.posts(page,now.timestamp())),[("PersianaFight.fr",now.date(),78,url)])
        for marker in ("1405","7 دی","/79","پرشیانا فایت"):
            self.assertFalse(list(sat.posts(page.replace(marker,""),now.timestamp())))
        image = Mock(size=(640,800))
        with patch.object(sat,"ocr",side_effect=["December 28","SPORT"]):
            self.assertFalse(list(sat.events("PersianaFight.fr",now.date(),image,None,None,0)))

    def test_date_and_identity(self):
        now = int(datetime(2026,12,29,1,tzinfo=sat.TEHRAN).timestamp())
        url = "https://cdn1.telesco.pe/file/"+"a"*40+".jpg"
        page = f"""data-post="EPGnews/77"> سه شنبه 8 دی در شبکه ایران فیلم Iran Film HD
        <a class="tgme_widget_message_photo_wrap" href="https://t.me/EPGnews/77"
        style="background-image:url('{url}')"></a>
        <time datetime="2026-12-28T20:34:00+00:00">"""
        self.assertEqual(list(sat.posts(page,now))[0][0],"IranFilmTV.ir")
        self.assertFalse(list(sat.posts(page.replace("فیلم","کمدی"),now)))
        self.assertFalse(list(sat.posts(page,now+86400)))

    def test_fx_channel_and_date(self):
        now = int(datetime(2026,12,29,1,tzinfo=sat.TEHRAN).timestamp())
        url = "https://cdn1.telesco.pe/file/"+"a"*40+".jpg"
        page = f"""data-post="FXTVFANS/88"> سهشنبه 8 دی 1405 در FX2 و FX 2 HD
        <a class="tgme_widget_message_photo_wrap" href="https://t.me/FXTVFANS/88"
        style="background-image:url('{url}')"></a>
        <time datetime="2026-12-28T20:34:00+00:00">"""
        self.assertEqual([r[0] for r in sat.posts(page,now,"FXTVFANS")],["FX2.ir"])
        self.assertFalse(list(sat.posts(page,now)))
        for marker in ("FX 2 HD","در FX2","8 دی"):
            self.assertFalse(list(sat.posts(page.replace(marker,""),now,"FXTVFANS")))

    def test_two_reads_and_no_bridge_on_fx(self):
        day = datetime(2026,12,29).date()
        image = Mock(size=(600,800))
        clocks = ["13:00","17:00","18:00","","20:30","23:00"]
        answers = ["8 دی 1405"]*2 + [v for v in clocks for _ in range(2)]
        answers += ["SHOW A"]*3 + ["SHOW B","SHOW C","SHOW D"]
        with patch.object(sat,"ocr",side_effect=answers):
            rows = list(sat.events("FX1.ir",day,image,None,None,0))
        self.assertEqual(len(rows),1)
        self.assertEqual(rows[0][3],"SHOW A")
        self.assertEqual(rows[0][2]-rows[0][1],3600)

    def test_wrong_header(self):
        image = Mock(size=(725,800))
        with patch.object(sat,"ocr",return_value="December28"):
            day = datetime(2026,12,29).date()
            self.assertFalse(list(sat.events("PersianaTurkiye.fr",day,image,None,None,0)))


if __name__ == "__main__":
    unittest.main()
