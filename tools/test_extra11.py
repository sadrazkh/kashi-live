"""Offline tests for the additional Persian timetables."""
from datetime import datetime
import unittest
from unittest.mock import patch

import extra11

NOW = int(datetime.fromisoformat("2026-12-28T20:00:00+03:30").timestamp())
NOUR = """شبکه جهانی نور به وقت ایران
<article class="schedule-row is-live">
<time class="schedule-row-time" datetime="2026-12-28T19:30:00+03:30">19:30</time>
<div class="schedule-row-title"><h2>Example &amp; Test</h2></div>
<time>19:30 تا 20:30</time></article></html>"""


def week(days="1234560"):
    data = ['جدول پخش برنامه‌های این هفته به وقت ایران data-today-dow="1"',
            '<!-- Page optimized by LiteSpeed Cache @2026-12-28 19:59:00 -->']
    for day in days:
        data.append(f'<div class="wst-panel " data-dow="{day}">')
        for clock in ("00:00", "19:30", "20:30", "23:00"):
            data.append(f'<div class="wst-item "><div class="wst-time">{clock}</div>'
                        '<div class="wst-name">Test</div></div>')
        data.append('</div>')
    return "".join(data) + "</html>"


class AdditionalGuideTest(unittest.TestCase):
    def test_exact_local_time(self):
        self.assertEqual(list(extra11.nour(NOUR, NOW)),
                         [("NourTV.ae", NOW - 1800, NOW + 1800, "Example & Test")])
        for bad in ("+03:30", "19:30 تا", "شبکه جهانی نور", "</article>"):
            self.assertFalse(list(extra11.nour(NOUR.replace(bad, ""), NOW)))

    def test_bounded_week(self):
        rows = list(extra11.mohabat(week(), NOW))
        self.assertEqual(rows[0], ("MohabatTV.ir", NOW - 1800, NOW + 1800, "Test"))
        self.assertEqual(rows[2][1:3], (NOW + 10800, NOW + 14400))
        self.assertEqual(len(rows), 20)
        self.assertFalse(list(extra11.mohabat(week(), NOW + 7 * 86400)))
        for bad in ('data-today-dow="1"', 'data-dow="0"', "20:30"):
            self.assertFalse(list(extra11.mohabat(week().replace(bad, ""), NOW)))

    def test_tuesday_rolls_through_monday(self):
        tomorrow = NOW + 86400
        def tuesday(days):
            return week(days).replace('today-dow="1"', 'today-dow="2"').replace("12-28", "12-29")
        rows = list(extra11.mohabat(tuesday("2345601"), tomorrow))
        self.assertEqual(len(rows), 20)
        self.assertEqual(rows[0][1], tomorrow - 1800)
        self.assertEqual(rows[-1][1], tomorrow + 6 * 86400 + 1800)
        self.assertFalse(list(extra11.mohabat(tuesday("1234560"), tomorrow)))

    def test_source_failure_and_horizon(self):
        def fetch(url):
            if "nourtv" in url:
                raise TimeoutError()
            return week()

        with patch.object(extra11, "read", fetch), self.assertLogs(level="WARNING"):
            rows = list(extra11.collect(NOW))
        self.assertEqual(len(rows), 10)
        self.assertTrue(all(row[1] < NOW + 72 * 3600 for row in rows))


if __name__ == "__main__":
    unittest.main()
