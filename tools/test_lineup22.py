import json
import unittest

from lineup22 import TOOLS, encode


class Lineup(unittest.TestCase):
    def test_release(self):
        rows = json.loads((TOOLS/"daily22.json").read_bytes())
        self.assertEqual(json.loads(encode(rows))[-len(rows):], rows)
        for bad in (rows * 2, [dict(rows[0], url="https://localhost/live.m3u8")],
                    [dict(rows[0], lang="x")], [dict(rows[0], id="GEMFit.tr")],
                    [dict(rows[0], url=rows[0]["url"]+"?x=1")], [dict(rows[0], name="")]):
            with self.assertRaises(ValueError):
                encode(bad)

    def test_candidate_review_is_separate_and_deduplicated(self):
        from discover22 import candidates
        ids = ["News.ir", "Sports.tr", "Excluded.ir", "Other.de"]
        data = dict(channels=[dict(id=i, closed=None, is_nsfw=False,
                    categories=["sports"] if i == "Sports.tr" else []) for i in ids],
                    streams=[dict(channel=i, feed=None, url="https://test.example/"+i+".m3u8") for i in ids],
                    blocklist=[dict(channel="Excluded.ir")],
                    feeds=[dict(channel=i, id="Main", is_main=True, languages=["fas"]) for i in ids if i.endswith(".ir")])
        data["streams"] *= 2
        rows = list(candidates(data, {"News.ir"}, set()))
        self.assertEqual([(r["id"], r["kind"]) for r in rows], [("News.ir","alternate"),("Sports.tr","new")])
        self.assertTrue(all("url" not in r for r in rows))
