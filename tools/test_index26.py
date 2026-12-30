import json
import unittest

import discovery24 as review
import index26 as index
import manifest24 as health


class PublicReview(unittest.TestCase):
    def test_only_regular_files_from_allowed_trees(self):
        good = dict(path="streams/ir.m3u",type="blob",mode="100644",size=150)
        bad = [dict(good,mode="120000"),dict(good,path="../ir.m3u"),dict(good,size=10**8)]
        url = "https://raw.githubusercontent.com/iptv-org/iptv/HEAD/streams/ir.m3u"
        fetch = lambda url: json.dumps(dict(tree=[good]+bad if "/iptv-org/" in url else []))
        sources, errors = index.expand([],fetch)
        self.assertEqual(list(sources.values()),[url])
        self.assertEqual(errors,{})
        self.assertFalse(index.expand([url.replace("/HEAD/","/master/")],fetch)[0])

    def test_json_variants_skip_private_rows_and_deduplicate(self):
        url = "https://example.org/family.m3u8"
        rows = [dict(id="X.ir",name="Example",urls=[url,url,None]),
                dict(channel="Y.ir",url=url+"?token=123"),
                dict(channel="Z.ir",url=url,headers={"Origin":"test"}),
                dict(channel="A.ir",url=url,isvip=1),
                {"tvg-id":"B.ir@HD","url":url}]
        for body in [rows,dict(streams=rows)]:
            leads = list(index.structured(json.dumps(body)))
            self.assertEqual([(n,r["channel"]) for n,r in leads],[(1,"X.ir"),(5,"B.ir")])
        with self.assertRaises(ValueError):
            list(index.structured('{"link":"https://elsewhere.example"}'))

    def test_search_is_review_only(self):
        calls = []
        def fetch(url):
            calls.append(url)
            return json.dumps(dict(items=[dict(full_name=name) for name in
                                         ("sample/live","../escape","bad/a?query","sample/live")]))
        self.assertEqual(index.repositories(fetch),(["sample/live"],{}))
        self.assertTrue(all(u.startswith(index.API+"search/repositories?") for u in calls))

    def test_directory_skips_private_and_opaque_rows(self):
        url="https://cp12.adabmedia.com/hls/gmfit/stream.m3u8"
        good=dict(channel_name_en="GEM Fit",isvip=0,channel_url=url)
        others=[dict(good,channel_url=url+"?key=123"),dict(good,isvip=1),dict(good,channel_url="https://example.org/live.m3u8")]
        data=json.dumps(dict(channels=others+[dict(good,sources=[good]+others)]))
        rows=list(index.persian_directory(data))
        self.assertEqual([(n,r["url"]) for n,r in rows],[(4,url)])

    def test_language_is_looked_up_by_station_not_the_feed_id(self):
        data=dict(channels=[],blocklist=[],streams=[],feeds=[dict(id="SD",channel="Example.ir",languages=["fas"])])
        entries = [(2,dict(url="https://test.example/live.m3u8",channel="Example.ir",title="Example"))]
        self.assertEqual(review.analyze(data,[],{},[("sample",entries)])["review"][0]["kind"],"new")

    def test_reports_separate_gaps_from_new_leads(self):
        rows=dict(review=[dict(kind="new",ref="a"*24),dict(kind="conflict",ref="b"*24)])
        summary,state=review.changes(rows,None)
        self.assertFalse(summary["baseline"])
        self.assertEqual(state,["a"*24])
        self.assertEqual(review.changes(rows,["d"*24])[0],
                         dict(baseline=True,observed=1,added=state,notObserved=["d"*24]))

    def test_seven_day_history_expires_and_retries_never_ship(self):
        state={}
        for slot in range(15):
            row=dict(ref="a"*24,advanced=slot>0)
            state=health.history([row],state,slot*43200)
        self.assertEqual(row["window168h"],dict(observed=14,advancing=14,expected=14))
        _,paths=review.catalog()
        self.assertTrue(all(r["url"] not in paths for r in health.RECHECK))
