"""Run offline from the project root with python -B tools/test_catalog.py."""
import hashlib
import json
import sqlite3
import unittest

from build_catalog import DATABASE, TOOLS, accepted, add_satellites, keys, normalize, populate, verify_inputs


class CatalogTests(unittest.TestCase):
    def setUp(self):
        self.db = sqlite3.connect(DATABASE.as_uri() + "?mode=ro", uri=True)
        self.addCleanup(self.db.close)

    def test_reviewed_sports(self):
        data = (TOOLS / "sports16.json").read_bytes()
        self.assertEqual(self.db.execute("SELECT sha256 FROM provenance WHERE source='sports16'").fetchone(),
                         (hashlib.sha256(data).hexdigest(),))
        for row in json.loads(data):
            values = self.db.execute("SELECT langs,cats,fa,url FROM channel JOIN stream USING(id) WHERE id=? AND rank=0",
                                     (row["id"],)).fetchall()
            self.assertEqual(values, [(row["lang"], "sports", row["fa"], row["url"])])

    def test_extra_channels_17(self):
        data = (TOOLS / "free17.json").read_bytes()
        self.assertEqual(self.db.execute("SELECT sha256 FROM provenance WHERE source='free17'").fetchone(),
                         (hashlib.sha256(data).hexdigest(),))
        for row in json.loads(data):
            found = self.db.execute("SELECT cats,fa FROM channel JOIN stream USING(id) WHERE id=? AND url=?",
                                    (row["id"],row["url"])).fetchone()
            self.assertEqual(found, (row["cats"],row["fa"]),row["id"])

    def test_extra_channels_18(self):
        data = (TOOLS / "free18.json").read_bytes()
        self.assertEqual(self.db.execute("SELECT sha256 FROM provenance WHERE source='free18'").fetchone(),
                         (hashlib.sha256(data).hexdigest(),))
        for row in json.loads(data):
            found = self.db.execute("SELECT cats,fa FROM channel JOIN stream USING(id) WHERE id=? AND url=?",
                                    (row["id"],row["url"])).fetchone()
            self.assertEqual(found, (row["cats"],row["fa"]),row["id"])

    def test_reviewed_channel_supplements(self):
        q = self.db.execute
        arrivals = []
        for source in ("farsi21", "sports21", "free21", "farsi22", "sports22", "free22", "supplement23", "dari23b", "farsi23", "sports23", "sports24", "farsi24", "routes25", "sport25", "gem26", "farsi26", "sport26", "gem27", "farsi27", "sport27", "farsi28", "sport28", "farsi29", "sport29", "farsi30", "gem30", "sport30", "nature31", "farsi32", "sports32", "global32"):
            raw = (TOOLS / (source + ".json")).read_bytes()
            digest = q("SELECT sha256 FROM provenance WHERE source=?", (source,)).fetchone()
            self.assertEqual(digest, (hashlib.sha256(raw).hexdigest(),))
            for row in json.loads(raw):
                i = row["id"]
                with self.subTest(channel=i):
                    found = q("SELECT country, cats, fa, lang FROM channel JOIN stream USING(id) "
                              "WHERE id=? AND url=?", (i, row["url"])).fetchone()
                    self.assertEqual(found, (row["country"], row["cats"], row["fa"], row["lang"]))
                    for label in ("name", "fa"):
                        self.assertIsNotNone(q("SELECT 1 FROM term WHERE id=? AND k=?",
                                               (i, normalize(row[label]))).fetchone())
                    self.assertEqual(q("SELECT count(*) FROM stream WHERE url=?", (row["url"],)).fetchone(), (1,))
                    rank = q("SELECT rank FROM stream WHERE url=?", (row["url"],)).fetchone()[0]
                    self.assertEqual(rank > 0, bool(row.get("alternate")))
                    if source.endswith("32") and not row.get("alternate"):
                        arrivals.append(i)
        listed = (DATABASE.parent / "arrivals.txt").read_text(encoding="utf8").splitlines()
        self.assertEqual(arrivals, listed)
        sources = q("SELECT DISTINCT url FROM stream WHERE id='IranPress.ir' AND lang='fas'").fetchall()
        self.assertGreaterEqual(len(sources), 2)

    def test_asset_is_consistent(self):
        q = self.db.execute
        self.assertEqual(q("PRAGMA integrity_check").fetchone()[0], "ok")
        self.assertEqual(q("PRAGMA user_version").fetchone()[0], 1)
        self.assertEqual(q("SELECT count(*) FROM provenance").fetchone()[0], 42)
        self.assertGreater(q("SELECT count(*) FROM channel").fetchone()[0], 0)
        for table in ("term", "stream"):
            for left, right in ((table, "channel"), ("channel", table)):
                self.assertIsNone(q(f"SELECT id FROM {left} EXCEPT SELECT id FROM {right}").fetchone())
        self.assertIsNone(q("""SELECT id FROM stream GROUP BY id
                          HAVING count(DISTINCT rank) <> count(*) OR min(rank) <> 0
                          OR max(rank) <> count(*) - 1 OR count(DISTINCT url) <> count(*)""").fetchone())
        self.assertIsNone(q("SELECT k FROM term WHERE k='' OR kind NOT IN (0,1)").fetchone())
        for url, in q("SELECT url FROM stream"):
            self.assertTrue(accepted({"url": url}))

    def test_persian_supplement_matches_bundled_channels(self):
        raw = (TOOLS / "reviewed9.json").read_bytes()
        digest = self.db.execute("SELECT sha256 FROM provenance WHERE source='supplement'").fetchone()
        self.assertEqual(digest, (hashlib.sha256(raw).hexdigest(),))
        entries = json.loads(raw)
        ids = {r["id"] for r in entries}
        self.assertEqual(len(ids), len(entries))
        self.assertEqual(len({r["url"] for r in entries}), len(entries))
        self.assertGreaterEqual(sum(i.startswith("GEM") for i in ids), 13)
        self.assertTrue(ids.isdisjoint({"GEMSport.tr", "Manoto.uk"}))
        for r in entries:
            with self.subTest(channel=r["id"]):
                row = self.db.execute("""SELECT name,fa,country,cats,lang FROM channel JOIN stream USING(id)
                    WHERE id=? AND url=?""", (r["id"], r["url"])).fetchone()
                self.assertEqual(row, (r["name"], r["fa"], r["country"], r["cats"], "fas"))
                for name in (r["name"], r["fa"]):
                    self.assertIsNotNone(self.db.execute("SELECT 1 FROM term WHERE k=? AND id=? AND kind=0",
                                                         (normalize(name), r["id"])).fetchone())

    def test_supplement_respects_review_and_blocklist(self):
        rows = json.loads((TOOLS / "reviewed9.json").read_bytes())
        approved = {(r["id"], r["url"]) for r in rows[:2]}
        data = dict(channels=[], feeds=[], streams=[], blocklist=[{"channel": rows[0]["id"]}])
        hashes = {}
        add_satellites(data, hashes, approved)
        self.assertNotIn("supplement", hashes)
        db = sqlite3.connect(":memory:")
        self.addCleanup(db.close)
        populate(db, data, hashes, approved)
        self.assertEqual(db.execute("SELECT id FROM channel").fetchall(), [(rows[1]["id"],)])

    def test_reviewed_channels_14(self):
        raw = (TOOLS / "candidates14.json").read_bytes()
        digest = self.db.execute("SELECT sha256 FROM provenance WHERE source='persian14'").fetchone()
        self.assertEqual(digest, (hashlib.sha256(raw).hexdigest(),))
        for item in json.loads(raw):
            row = self.db.execute("SELECT fa,lang FROM channel JOIN stream USING(id) WHERE id=? AND url=?",
                                  (item["id"], item["url"])).fetchone()
            self.assertEqual(row, (item["fa"], "fas"))

    def test_persian_additions(self):
        raw = (TOOLS / "persian10.json").read_bytes()
        digest = self.db.execute("SELECT sha256 FROM provenance WHERE source='persian10'").fetchone()
        self.assertEqual(digest, (hashlib.sha256(raw).hexdigest(),))
        for row in json.loads(raw):
            match = self.db.execute("SELECT fa,lang FROM channel JOIN stream USING(id) WHERE id=? AND url=?",
                                    (row["id"],row["url"])).fetchone()
            self.assertEqual((row["fa"],"fas"),match,row["id"])

    def test_reviewed_persian_11(self):
        raw = (TOOLS / "persian11.json").read_bytes()
        digest = self.db.execute("SELECT sha256 FROM provenance WHERE source='persian11'").fetchone()
        self.assertEqual(digest, (hashlib.sha256(raw).hexdigest(),))
        for row in json.loads(raw):
            fa,langs = self.db.execute("SELECT fa,langs FROM channel JOIN stream USING(id) WHERE id=? AND url=?",
                                       (row["id"],row["url"])).fetchone()
            self.assertEqual(row["fa"],fa)
            self.assertIn("fas",langs.split(","))

    def test_indexes(self):
        for sql in ("SELECT id FROM term WHERE k>='bbc' AND k<'bbd' LIMIT 20",
                    "SELECT url FROM stream WHERE id='BBCPersian.uk' ORDER BY rank"):
            plan = " ".join(r[3] for r in self.db.execute("EXPLAIN QUERY PLAN " + sql))
            self.assertIn("SEARCH", plan)
            self.assertNotIn("TEMP B-TREE", plan)
        plan = self.db.execute("EXPLAIN QUERY PLAN SELECT id FROM channel ORDER BY priority DESC,id LIMIT 20")
        self.assertIn("priority_index", " ".join(r[3] for r in plan))

    def test_pinned_build_detects_missing_and_changed_exports(self):
        hashes = dict(self.db.execute("SELECT source,sha256 FROM provenance"))
        verify_inputs(DATABASE, hashes)
        name = next(iter(hashes))
        hashes[name] = "0" * 64
        with self.assertRaisesRegex(ValueError, "Source digest mismatch"):
            verify_inputs(DATABASE, hashes)
        del hashes[name]
        with self.assertRaisesRegex(ValueError, "Source digest mismatch"):
            verify_inputs(DATABASE, hashes)

    def test_normalization_and_suffixes(self):
        self.assertEqual(normalize("شَبَكَـه‌ ۳"), normalize("شبکه ٣"))
        self.assertEqual(normalize("آي‌فيلم ۲"), normalize("ای فیلم2"))
        self.assertEqual(normalize("TV 5 +"), "tv5+")
        self.assertEqual(keys(["BBC Persian", "persian"]), {"bbcpersian": 0, "persian": 0})
        self.assertEqual(keys(["France 24"]), {"france24": 0, "24": 1})

    def test_reference_cases_have_a_searchable_target(self):
        # This checks vocabulary coverage; Android's ranking engine is tested separately.
        cases = json.loads((TOOLS / "cases.json").read_text(encoding="utf-8"))
        self.assertEqual(len(cases), 62)
        for c in cases:
            with self.subTest(query=c["query"]):
                query = normalize(c["query"])
                key_rows = self.db.execute("SELECT k FROM term WHERE id=? AND kind=0", (c["expected_channel_id"],))
                targets = {key for key, in key_rows}
                if query not in targets:
                    # Each intentional misspelling in this fixture removes exactly one letter.
                    self.assertTrue(any(query == key[:j] + key[j+1:] for key in targets for j in range(len(key))))

    def test_url_filter(self):
        good = "https://live.example.com/news/live.m3u8"
        self.assertTrue(accepted({"url": good}))
        self.assertTrue(accepted({"url": "https://video.example.org/1.mpd"}))
        for url in ("http://example.org/a.m3u8", "https://127.0.0.1/a.m3u8", good+"?token=x",
                    "https://foo@example.org/live.mpd", "https://example.org/index.html",
                    "https://example.org:80/a.mpd", "https://host.local/a.mpd",
                    "https://example.org/auth%3Dx/live.m3u8", "https://jmp2.uk/a.m3u8",
                    "https://example.org/%2e%2e/live.m3u8", "https://a..org/x.mpd",
                    "https://bad-.org/x.mpd", "https://example.org/%0D%0A/x.mpd", None):
            self.assertFalse(accepted({"url": url}))
        for key in ("referrer", "user_agent"):
            self.assertFalse(accepted({"url": good, key: "custom"}))

    def test_blocklist_and_reviewed_pairs(self):
        channels = [dict(id=k, name=k, country="GB", is_nsfw=k=="adult",
                         closed="2024" if k=="closed" else None, categories=[], alt_names=[])
                    for k in ("active", "adult", "closed", "blocked", "unreviewed")]
        urls = [(c["id"], "https://example.com/" + c["id"] + ".m3u8") for c in channels]
        data = dict(channels=channels, blocklist=[{"channel":"blocked"}],
                    feeds=[dict(channel="active", id="Main", is_main=True, languages=["fas"])],
                    streams=[dict(channel=k, url=u, feed=None, labels=[]) for k, u in urls])
        db = sqlite3.connect(":memory:")
        self.addCleanup(db.close)
        populate(db, data, {}, set(urls[:-1]))
        self.assertEqual(db.execute("SELECT id,feed,lang FROM stream").fetchall(), [("active","Main","fas")])


if __name__ == "__main__":
    unittest.main()
