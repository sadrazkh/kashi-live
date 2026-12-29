import unittest
from datetime import datetime
from unittest.mock import patch, Mock

import gaps20
import history15
import pooya20
import satellite16
from persian_feed import encode, packed


class ReportsTest(unittest.TestCase):
    def test_dated_classic_slots_are_delivery_only(self):
        import gzip
        import gemauto14
        from persian_feed import build
        out = Mock()
        rows = [("GEMClassic.tr",100,200,"Film"),("GEMPixel.tr",100,200,"Series")]
        with patch.object(gemauto14, "collect", return_value=rows):
            delivered = build([gemauto14],90,automatic=out)
        direct = gzip.decompress(out.write_bytes.call_args.args[0])
        self.assertIn(b"GEMClassic.tr",gzip.decompress(delivered))
        self.assertNotIn(b"GEMClassic.tr",direct)
        self.assertIn(b"GEMPixel.tr",direct)

    def test_missing_and_expired_are_not_future_coverage(self):
        now = 1798531200
        catalog = {k: set() for k in "abcde"}
        def bundle(items):
            return packed(encode([(key, now+delay, now+delay+60, "Programme")
                                  for key, delay in items], catalog, now))
        before = bundle([("d",0)])
        fresh = bundle([("a",0),("c",86400)])
        output = bundle([("a",0),("b",100),("c",86400)])
        previous = history15.append([],before,before,now-14400,catalog)
        history = history15.append(previous,fresh,output,now,catalog)
        result = list(gaps20.rows(history,fresh,output,catalog))
        self.assertEqual([r["status"] for r in result],
                         ["automatic","delivered_only","later_only","recently_missing","no_observation"])
        self.assertEqual(sum(r["automatic_24h"] for r in result),1)
        self.assertEqual(sum(r["delivered_24h"] for r in result),2)
        self.assertEqual(result[3]["observed_slots"],1)
        with self.assertRaises(ValueError):
            list(gaps20.rows(history,output,fresh,catalog))


class PooyaTest(unittest.TestCase):
    def test_clock_requires_familiar_shapes(self):
        parts = [(3,10,268036229362639), (6,11,156392623244304), (1,6,281473902968895),
                 (8,10,206219084104720), (9,10,107496866191966)]
        with patch.object(pooya20,"parts",return_value=parts):
            self.assertEqual(pooya20.clock(None,155),"1245")
            parts[-1] = (9,10,0)
            self.assertEqual(pooya20.clock(None,155),"")

    def test_no_gaps_inference_or_expired_programmes(self):
        start = datetime(2026,12,29,11,30,tzinfo=pooya20.TEHRAN)
        def events(clocks, now=0):
            return list(pooya20.intervals(start.date(),clocks,["آنی و مانی 3","unknown"],now))
        self.assertEqual(events(["1130","1145"])[0][1],start.timestamp())
        self.assertFalse(events(["1130","1145"],start.timestamp()+900))
        for clocks in [["1130","","1200"],["1130","1215"],["1130","1130"],["1130","1100"],["1360","1400"]]:
            self.assertFalse(events(clocks))
        self.assertFalse(pooya20.consistent(["a","a","b"]))
        self.assertFalse(pooya20.consistent(["a",""]))

    def test_card_requires_printed_date_and_exact_station(self):
        day = datetime(2026,12,29,10,tzinfo=pooya20.TEHRAN)
        url = "https://cdn1.telesco.pe/file/"+"a"*40+".jpg"
        page = f"""data-post="EPGnews/212"> جدول پخش شبکه پویا سه شنبه 8 دی Badr 11881 H 27500
        <a class="tgme_widget_message_photo_wrap" href="https://t.me/EPGnews/212"
        style="background-image:url('{url}')"></a><time datetime="2026-12-29T05:00:00+00:00">"""
        self.assertEqual(list(satellite16.posts(page,day.timestamp()))[0][0],"PooyaTV.ir")
        for token in ("سه شنبه","8 دی","11881 H 27500","پویا"):
            self.assertFalse(list(satellite16.posts(page.replace(token,""),day.timestamp())))
        image = Mock(size=(572,800))
        with patch.object(satellite16,"ocr",return_value="سهشنبه 7 دی"):
            self.assertFalse(list(satellite16.events("PooyaTV.ir",day.date(),image,None,None,0)))


if __name__ == "__main__":
    unittest.main()
