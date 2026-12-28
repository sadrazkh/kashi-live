"""Public guide validation without network access."""
import gzip
import unittest
from unittest.mock import patch

import regional16 as r


HEADER = '<channel id="AftabTV.ir"><display-name>شبکه آفتاب (مرکزی)</display-name></channel>'
NOW = r.stamp("20261228213000 +0000")


def event(start, end, title):
    return (f'<programme start="20261228{start} +0000" stop="20261228{end} +0000" '
            f'channel="AftabTV.ir"><title>{title}</title></programme>')


def read(xml, now=NOW):
    raw = gzip.compress(("<tv>" + xml + "</tv>").encode())
    return list(r.rows(r.unpack(raw), now))


class RegionalTest(unittest.TestCase):
    def test_filler_boundary(self):
        first = event("212000", "215000", "مستند")
        boundary = event("214000", "221000", "آگهی")
        self.assertEqual(read(HEADER + boundary + first),
                         [("AftabTV.ir", NOW - 600, NOW + 600, "مستند")])
        self.assertFalse(read(HEADER + first + boundary, NOW + 601))

    def test_identity_and_duplicate_starts(self):
        row = event("213000", "215000", "مستند")
        for data in (row, HEADER + HEADER + row, HEADER + row + row,
                     HEADER.replace("مرکزی", "اردبیل") + row,
                     (HEADER + row).replace("AftabTV.ir", ""),
                     HEADER + row.replace("+0000", "+0330")):
            self.assertFalse(read(data))

    def test_placeholder_expiry_and_dates(self):
        for title in ("00:00 - 02:00", "۰۳:۰۰ - ۰۵:۰۰", "آگهی بازرگانی", "بدون عنوان"):
            self.assertFalse(read(HEADER + event("213000", "220000", title)))
        for start, end in (("212000", "213000"), ("220000", "210000"), ("213000", "253000")):
            self.assertFalse(read(HEADER + event(start, end, "مستند")))

    def test_blank_quran_requires_identity_and_boundary(self):
        channels = ('<channel id="iFilmPersian.ir"><display-name>آی‌فیلم</display-name></channel>'
                    '<channel id=""><display-name>شبکه قرآن</display-name>'
                    '<icon src="https://static.televebion.net/web/content_images/channel_images/thumbs/new/240/v4/quran.png"/></channel>'
                    '<channel id="SalamatTV.ir"><display-name>شبکه سلامت</display-name></channel>')

        def row(station, time, name):
            return event(time, "220000", name).replace("AftabTV.ir", station)

        tag = "آرم استیشن شبکه قرآن"
        data = (channels + row("iFilmPersian.ir", "210000", "00:00 - 02:00") +
                row("", "210000", tag) + row("", "212000", "تلاوت") + row("", "215000", tag) +
                row("SalamatTV.ir", "210000", "00:00 - 02:00") + row("", "214000", "Other"))
        self.assertEqual(read(data), [("QuranTV.ir", NOW - 600, NOW + 1200, "تلاوت")])
        for invalid in (data.replace("quran.png", "other.png"), data.replace(tag, "آرم دیگر", 1),
                        data.replace("215000", "210500"), data.replace("SalamatTV.ir", "Unknown.ir", 1),
                        data.replace("آی‌فیلم", "فیلم"), channels + data,
                        data + row("QuranTV.ir", "215000", "Other"), data.replace("تلاوت", "صلوات")):
            self.assertFalse(read(invalid))

    def test_limits(self):
        with self.assertRaises(ValueError):
            r.unpack(gzip.compress(b"<!DOCTYPE tv><tv/>"))
        with patch.object(r, "MAX_XML", 4), self.assertRaises(ValueError):
            r.unpack(gzip.compress(b"<tv/>"))
        with patch.object(r, "MAX_GZIP", 4), self.assertRaises(ValueError):
            r.unpack(gzip.compress(b"<tv/>"))


if __name__ == "__main__":
    unittest.main()
