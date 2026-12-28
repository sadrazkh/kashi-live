import json
import unittest
from datetime import datetime
from unittest.mock import patch

import foreign11


class WeeklyTest(unittest.TestCase):
    def run_grid(self, rows):
        midnight = int(datetime(2026, 12, 29, tzinfo=foreign11.TEHRAN).timestamp())
        with patch.object(foreign11, "read", side_effect=lambda url: json.dumps(rows.get(url[-1], []))):
            return list(foreign11.collect(midnight)), midnight

    def test_rollover(self):
        monday = dict(dayOfWeek=2, title="Movie", airTime="23:30", endTime="01:00")
        result, stamp = self.run_grid({"2": [monday]})
        self.assertEqual(result, [("Shabakeh7.us", stamp - 1800, stamp + 3600, "Movie")])

    def test_reject_conflicts_and_wrong_day(self):
        slot = dict(dayOfWeek=3, title="News", airTime="01:00", endTime="02:00")
        self.assertEqual([], self.run_grid({"3": [slot, dict(slot, airTime="01:15")], "4": [slot]})[0])


if __name__ == "__main__":
    unittest.main()
