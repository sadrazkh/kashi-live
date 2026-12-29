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
        rows.append(("GEMBollywood.tr",100,200,"One-off title"))
        def sample(now, *, delivery_only):
            delivery_only.update([rows[0],rows[2]])
            return rows
        with patch.object(gemauto14, "collect", side_effect=sample):
            delivered = build([gemauto14],90,automatic=out)
        direct = gzip.decompress(out.write_bytes.call_args.args[0])
        self.assertIn(b"GEMClassic.tr",gzip.decompress(delivered))
        self.assertNotIn(b"GEMClassic.tr",direct)
        self.assertNotIn(b"GEMBollywood.tr",direct)
        self.assertIn(b"GEMBollywood.tr",gzip.decompress(delivered))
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


class VelayatTest(unittest.TestCase):
    def test_today_only_with_origin_and_timestamp(self):
        from velayat20 import photo
        now = datetime(2026,12,29,14,tzinfo=pooya20.TEHRAN).timestamp()
        url = "https://cdn1.telesco.pe/file/"+"a"*40+".jpg"
        page = f"""data-post="velayattv/3770"> شبکه جهانی ولایت #کنداکتور امروز سه شنبه 8 دی @velayattv
        <a class="tgme_widget_message_photo_wrap" href="https://t.me/velayattv/3770"
        style="background-image:url('{url}')"></a><time datetime="2026-12-29T06:26:54+00:00">"""
        self.assertEqual(photo(page,now),url)
        for token in ("2026-12-29","سه شنبه","8 دی","@velayattv","#کنداکتور"):
            self.assertIsNone(photo(page.replace(token,""),now))
        self.assertIsNone(photo(page,now+86400))
        self.assertIsNone(photo(page,now-6*3600))

    def test_missing_clock_wrong_image_and_expired_rows(self):
        import velayat20 as v
        at = datetime(2026,12,29,19,tzinfo=pooya20.TEHRAN)
        def slots(now,weekday,footer):
            values = [footer, "f06fd2687451639b6319", "669267c79212be19382a", "7adc27d0dab7887564a0",
                      "400bbb16989eb42b40d8","e7282c91286bc44a3c08","unknown"]
            with patch.object(v,"mask",side_effect=values):
                return list(v.events(Mock(size=(450,800)),now,None,Mock(return_value=weekday)))
        rows = slots(at.timestamp(),"امروز سه شنبه",v.FOOTER)
        self.assertEqual([r[0] for r in rows],["VelayatTV.ir"])
        self.assertEqual(rows[0][2]-rows[0][1],900)
        self.assertFalse(slots(at.timestamp(),"امروز سه شنبه","other edition"))
        self.assertFalse(slots(at.timestamp(),"امروز دوشنبه",v.FOOTER))
        self.assertFalse(slots(at.timestamp()+600,"امروز سه شنبه",v.FOOTER))


class EveningTest(unittest.TestCase):
    def test_separate_services_require_their_own_captions(self):
        day = datetime(2026,12,29,14,tzinfo=pooya20.TEHRAN)
        url = "https://cdn1.telesco.pe/file/"+"a"*40+".jpg"
        for key,(name,marker,width,height) in satellite16.evening20.LAYOUTS.items():
            page = f"""data-post="EPGnews/212"> {name} سه شنبه 8 دی {marker}
            <a class="tgme_widget_message_photo_wrap" href="https://t.me/EPGnews/212"
            style="background-image:url('{url}')"></a><time datetime="2026-12-29T08:00:00+00:00">"""
            self.assertEqual(list(satellite16.posts(page,day.timestamp())),[(key,day.date(),212,url)])
            for token in (name,marker,"سه شنبه","8 دی"):
                self.assertFalse(list(satellite16.posts(page.replace(token,""),day.timestamp())))
            with patch.object(satellite16,"ocr",return_value=""):
                self.assertFalse(list(satellite16.events(key,day.date(),Mock(size=(width,height)),None,None,0)))

    def test_gaps_durations_and_midnight(self):
        day = datetime(2026,12,29,0,tzinfo=pooya20.TEHRAN)
        base = int(day.timestamp())
        reader = satellite16.evening20
        def events(slots):
            return list(reader.intervals("sample",day.date(),slots,base))
        self.assertFalse(events([(480,"First",None),(None,"",None),(540,"Next",None)]))
        self.assertFalse(events([(540,"First",None),(480,"Next",None)]))
        self.assertFalse(events([(480,"First",90),(540,"Next",None)]))
        self.assertFalse(events([(480,"First",0)]))
        self.assertEqual(events([(1325,"Late",None),(1440,"",None)])[0][2],base+86400)
        self.assertEqual(events([(1365,"Late",102)])[0][2],base+1467*60)
        self.assertIsNone(reader.minute("12:61"))
        self.assertEqual(reader.minute("17:05"),1025)

    def test_newflix_requires_agreement_on_printed_duration_and_date(self):
        day = datetime(2026,12,29,0,tzinfo=pooya20.TEHRAN)
        image = Mock(size=(718,800))
        def read(header, duration):
            texts = ["NEWFLIX"]*2+[header]*2+["17:00"]*2+duration+["Movie"]*2+["Title"]*2+[""]*18
            with patch.object(satellite16,"ocr",side_effect=texts):
                return list(satellite16.events("NewFlix.ir",day.date(),image,None,None,day.timestamp()))
        self.assertFalse(read("Monday, 28 Dec 2026",["147","147"]))
        self.assertFalse(read("Tuesday, 29 Dec 2026",["147","117"]))
        self.assertEqual(read("Tuesday, 29 Dec 2026",["147","147"])[0][3],"Movie Title")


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


class NahalTest(unittest.TestCase):
    def test_distinct_bulletins_reject_plus(self):
        now = datetime(2026,12,29,14,tzinfo=pooya20.TEHRAN).timestamp()
        page = """data-post="EPGnews/212">جدول پخش شبکه نهال 🔰سه شنبه 8 دی Badr 11881 H 27500
        <a class="tgme_widget_message_photo_wrap" href="https://t.me/EPGnews/212"
        style="background-image:url('https://cdn1.telesco.pe/file/aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa.jpg')"></a>
        <time datetime="2026-12-29T05:44:11+00:00">"""
        both = page.replace("نهال","پویا").replace("212","211") + page
        self.assertEqual([k for k,*_ in satellite16.posts(both,now)],["PooyaTV.ir","Nahal"])
        for name in ("نهال پلاس","نهال+","پویا Plus"):
            self.assertFalse(list(satellite16.posts(page.replace("نهال",name),now)))

    def test_image_requires_station_and_date(self):
        day = datetime(2026,12,29).date()
        image = Mock(size=(569,800))
        for station,date in [("نهال پلاس","سهشنبه 8 دی"),("نهال","سهشنبه 7 دی")]:
            with patch.object(satellite16,"ocr",side_effect=[station]*3+[date]*3):
                self.assertFalse(list(satellite16.events("Nahal",day,image,None,None,0)))

    def test_afternoon_only_verified_neighbours(self):
        at = datetime(2026,12,29,16,30,tzinfo=pooya20.TEHRAN)
        def slots(times, title="فوتبالیست‌ها", now=0):
            return list(pooya20.intervals(at.date(),times,[title],now,afternoon=True))
        start = int(at.timestamp())
        self.assertEqual(slots(["1630","1730"]),[("PooyaTV.ir",start,start+3600,"فوتبالیست‌ها")])
        self.assertFalse(slots(["1630","1730"],now=start+3600))
        self.assertFalse(slots(["1630","1730"],title="unknown"))
        for times in (["1630","","1730"],["1930","2200"],["1345","1400"],["1700","1630"]):
            self.assertFalse(slots(times))

    def test_unreviewed_word_shapes_are_discarded(self):
        shape = pooya20.NAHAL_TITLES["جعبه کاردستی"]
        with patch.object(pooya20,"signature",return_value=shape):
            self.assertEqual(pooya20.nahal_title(None,165),"جعبه کاردستی")
        with patch.object(pooya20,"signature",return_value=(*shape[:2],shape[2]^255)):
            self.assertFalse(pooya20.nahal_title(None,165))


if __name__ == "__main__":
    unittest.main()
