"""Alternate delivery of broadcaster timetables also supported on the device."""
from concurrent.futures import ThreadPoolExecutor
from datetime import date, datetime, timedelta, timezone
from html import unescape
import json
import logging
import re
from urllib.request import Request

from domestic10 import FILM, TEHRAN, film_day, film_rows, read


def instant(text):
    value = datetime.fromisoformat(text.replace("Z", "+00:00"))
    if value.tzinfo is None:
        raise ValueError("Missing UTC offset")
    return int(value.timestamp())


def iran_international(page):
    decoder = json.JSONDecoder()
    key = '"scheduleData":'
    prefix = "self.__next_f.push([1,"
    offset = page.index(r'\"scheduleData\":[')
    pos = page.rindex(prefix, 0, offset) + len(prefix)
    payload, _ = decoder.raw_decode(page, pos)
    days, _ = decoder.raw_decode(payload, payload.index(key) + len(key))
    if not isinstance(days, list) or not 1 <= len(days) <= 10:
        return
    for day in days:
        items = day["items"]
        if len(items) > 192:
            continue
        for item in items:
            if not item.get("id", "").startswith("btsschedule.iitv."):
                continue
            match = re.fullmatch(r"(\d\d):([0-5]\d):([0-5]\d):\d\d", item.get("duration", ""))
            if match:
                h, m, s = map(int, match.groups())
                start = instant(item["broadcastTime"])
                yield "IranInternational.uk", start, start+h*3600+m*60+s, (item.get("programme") or {}).get("title")


def bbc(page, day):
    data = json.loads(page)
    if "errors" in data:
        return
    rows = data["data"]["dayBroadcasts"]["broadcasts"]
    if not isinstance(rows, list) or len(rows) > 96:
        return
    for row in rows:
        if row.get("offAir") or not row.get("brand"):
            continue
        start = instant(row["start"])
        if datetime.fromtimestamp(start, timezone.utc).date() == day:
            yield "BBCPersian.uk", start, instant(row["end"]), row["brand"]


def voa(page, day):
    yield from tv_grid(page, day, 86, "VoATVPersian.us")


def farda_tv(page, day):
    # Service 97 is the satellite video edition. Reject the radio grid and placeholders.
    title = re.search(r"<title>([^<]{1,220})</title>", page)
    if (not title or "پخش ماهواره‌ای" not in title[1] or "رادیو فردا" not in title[1]
            or "تهران" not in page or "</html>" not in page):
        return
    for row in tv_grid(page, day, 97, "RadioFardaTV.us"):
        if row[3].replace("‌", " ") not in ("پخش آنلاین","پخش زنده","زنده","پخش آن لاین"):
            yield row


def tv_grid(page, day, service, station):
    stamp = re.search(r'href="/schedule/tv/' + str(service) + r'/(\d{4})/(\d\d?)/(\d\d?)"[^>]{0,400}calendar__day-link--selected', page)
    if not stamp or date(*map(int, stamp.groups())) != day:
        return
    rows = re.split(r'schedule__time [^>]{0,100}>', page)[1:]
    if len(rows) > 96:
        return
    for row in rows:
        clock = re.match(r'\s*(\d\d):(\d\d) - (\d\d):(\d\d)</span>', row)
        title = re.search(r'<h4 class="schedule__item-title[^"]{0,80}">\s*(?:<a [^>]{1,300}>\s*)?([^<]{1,250})', row)
        if not clock or not title:
            continue
        h, m, h2, m2 = map(int, clock.groups())
        if h > 23 or h2 > 23 or m > 59 or m2 > 59:
            continue
        start = datetime(day.year, day.month, day.day, h, m, tzinfo=TEHRAN)
        end = start.replace(hour=h2, minute=m2)
        # Ambiguous midnight crossings are left to the device parser.
        if start < end:
            yield station, int(start.timestamp()), int(end.timestamp()), unescape(title[1]).strip()


def pars(page, day):
    if f'class="sat7-broadcast-schedule-calendar-link active" data-id="{day}"' not in page or "</html>" not in page:
        return
    rows = re.split(r'class="sat7-broadcast-show"[\s>]', page)[1:]
    if not 2 <= len(rows) <= 96:
        return
    base = int(datetime(day.year, day.month, day.day, tzinfo=timezone.utc).timestamp())
    starts = []
    offset = 0
    for row in rows:
        clock = re.search(r'air-time-hour">([0-9]{1,2})<.{1,220}?air-time-minutes">([0-9]{2})<.{1,140}?air-time-period">(AM|PM)<',row,re.S)
        title = re.search(r'class="sat7-broadcast-show-title">\s*([^<]{1,1280})<',row)
        if not clock or not 1 <= int(clock[1]) <= 12 or int(clock[2]) >= 60:
            return
        minutes = (int(clock[1]) % 12 + (12 if clock[3]=="PM" else 0))*60 + int(clock[2])
        if not starts and minutes >= 1260:
            minutes -= 1440
        if starts and starts[-1][0] >= 1260 and minutes < 180:
            offset = 1440
        minutes += offset
        if starts and minutes <= starts[-1][0]:
            return
        starts.append((minutes, unescape(title[1]).strip() if title else ""))
    for (start,title),(end,_) in zip(starts,starts[1:]):
        if start < 1440 and end-start <= 180 and title:
            yield "Sat7Pars.cy",base+60*start,base+60*end,title


def collect(now):
    today = datetime.fromtimestamp(now, TEHRAN).date()
    utc = datetime.fromtimestamp(now, timezone.utc).date()
    jobs = [("intl", today), ("pars", utc)]
    for offset in range(4):
        local = today + timedelta(days=offset)
        jobs.extend([("farda_tv", local), ("voa", local), ("film", local), ("bbc", utc + timedelta(days=offset))])

    def fetch(job):
        source, day = job
        try:
            if source == "pars":
                return list(pars(read("https://sat7pars.com/Page/Broad-cast-schedule"),day))
            if source == "intl":
                return list(iran_international(read("https://www.iranintl.com/en/tvschedule")))
            if source == "film":
                # This edition displays a regional clock in GMT_Time. Require the
                # same Tehran date, local start and epoch as the Android parser.
                return film_day(read(FILM.replace("www.", "fa2.").format(day)), day, verify_gmt=False)
            if source == "farda_tv":
                url = f"https://www.radiofarda.com/schedule/tv/97/{day.year}/{day.month}/{day.day}"
                return list(farda_tv(read(url), day))
            if source == "voa":
                return list(voa(read(f"https://ir.voanews.com/schedule/tv/86/{day.year}/{day.month}/{day.day}"), day))
            query = '{dayBroadcasts(channel:"bbc_persian_tv",date:"%s"){broadcasts{brand start end offAir}}}' % day
            request = Request("https://wspartners.bbc.com/graphql", json.dumps({"query":query}).encode(),
                              {"Content-Type":"application/json"})
            return list(bbc(read(request), day))
        except Exception as exc:
            logging.warning("Schedule %s %s skipped (%s)", source, day, type(exc).__name__)
            return None

    films = []
    with ThreadPoolExecutor(max_workers=2) as pool:
        for (source, day), result in zip(jobs, pool.map(fetch, jobs)):
            if result:
                if source == "film":
                    films.append(result)
                else:
                    yield from result
    for _, start, end, title in film_rows(films, now):
        yield "iFilm2.ir", start, end, title
