import unittest
from datetime import datetime
from unittest.mock import patch

from provincial19 import bulletins, decode, FONT, intervals, TEHRAN


class Provincial(unittest.TestCase):
    day = datetime(2026,12,29,10,tzinfo=TEHRAN)
    now = int(day.timestamp())

    def test_clock(self):
        def read(value):
            digits=[FONT[c] for c in value]
            return decode(digits[:2]+[(2,6,0)]+digits[2:])
        self.assertEqual(read("2045"),"2045")
        self.assertEqual(read("2460"),"")
        self.assertEqual(decode([]),"")

    def test_no_bridging(self):
        slots=[("0955","A"),("1100","B"),None,("1330","C"),("1830","D")]
        result=list(intervals(slots,self.day,self.now))
        self.assertEqual(result,[("QazvinTV.ir",1798525500,1798529400,"A")])
        self.assertFalse(list(intervals(slots,self.day,self.now+3600)))
        self.assertFalse(list(intervals(slots[::-1],self.day,self.now)))

    @patch("provincial19.Albums")
    def test_caption(self,parser):
        parser.return_value.photos={10140:"photo"}
        post=('data-post="qazvintv/10140"><time datetime="2026-12-29T05:00:00Z"></time>'
              'جدول پخش برنامه های تلویزیونی #شبکه_قزوین سه شنبه ۸ دی ماه 1405 qazvin.irib.ir/tv/live')
        self.assertEqual(list(bulletins(post,self.now)),[(self.day.date(),"سهشنبه8دیماه1405","photo")])
        for changed in (post.replace("۸","۷"),post.replace("قزوین","گیلان"),post.replace("1405","1404")):
            self.assertFalse(list(bulletins(changed,self.now)))


if __name__ == "__main__":
    unittest.main()
