"""Offline checks for the Kashi Live data publisher."""
import gzip
import hashlib
import json
from pathlib import Path
import tempfile
import unittest
import xml.etree.ElementTree as ET

import static_feed as feed

NOW = feed.stamp("20260607081500Z")
VALID = b"""<tv>
<programme channel="IRIB1.ir" start="202606071130 +0330" stop="202606071200 +0330">
  <title>Morning</title><title lang="fa">News</title><desc>omit</desc>
</programme>
<programme channel="IRIB1.ir" start="202606070600" stop="202606070700"><title>Expired</title></programme>
<programme channel="IRIB1.ir" start="202606090815" stop="202606090900"><title>Too far</title></programme>
<programme channel="Unknown" start="202606070800" stop="202606070900"><title>Other</title></programme>
</tv>"""


class PublisherTest(unittest.TestCase):
    def test_only_current_titles_with_exact_ids(self):
        result = ET.fromstring(feed.trim(feed.packed(VALID), {"IRIB1.ir"}, NOW))
        self.assertEqual(len(result), 1)
        self.assertEqual(result[0].get("start"), "20260607080000 +0000")
        self.assertEqual(result[0].findtext("title"), "News")
        self.assertIsNone(result[0].find("desc"))

    def test_manifest_hashes_sizes_and_deterministic_replay(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "fa.xml").write_bytes(VALID)
            feed.build(root / "a", NOW, guides=root)
            feed.build(root / "b", NOW, guides=root)
            manifest = json.loads((root / "a/manifest.json").read_text())
            self.assertEqual(manifest.pop("schema"), 1)
            self.assertEqual(manifest.pop("generated_at"), NOW)
            for name, limit in [("channels.db.gz", 2000000), ("logos.tsv.gz", 400000),
                                ("epg/fa.xml.gz", feed.XML_MAX)]:
                data = (root / "a" / name).read_bytes()
                self.assertEqual(manifest[name], hashlib.sha256(data).hexdigest())
                self.assertEqual(data, (root / "b" / name).read_bytes())
                self.assertLessEqual(len(data), limit)
                self.assertTrue(gzip.decompress(data))

    def test_expired_snapshot_never_replaces_previous(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "fa.xml").write_bytes(VALID)
            feed.build(root / "current", NOW, guides=root)
            prior = (root / "current/manifest.json").read_bytes()
            with self.assertRaises(FileExistsError):
                feed.build(root / "current", NOW)
            with self.assertRaises(ValueError):
                feed.build(root / "next", NOW + 3 * 86400, guides=root)
            self.assertFalse((root / "next").exists())
            self.assertEqual(prior, (root / "current/manifest.json").read_bytes())

    def test_sources_fill_gaps_but_never_overwrite_higher_priority(self):
        other = VALID.replace(b"News", b"Other")
        later = other.replace(b"071130", b"071200").replace(b"stop=\"202606071200", b"stop=\"202606071230")
        merged = ET.fromstring(feed.combine([b"<tv/>", VALID, other, later], {"IRIB1.ir"}, NOW))
        self.assertEqual([item.findtext("title") for item in merged], ["News", "Other"])
        with self.assertRaises(ValueError):
            feed.combine([b"<tv/>", b"invalid"], {"IRIB1.ir"}, NOW)

    def test_bad_feeds_are_rejected(self):
        for data in [b'<!DOCTYPE tv [<!ENTITY x "title">]><tv/>', b"<tv/>", b"<tv>", b"\x1f\x8b"]:
            with self.assertRaises((ValueError, ET.ParseError, EOFError, OSError)):
                feed.trim(data, {"IRIB1.ir"}, NOW)


if __name__ == "__main__":
    unittest.main()
