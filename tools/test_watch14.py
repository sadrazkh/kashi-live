import unittest
from types import SimpleNamespace

from coverage14 import audit
from gemwatch14 import matches
from persian_feed import build


class Watch(unittest.TestCase):
    def test_public_directory_hints_do_not_include_parameters_or_existing_hosts(self):
        data = """#EXTM3U
#EXTINF:-1,GEM Food HD
https://second.example.org/live.m3u8
#EXTINF:-1,GEM Food
https://second.example.org/live.m3u8?token=demo
#EXTINF:-1,GEM Food
https://ib.abntv.live/hls/example.m3u8
#EXTINF:-1,GEM Food 2
https://third.example.org/another.m3u8"""
        rows = [dict(id="GEMFood.tr",url="https://ib.abntv.live/hls/gemfood.m3u8")]
        self.assertEqual(list(matches(data, rows)), [("GEMFood.tr", "second.example.org", 3)])

    def test_persian_labels_and_conflicts(self):
        rows = [dict(id=station, url="https://ib.abntv.live/one.m3u8")
                for station in ("GEMFood.tr","GEMFood2.tr","GEMFit.tr")]
        body = """#EXTINF:-1 group-title="Food, Iran",جم آشپزی ۲ (720p)
https://example.org/b.m3u8
#EXTINF:-1,جم فیتنس HD
https://example.net/c.m3u8
#EXTINF:-1 tvg-id="GEMFood.tr",GEM Food 2
https://example.com/mismatch.m3u8"""
        self.assertEqual(list(matches(body,rows)),[
            ("GEMFood2.tr","example.org",2),("GEMFit.tr","example.net",4)])

    def test_multilingual_metadata_deduplication_and_required_headers(self):
        rows = [dict(id=s,url="https://ib.abntv.live/live.m3u8")
                for s in ("GEMFit.tr","GEMFood.tr","GEMFood2.tr")]
        text = """#EXTINF:-1 tvg-name='جم فیت',IR | GEM Fit [HD]
https://other.example.org/fit.m3u8
#EXTINF:-1 tvg-id="gemfit.tr@Main",Station 1
https://other.example.org/fit2.m3u8
#EXTINF:-1 tvg-name="GEM Food 2",GEM Food
https://other.example.org/mismatch.m3u8
#EXTINF:-1,GEM Fit
https://alternate.abntv.live/fit.m3u8
#EXTINF:-1,GEM Fit
#EXTVLCOPT:http-referrer=https://example.org/
https://blocked.example.org/fit.m3u8
#EXTINF:-1 tvg-id="gemfood2.tr@Main",Cooking
https://other.example.org/food.m3u8
#EXTINF:-1 tvg-id="GEMRiver.tr",GEM Food
https://other.example.org/conflict.m3u8"""
        self.assertEqual(list(matches(text,rows)),[
            ("GEMFit.tr","other.example.org",2), ("GEMFood2.tr","other.example.org",13)])

    def test_distinct_stations_and_expiry(self):
        now = 1798473600
        feed = SimpleNamespace(__name__="sample", collect=lambda t:[
            ("GEMFood.tr",t-100,t+60,"One"), ("GEMFood.tr",t+60,t+120,"Two"),
            ("GEMFit.tr",t+90000,t+95000,"Three")])
        blob = build([feed],now)
        ids = {"GEMFood.tr","GEMFit.tr"}
        counts, current, upcoming, day = audit(blob, now, ids)
        self.assertEqual(sum(counts.values()), 3)
        self.assertEqual(current & upcoming, {"GEMFood.tr"})
        self.assertEqual(day, current)
        self.assertEqual(set(audit(blob, now+120, ids)[0]), {"GEMFit.tr"})


if __name__ == "__main__":
    unittest.main()
