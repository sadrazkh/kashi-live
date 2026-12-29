import unittest
from contextlib import redirect_stdout
from io import StringIO
from types import SimpleNamespace
from unittest.mock import patch

import gemwatch14
from coverage14 import audit
from gemwatch14 import matches
from persian_feed import build


class Watch(unittest.TestCase):
    def test_missing_services_may_share_the_primary_provider(self):
        rows = gemwatch14.inventory()
        self.assertEqual(len(set(gemwatch14.MISSING)),20)
        self.assertTrue(set(gemwatch14.MISSING).isdisjoint(r["id"] for r in rows))
        body = """#EXTINF:-1,GEM Fit
https://ib.abntv.live/hls/otherfit.m3u8
#EXTINF:-1,GEM Series +
https://ib.abntv.live/hls/seriesplus.m3u8
#EXTINF:-1 tvg-id="GEMSeries.tr",GEM Series +
https://station.example.org/conflicting.m3u8
#EXTINF:-1,GEM River
https://station.example.org/live.m3u8
#EXTINF:-1,GEM TV
https://station.example.org/unknown.m3u8
#EXTINF:-1,GEM River Plus
https://station.example.org/live.m3u8?session=secret"""
        self.assertEqual(list(matches(body, rows)), [
            ("GEMSeriesPlus.tr", "ib.abntv.live", 4),
            ("GEMRiver.tr", "station.example.org", 8)])

    def test_gem_pair_list(self):
        urls = list(gemwatch14.DIRECTORIES.values())
        self.assertEqual(len(set(urls)), len(urls))
        body = """GEM Fit,https://a.example.org/fit.m3u8
GEM Food,https://b.example.org/food.m3u8?session=secret
GEM Food,https://a.example.org/food.m3u8
GEM Fit,https://ib.abntv.live/hls/gemfit.m3u8"""
        with patch.object(gemwatch14, "read", return_value=body):
            rows = gemwatch14.inventory()
            error, found = gemwatch14.inspect_directory(gemwatch14.TWO_COLUMN, rows)
            self.assertIsNone(error)
            self.assertEqual(found, [("GEMFit.tr","a.example.org",2), ("GEMFood.tr","a.example.org",6)])
            self.assertEqual(gemwatch14.inspect_directory("https://example.org/all", rows)[1], [])

    def test_unavailable_directories_are_separate_from_zero_matches(self):
        lists = {s: f"https://example.org/{s}.m3u" for s in ("empty", "html", "fail", "ok")}
        responses = dict(zip(lists.values(), ["#EXTM3U", "<html>Rate limit</html>", TimeoutError(),
                     "#EXTM3U\n#EXTINF:-1,Other TV\nhttps://example.org/view.m3u8"]))

        def fetch(url):
            result = responses[url]
            if isinstance(result, Exception):
                raise result
            return result

        output = StringIO()
        with patch.object(gemwatch14, "DIRECTORIES", lists), \
                patch.object(gemwatch14, "read", side_effect=fetch), \
                redirect_stdout(output):
            gemwatch14.audit()
        report = output.getvalue()
        self.assertIn("Directories with EXTINF records: 1/4.", report)
        self.assertEqual(report.count("found 0 possible matches"), 1)
        self.assertEqual(report.count("unavailable"), 3)

    def test_directories_do_not_turn_repeated_leads_into_distinct_hosts(self):
        lists = {"list A": "https://a.example.org/all.m3u",
                 "list B": "https://b.example.org/all.m3u"}
        body = """#EXTINF:-1,GEM Fit
https://mirror.example.org/private-path.m3u8
#EXTINF:-1,GEM Food
https://mirror.example.org/food.m3u8
#EXTINF:-1,GEM Food
https://relay.example.org/https://ib.abntv.live/food.m3u8
#EXTINF:-1,GEM Fit
https://other.example.org/live.m3u8?session=private
#EXTINF:-1,GEM Fit
https://relay.workers.dev/fit.m3u8"""
        output = StringIO()
        with patch.object(gemwatch14, "DIRECTORIES", lists), \
                patch.object(gemwatch14, "read", return_value=body) as fetch, \
                redirect_stdout(output):
            gemwatch14.audit()
        self.assertCountEqual([call.args[0] for call in fetch.call_args_list], list(lists.values()))
        report = output.getvalue()
        self.assertEqual(report.count("found 2 possible matches"), 2)
        self.assertIn("pairs across available lists: 2.", report)
        self.assertNotIn("private", report)
        self.assertNotIn("relay", report)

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

    def test_quoted_commas_and_unrecognized_editions(self):
        body = """#EXTINF:-1 group-title='Food, Iran',GEM Fit
https://first.example.org/view.m3u8
#EXTINF:-1 group-title="Shows, Iran" tvg-name="GEM Food 2",GEM Food 2
https://second.example.org/view.m3u8
#EXTINF:-1 group-title='Food, Iran' tvg-id='GEMFood.tr',GEM Food 2
https://third.example.org/view.m3u8
#EXTINF:-1 tvg-id="GEMFood.tr",GEM Food 3
https://fourth.example.org/view.m3u8
#EXTINF:-1 tvg-name="جم فود ۳",GEM Food
https://fifth.example.org/view.m3u8"""
        self.assertEqual(list(matches(body,gemwatch14.inventory())), [
            ("GEMFit.tr","first.example.org",2),("GEMFood2.tr","second.example.org",4)])

    def test_directory_set_and_rejection_of_hls_playlists(self):
        urls = list(gemwatch14.DIRECTORIES.values())
        self.assertEqual(len(set(urls)), len(urls))
        self.assertGreaterEqual(len(urls), 30)
        self.assertTrue(all(url.startswith("https://") for url in urls))
        for tag in ("TARGETDURATION", "KEY", "SESSION-KEY", "STREAM-INF"):
            body = f"#EXTM3U\n#EXT-X-{tag}:8\n#EXTINF:8,GEM Fit\nhttps://sample.example.org/a.m3u8"
            with patch.object(gemwatch14, "read", return_value=body) as fetch:
                result = gemwatch14.inspect_directory(urls[0], gemwatch14.inventory())
                self.assertEqual(result, ("HLS manifest", []))
                fetch.assert_called_once_with(urls[0])

    def test_flag_and_bracket_prefixes_keep_editions_separate(self):
        text = """#EXTINF:-1,🇮🇷 GEM Fit [FHD]
https://sample.example.org/fit.m3u8
#EXTINF:-1,[IR] GEM Food ۲ HD
https://sample.example.org/two.m3u8
#EXTINF:-1 tvg-name="GEM Food",[FA] GEM Food ۲ HD
https://sample.example.org/conflict.m3u8
#EXTINF:-1,IRAN | GEM Food HD
https://sample.example.org/food.m3u8"""
        self.assertEqual(list(matches(text, gemwatch14.inventory())), [
            ("GEMFit.tr", "sample.example.org", 2),
            ("GEMFood2.tr", "sample.example.org", 4),
            ("GEMFood.tr", "sample.example.org", 8)])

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
