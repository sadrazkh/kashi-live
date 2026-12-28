"""Read the public ICC Plus daily timetable, usually posted at 12:30 Tehran."""
from datetime import datetime
import html
import re
from urllib.parse import quote

from domestic10 import TEHRAN, read
from provinces13 import DIGITS, DAYS, solar

URL = "https://t.me/s/iccplustv?q=" + quote("جدول پخش")


def timetable(body, day):
    rows = html.unescape(re.sub("<[^>]*>", "", re.sub(r"<br\s*/?>", "\n", body))).translate(DIGITS)
    if ("https://iccplustv.com/schedule" not in rows or "به وقت تهران" not in rows
            or "امروز در آی سی سی" not in rows or not solar(day)):
        return []
    _, month, date = solar(day)
    lines = [s.strip() for s in rows.splitlines() if s.strip()]
    label = re.sub(r"[\s\u200c]", "", lines[0])
    if not label.endswith("—"+DAYS[day.weekday()]+str(date)+month):
        return []
    starts = []
    for line in lines[1:]:
        if "به وقت تهران" in line:
            break
        item = re.fullmatch(r"([01]?[0-9]|2[0-3]):([0-5][0-9])\s+(.{1,160})", line)
        if not item or "://" in line:
            return []
        stamp = int(day.replace(hour=int(item[1]), minute=int(item[2])).timestamp())
        if starts and starts[-1][0] >= stamp:
            return []
        starts.append((stamp, item[3]))
    return starts if 3 <= len(starts) <= 48 else []


def parse(page, now):
    today = datetime.fromtimestamp(now, TEHRAN).replace(hour=0, minute=0, second=0, microsecond=0)
    for post in reversed(re.split(r'data-post="iccplustv/[0-9]+"', page, flags=re.I)[1:]):
        published = re.search(r'<time datetime="([^"]{1,35})"', post)
        body = re.search(r'class="tgme_widget_message_text js-message_text"[^>]*>(.*?)</div>', post, re.S)
        if not published or not body:
            continue
        try:
            time = datetime.fromisoformat(published[1].replace("Z", "+00:00"))
        except ValueError:
            continue
        if time.tzinfo is None or not today.timestamp() <= time.timestamp() <= now:
            continue
        starts = timetable(body[1], today)
        if starts:
            for (start, title), (end, _) in zip(starts, starts[1:]):
                if end > now and end-start <= 10800 and title != "برنامه تلویزیونی":
                    yield "ICCplus.us", start, end, title
            return


def collect(now):
    yield from parse(read(URL), now)
