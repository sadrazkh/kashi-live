import json
import unittest
from unittest.mock import patch
import satellite10 as sat


class SatelliteTest(unittest.TestCase):
    def test_only_current_mapped_shows(self):
        row = dict(title="Episode", actualFrom="2026-12-28T10:00:00Z", actualTo="2026-12-28T11:00:00Z")
        def read(url):
            if "shahid" in url:
                return json.dumps(dict(items=[dict(channelId="418308", items=[row]),
                                              dict(channelId="other", items=[row])]))
            return '{"date":"2000-01-01","programs":[]}'
        with patch.object(sat, "read", read):
            start = sat.instant(row["actualFrom"])
            self.assertEqual(list(sat.collect(start)), [("MBCPersia.ae", start, start+3600, "Episode")])
            self.assertEqual(list(sat.collect(start+3600)), [])
