import unittest
from datetime import datetime
from unittest.mock import patch, Mock

import satellite16 as sat


class SatelliteTest(unittest.TestCase):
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

    def test_wrong_header(self):
        image = Mock(size=(725,800))
        with patch.object(sat,"ocr",return_value="December28"):
            day = datetime(2026,12,29).date()
            self.assertFalse(list(sat.events("PersianaTurkiye.fr",day,image,None,None,0)))


if __name__ == "__main__":
    unittest.main()
