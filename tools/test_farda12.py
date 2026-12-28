import unittest
from datetime import datetime, timedelta
from unittest.mock import patch
from io import BytesIO
import farda12 as guide


class GridTest(unittest.TestCase):
    day = datetime(2026,12,28,tzinfo=guide.TEHRAN)

    def test_seven_weekdays_are_bounded_and_in_order(self):
        for i in range(7):
            start = self.day+timedelta(days=i)
            rows = list(guide.timetable(start))
            self.assertTrue(all(key=="IraneFardaTV.uk" and 0 < end-begin <= 7200 and title
                                for key,begin,end,title in rows))
            self.assertTrue(all(a[2] == b[1] for a,b in zip(rows,rows[1:])))
            self.assertLessEqual(rows[-1][2], next(guide.timetable(start+timedelta(days=1)))[1])

    def test_midnight_and_shorter_repeat(self):
        thu = self.day+timedelta(days=3)
        titles = {datetime.fromtimestamp(row[1],guide.TEHRAN).strftime("%a %H:%M"):row[3]
                  for row in guide.timetable(thu)}
        self.assertEqual(titles["Thu 20:00"], titles["Fri 04:30"])
        self.assertEqual("هنر معاصر",titles["Fri 00:00"])
        self.assertEqual("در جستجوی عدالت",titles["Fri 17:50"])

    def test_changed_or_missing_image_is_rejected(self):
        self.assertFalse(guide.verified(self.day,"<html/>"))
        response = BytesIO(b"changed")
        response.status = 200
        with patch.object(guide,"build_opener") as opener:
            opener.return_value.open.return_value = response
            self.assertFalse(guide.verified(self.day,'src="' + guide.ROOT + 'monday.jpg"'))

    def test_unverified_day_and_expired_slots_skipped(self):
        now = int((self.day+timedelta(hours=20,minutes=5)).timestamp())
        with patch.object(guide,"read",return_value="page"), patch.object(
                guide,"verified",side_effect=lambda day,page: day==self.day):
            rows = list(guide.collect(now))
        self.assertTrue(rows[0][1] <= now < rows[0][2])
        self.assertEqual("نگاه",rows[0][3])
        self.assertLess(rows[-1][2],now+86400)


if __name__ == "__main__":
    unittest.main()
