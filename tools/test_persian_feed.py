import gzip
import unittest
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
        data = build([broken,feed],NOW,old)
        rows = ET.fromstring(gzip.decompress(data))
        self.assertEqual(["New & verified","Next","Keep"],[r.findtext("title") for r in rows])
        self.assertEqual(data,build([feed],NOW,old))
        with self.assertRaises(ValueError):
            build([broken],NOW,old)

    def test_third_day(self):
        item = ("IRIB1.ir", NOW+70*3600, NOW+71*3600, "Later")
        rows = ET.fromstring(gzip.decompress(build([source(item)], NOW)))
        self.assertEqual(rows[0].findtext("title"), "Later")

    def test_rollover_and_empty_data(self):
        for row in (("IRIB1.ir",NOW,NOW,"No duration"), ("IRIB1.ir",NOW-30,NOW,"Past"),
                    ("IRIB1.ir",NOW,NOW+86400,"All day"), ("IRIB1.ir",NOW,NOW+90,"???")):
            with self.assertRaises(ValueError):
                build([source(row)],NOW)


if __name__ == "__main__":
    unittest.main()
