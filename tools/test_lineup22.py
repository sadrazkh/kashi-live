import hashlib
import json
import subprocess
import sys
import tempfile
from pathlib import Path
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

    def test_published_pack_combinations_match_the_legacy_feed(self):
        packs = json.loads((TOOLS / "packs23.json").read_bytes())
        self.assertEqual(set(packs), {"europe", "america", "caucasus", "world"})
        with tempfile.TemporaryDirectory() as tmp:
            folder = Path(tmp)
            target = folder / "channels.json"
            subprocess.run([sys.executable, "-B", str(TOOLS / "lineup22.py"), str(target)], check=True)
            edition = json.loads((folder / "edition.json").read_bytes())
            links = json.loads((folder / "links.json").read_bytes())
            self.assertEqual(len(links),24)
            for row in json.loads((TOOLS / "gem30.json").read_bytes()):
                self.assertIn(dict(id=row["id"], url=row["url"]), links)
            self.assertTrue(all(set(r)=={"id","url"} for r in links))
            self.assertEqual(edition["version"], 1)
            self.assertEqual(edition["base"], json.loads(target.read_bytes()))
            self.assertEqual(set(edition["packs"]), set(packs))
            for name, expected in packs.items():
                data = (folder / (name + ".json")).read_bytes()
                self.assertEqual(hashlib.sha256(data).hexdigest(), edition["packs"][name])
                self.assertEqual(json.loads(data), expected)
                self.assertLessEqual(len(data), 65536)
            for mask in range(1 << len(packs)):
                rows = list(edition["base"])
                for i, group in enumerate(packs.values()):
                    if mask & (1 << i):
                        rows.extend(group)
                for field in ("id", "url"):
                    self.assertEqual(len(rows), len({row[field] for row in rows}), (mask, field))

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
