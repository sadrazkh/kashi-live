"""Run from project root with python -B tools/test_backups.py."""
from collections import defaultdict
from contextlib import closing
import pathlib
import sqlite3
import unittest
from urllib.parse import urlsplit
import sys

from build_backups import ASSET, DATABASE, EXACT, PRIMARY, EDGE, build, generate, reviewed
from build_catalog import accepted


class BackupsTest(unittest.TestCase):
    def test_assets(self):
        with closing(sqlite3.connect(DATABASE.as_uri() + "?mode=ro", uri=True)) as db:
            hosts = defaultdict(set)
            entries = ASSET.read_text(encoding="utf-8").splitlines()
            self.assertLess(ASSET.stat().st_size, 65536)
            supplement = {(row["id"],row["url"]) for row in reviewed()}
            self.assertEqual(len(entries), 144 + len(supplement))
            for line in entries:
                key, anchor, feed, lang, quality, url = line.split("\t")
                original = db.execute("SELECT url,feed,lang FROM stream WHERE id=?", (key,)).fetchall()
                self.assertIn((anchor,feed,lang), original)
                self.assertTrue(accepted({"url": url}))
                host = urlsplit(url).hostname
                self.assertNotIn(host, hosts[key] | {urlsplit(row[0]).hostname for row in original})
                hosts[key].add(host)
                self.assertLessEqual(len(hosts[key]) + len(original), 5)
                if (key,url) in supplement:
                    supplement.remove((key,url))
                    self.assertEqual(lang,"fas")
                elif key in EXACT:
                    self.assertEqual(url, EXACT[key])
                else:
                    self.assertEqual(PRIMARY.fullmatch(anchor)[1], EDGE.fullmatch(url)[1])
                    self.assertEqual(quality, EDGE.fullmatch(url)[2] + "p")
            self.assertFalse(supplement)
            self.assertEqual(len(hosts),74)

    def test_reject_mismatch_header_duplicate_and_unsuitable_endpoint(self):
        tag = '#EXTINF:-1 tvg-id="IRIB1.ir" tvg-language="fas",Station'
        url = 'https://live-aburayhan1108.telewebion.ir/ek/tv1/live/720p/index.m3u8'
        with closing(sqlite3.connect(DATABASE.as_uri() + "?mode=ro", uri=True)) as db:
            lines = [tag, url, tag, url.replace("720p","1080p"), tag,url]
            self.assertEqual([url], [row.split("\t")[-1] for row in build(db,lines)])
            for bad in ([tag,'#EXTVLCOPT:http-referrer=https://example.org',url],
                        [tag.replace("fas","eng"),url], [tag,url.replace("tv1","tv2")],
                        [tag,url+"?token=temp"], [tag,url.replace("https:","http:")],
                        [tag,url.replace("telewebion.ir","example.org")]):
                self.assertEqual([],build(db,bad))


if __name__ == "__main__":
    if len(sys.argv) == 2 and not sys.argv[1].startswith("-"):
        if generate(pathlib.Path(sys.argv.pop())) != ASSET.read_bytes():
            raise SystemExit("Replayed snapshot differs from bundled backup paths")
    unittest.main()
