"""Read dated public provincial television bulletins on the export host."""
from datetime import datetime, timedelta
import html
import logging
import re
from urllib.parse import quote

from domestic10 import TEHRAN, read


BARAN = "https://t.me/s/tv_baran?q=" + quote("#کنداکتور_سیما")
MONTHS = "فروردین اردیبهشت خرداد تیر مرداد شهریور مهر آبان آذر دی بهمن اسفند".split()
DAYS = "دوشنبه سهشنبه چهارشنبه پنجشنبه جمعه شنبه یکشنبه".split()
DIGITS = str.maketrans("۰۱۲۳۴۵۶۷۸۹٠١٢٣٤٥٦٧٨٩يك", "01234567890123456789یک")


def solar(day):
    # Gregorian dates of Farvardin 1. Re-review at the end of this period.
    for year, month_day in ((2029, 20), (2028, 20), (2027, 21), (2026, 21)):
        first = day.replace(year=year, month=3, day=month_day)
        if day >= first:
            if year == 2029:
                return None
            delta = (day-first).days
            month, index = divmod(delta, 31) if delta < 186 else divmod(delta-186, 30)
            return year-621, MONTHS[month+(6 if delta >= 186 else 0)], index+1
    return None


def baran_slots(text, day):
    text = " ".join(text.translate(DIGITS).split())
    head, *parts = text.split("📺")
    match = re.search(r"(\d{1,2})\s+(\S+)\s+(\d{4})\b", head)
    if (not match or "جدول پخش" not in head or "#شبکه_باران" not in head or
            DAYS[day.weekday()] not in re.sub(r"[\s\u200c]", "", head) or
            (int(match[3]),match[2],int(match[1])) != solar(day)):
        return []
    slots = []
    for part in parts:
        if part.strip().startswith("https://sepehrtv.ir/live/baran"):
            break
        row = re.match(r"^\s*([^<>]{1,140}?)\s*(?:⏰\s*)?(\d{1,2}):(\d{2})(?:\s*🌐.*)?$", part.strip())
        if not row or int(row[2]) > 23 or int(row[3]) > 59:
            return []
        start = int(day.replace(hour=int(row[2]), minute=int(row[3])).timestamp())
        if slots and slots[-1][0] >= start:
            return []
        slots.append((start,row[1].strip()))
    return slots if 5 <= len(slots) <= 96 else []


def baran(page, now):
    today = datetime.fromtimestamp(now, TEHRAN).replace(hour=0,minute=0,second=0,microsecond=0)
    seen = set()
    for post in reversed(re.split(r'data-post="TV_BARAN/\d+"', page, flags=re.I)[1:]):
        time = re.search(r'<time datetime="([^"]{1,35})"', post)
        body = re.search(r'class="tgme_widget_message_text js-message_text"[^>]*>(.*?)</div>', post, re.S)
        if not (time and body):
            continue
        try:
            stamp = datetime.fromisoformat(time[1].replace("Z","+00:00"))
        except ValueError:
            continue
        if stamp.tzinfo is None or not 0 <= now-stamp.timestamp() < 36*3600:
            continue
        text = html.unescape(re.sub(r"<[^>]*>", " ",body[1]))
        if "https://sepehrtv.ir/live/baran" not in text:
            continue
        for day in (today,today+timedelta(days=1)):
            if day in seen:
                continue
            slots = baran_slots(text,day)
            if slots:
                seen.add(day)
                for (start,name),(end,_) in zip(slots,slots[1:]):
                    if end > now and end-start <= 3*3600 and name and "://" not in name:
                        yield "BaranTV.ir",start,end,name


def collect(now):
    try:
        page = read(BARAN)
        if "</html>" in page:
            yield from baran(page,now)
    except Exception as error:
        logging.warning("Baran bulletin unavailable (%s)",type(error).__name__)
