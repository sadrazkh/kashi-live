import gzip
import unittest
from contextlib import redirect_stdout
from io import StringIO
from types import SimpleNamespace
import xml.etree.ElementTree as ET
from persian_feed import build

NOW = 1798473600


def source(*rows):
    return SimpleNamespace(collect=lambda now: rows, __name__="fixture")


class PersianTest(unittest.TestCase):
    def test_priority_expiry_and_partial_failure(self):
        old = build([source(("GEMFit.tr",NOW-60,NOW+60,"Previous"),
                            ("GEMFood.tr",NOW-600,NOW,"Expired"),
                            ("GEMFood.tr",NOW+60,NOW+90,"Keep"))], NOW-10)
        feed = source(("GEMFit.tr",NOW,NOW+90,"New & verified"),
                      ("GEMFit.tr",NOW+90,NOW+100,"Next"),
                      ("GEMFit.tr",NOW+72*3600,NOW+73*3600,"Outside window"),
                      ("GEMFit.tr",NOW+120,NOW+180,"GEM Fit"),
                      ("GEMFit.tr",NOW+120,NOW+180,"پخش زنده"),
                      ("unknown",NOW,NOW+100,"Unknown station"))
        broken = SimpleNamespace(collect=lambda now: 1/0, __name__="broken")
        with redirect_stdout(StringIO()) as output:
            data = build([broken,feed],NOW,old)
        self.assertIn('Guide provider broken',output.getvalue())
        rows = ET.fromstring(gzip.decompress(data))
        self.assertEqual(["New & verified","Next","Keep"],[r.findtext("title") for r in rows])
        self.assertEqual(data,build([feed],NOW,old))
        with self.assertRaises(ValueError), redirect_stdout(StringIO()):
            build([broken],NOW,old)

    def test_persiana_reviewed_card_has_no_implicit_repeats(self):
        from persiana13 import expand
        page = dict(station="PersianaComedy.fr", day="2026-12-28", post=1,
                    starts={"1930":"A", "2045":"B", "2300":None})
        self.assertEqual([("PersianaComedy.fr",NOW,NOW+4500,"A"),
                          ("PersianaComedy.fr",NOW+4500,NOW+12600,"B")], list(expand([page],NOW)))
        self.assertFalse(list(expand([page], NOW+86400)))
        with self.assertRaises(ValueError):
            list(expand([page,page],NOW))

    def test_third_day(self):
        item = ("IRIB1.ir", NOW+70*3600, NOW+71*3600, "Later")
        rows = ET.fromstring(gzip.decompress(build([source(item)], NOW)))
        self.assertEqual(rows[0].findtext("title"), "Later")

    def test_rollover_and_empty_data(self):
        for row in (("IRIB1.ir",NOW,NOW,"No duration"), ("IRIB1.ir",NOW-30,NOW,"Past"),
                    ("IRIB1.ir",NOW,NOW+86400,"All day"), ("IRIB1.ir",NOW,NOW+90,"???")):
            with self.assertRaises(ValueError), redirect_stdout(StringIO()):
                build([source(row)],NOW)


if __name__ == "__main__":
    unittest.main()
