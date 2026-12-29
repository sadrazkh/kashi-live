"""Offline identity, date and timing tests for the compact guide."""
import json
import unittest
from datetime import date
from unittest.mock import patch

import broadcast11 as feed


class BroadcastTest(unittest.TestCase):
    day = date(2026, 12, 28)

    def test_intl_identity_duration_and_offset(self):
        good = dict(id="btsschedule.iitv.live", programme=dict(title="News"),
                    broadcastTime="2026-12-28T13:30:00+03:30", duration="00:25:00:00")
        items = [good, dict(good, id="foreign"), dict(good, duration="00:90:00:00")]
        payload = json.dumps({"scheduleData":[dict(items=items)]}, separators=(",",":"))
        document = "self.__next_f.push([1," + json.dumps(payload) + "])"
        start = feed.instant("2026-12-28T10:00:00Z")
        self.assertEqual([("IranInternational.uk", start, start+1500, "News")],
                         list(feed.iran_international(document)))
        with self.assertRaises(ValueError):
            feed.instant("2026-12-28T10:00:00")

    def test_bbc_excludes_gaps_and_unrelated_days(self):
        row = dict(start="2026-12-28T10:30:00Z", end="2026-12-28T11:00:00Z", brand="World")
        rows = [row, dict(row, offAir=True), dict(row, start="2026-12-27T10:30:00Z")]
        data = json.dumps(dict(data=dict(dayBroadcasts=dict(broadcasts=rows))))
        self.assertEqual([("BBCPersian.uk", feed.instant(row["start"]), feed.instant(row["end"]), "World")],
                         list(feed.bbc(data, self.day)))

    def test_tehran_clock_and_calendar(self):
        page = ('href="/schedule/tv/86/2026/12/28" class="calendar__day-link--selected">'
                '<span class="schedule__time test">۱۳:۳۰ - ۱۴:۰۰</span>'
                '<h4 class="schedule__item-title">News</h4>')
        start = feed.instant("2026-12-28T10:00:00Z")
        self.assertEqual([("VoATVPersian.us",start,start+1800,"News")],list(feed.voa(page,self.day)))
        self.assertFalse(list(feed.voa(page,date(2026,12,29))))

    def test_active_sat7_day_with_no_fabricated_last_end(self):
        page = '<a class="sat7-broadcast-schedule-calendar-link active" data-id="2026-12-28">'
        for minute in ("00","30"):
            page += ('<div class="sat7-broadcast-show"><b class="air-time-hour">12</b>'
                     f'<b class="air-time-minutes">{minute}</b><b class="air-time-period">PM</b>'
                     '<div class="sat7-broadcast-show-title">A &amp; B</div></div>')
        page += "</html>"
        start = feed.instant("2026-12-28T12:00:00Z")
        self.assertEqual([("Sat7Pars.cy",start,start+1800,"A & B")],list(feed.pars(page,self.day)))
        self.assertFalse(list(feed.pars(page,date(2026,12,29))))

    def test_satellite_edition_clock_and_placeholder(self):
        page = """<title>پخش ماهواره‌ای - رادیو فردا</title> تهران
        <a href="/schedule/tv/97/2026/12/28" class="calendar__day-link--selected">
        <span class="date schedule__time pos-rel" >۱۴:۰۰ - ۱۵:۰۰</span>
        <h4 class="schedule__item-title"><a href="/live/video/97">ساعت ۱۴&#xA;</a></h4>
        <span class="date schedule__time pos-rel" >۱۵:۰۰ - ۱۶:۰۰</span>
        <h4 class="schedule__item-title">پخش آنلاین</h4></html>"""
        start = feed.instant("2026-12-28T10:30:00Z")
        self.assertEqual(list(feed.farda_tv(page,self.day)), [
            ("RadioFardaTV.us", start, start+3600, "ساعت ۱۴")])
        for mark in ("/97/","/28", "تهران","ماهواره‌ای","رادیو فردا","calendar__day-link--selected"):
            self.assertFalse(list(feed.farda_tv(page.replace(mark,""),self.day)))
        self.assertFalse(list(feed.voa(page,self.day)))

    def test_isolated_film_edition(self):
        start = feed.instant("2026-12-28T10:00:00Z")
        def fake(url):
            if str(url).startswith("https://fa2.ifilmtv.ir/") and str(self.day) in url:
                return json.dumps([dict(Date=f"/Date({s}000)/", Time=t, GMT_Time=g, Title="Film")
                                   for s,t,g in [(start,"13:30","14:30"),(start+3600,"14:30","15:30")]])
            raise OSError()
        with patch.object(feed,"read",fake), self.assertLogs(level="WARNING"):
            self.assertEqual([("iFilm2.ir",start,start+3600,"Film")],list(feed.collect(start)))


if __name__ == "__main__":
    unittest.main()
