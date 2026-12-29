import tempfile
import unittest
from unittest.mock import patch
from pathlib import Path

import gemguide13
from history15 import WINDOW, append, sustained, changes
from persian_feed import build, stations


class History(unittest.TestCase):
    def test_manual_and_retained_rows_do_not_qualify(self):
        now = 1798473600
        with tempfile.TemporaryDirectory() as folder, patch.object(gemguide13, "collect",
                return_value=[("GEMFood.tr",now,now+100,"Food Show")]):
            path = Path(folder)/"auto.gz"
            published = build([gemguide13],now,automatic=path)
            stats = append([],path.read_bytes(),published,now,stations())
            self.assertEqual([],stats[0]["automatic"]["day"])
            self.assertEqual(["GEMFood.tr"],stats[0]["delivered"]["day"])
            retried = append(stats,published,published,now+1,stations())
            self.assertEqual(len(retried),1)
            self.assertEqual(retried[0]["minimum"],0)

    def test_churn_is_visible_at_equal_totals_and_in_the_same_slot(self):
        first = dict(automatic=dict(day=["A", "B"]))
        later = dict(automatic=dict(day=["B", "C"]), delivered=dict(day=["A", "B", "C"]))
        self.assertEqual(changes([first], later), (["A"], ["C"], 79))
        self.assertEqual(changes([], later), ([], [], 79))

    def test_seven_days_require_consecutive_slots(self):
        rows = [dict(at=n*WINDOW, minimum=81) for n in range(42)]
        self.assertTrue(sustained(rows))
        self.assertFalse(sustained(rows[1:]))
        self.assertFalse(sustained(rows[:-1]+[dict(at=42*WINDOW, minimum=85)]))
        rows[2]["minimum"] = 80
        self.assertFalse(sustained(rows))


if __name__ == "__main__":
    unittest.main()
