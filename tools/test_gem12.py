"""Offline checks for the reviewed GEM playlist monitor."""
import unittest
from unittest.mock import Mock, patch

from check_alternates10 import sample, sequence
from gem12 import audit, inventory, select


class GemMonitorTest(unittest.TestCase):
    def test_inventory_and_backups(self):
        primary = [r for r in inventory() if r["role"] == "primary"]
        self.assertEqual(18, len(primary))
        self.assertEqual(20, sum(r["role"] == "backup" for r in inventory()))
        candidate = dict(id="GEMFit.tr", url="https://tv.example.org/fit.m3u8")
        self.assertEqual("backup", select(primary, [candidate])[-1]["role"])
        for bad in (dict(candidate, id="GEMUnknown.tr"), primary[0],
                    dict(candidate, url="https://tv.example.org/fit.m3u8?secret=a"),
                    dict(candidate, url="http://tv.example.org/fit.m3u8")):
            with self.assertRaises(ValueError):
                select(primary, [bad])

    def test_requires_progress(self):
        rows = inventory()[:4]
        first, second = [5, 6, 7, 8], [6, 6, 5, "HTTP 403"]
        values = dict(zip((r["id"] for r in rows), first))
        def pause(seconds):
            self.assertEqual(15, seconds)
            values.update(zip((r["id"] for r in rows), second))
        results = audit(rows, lambda row: values[row["id"]], pause)
        self.assertEqual([True, False, False, False], [r["advanced"] for r in results])
        self.assertTrue(all("url" not in r for r in results))

    def test_playlist_only_no_redirect(self):
        body = b"#EXTM3U\n#EXT-X-MEDIA-SEQUENCE:7\n#EXTINF:6,\nmovie.ts\n"
        self.assertIsNone(sequence(body + b"#EXT-X-ENDLIST\n"))
        self.assertIsNone(sequence(body + b"x" * 16384))
        self.assertIsNone(sequence(body + b"#EXT-X-KEY:METHOD=AES-128"))
        self.assertIsNone(sequence(body + b"#EXT-X-SESSION-KEY:METHOD=SAMPLE-AES"))
        for status, result in [(200, 7), (302, "HTTP 302")]:
            with patch("check_alternates10.http.client.HTTPSConnection") as connection:
                client = connection.return_value
                response = client.getresponse.return_value.__enter__.return_value
                response.status = status
                response.read = Mock(return_value=body)
                self.assertEqual(result, sample(dict(url="https://tv.example.org/live.m3u8")))
                client.request.assert_called_once_with("GET", "/live.m3u8")
                client.close.assert_called_once()
                if status == 200:
                    response.read.assert_called_once_with(16385)
                else:
                    response.read.assert_not_called()


if __name__ == "__main__":
    unittest.main()
