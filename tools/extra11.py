"""Read the public Nour and Mohabat television timetables."""
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta
import html
import logging
import re

from domestic10 import TEHRAN, read


def nour(page, now):
    if "شبکه جهانی نور" not in page or "به وقت ایران" not in page:
        return
    for block in page.split('<article class="schedule-row')[1:]:
        row, closed, _ = block.partition("</article>")
        stamp = re.search(r'class="schedule-row-time"\s+datetime="([^"]+)">([0-9:]+)</time>', row)
        title = re.search(r'class="schedule-row-title">\s*<h2>([^<]+)</h2>', row)
        span = re.search(r'<time>([0-9]{2}:[0-9]{2})\s+تا\s+([0-9]{2}:[0-9]{2})</time>', row)
        if not (closed and stamp and title and span):
            continue
        try:
            start = datetime.fromisoformat(stamp[1])
            if (start.utcoffset() != TEHRAN.utcoffset(None)
                    or start.isoformat() != f"{start.date()}T{span[1]}:00+03:30"
                    or stamp[2] != span[1]):
                continue
            end = datetime.fromisoformat(f"{start.date()}T{span[2]}:00+03:30")
        except ValueError:
            continue
        if start < end:
            yield "NourTV.ae", int(start.timestamp()), int(end.timestamp()), html.unescape(title[1])


def mohabat(page, now):
    today = datetime.fromtimestamp(now, TEHRAN).date()
    weekday = today.isoweekday() % 7
    # This page labels a single Monday-Sunday week. Require today's render.
    if not all(marker in page for marker in (
            "جدول پخش برنامه‌های این هفته", "به وقت ایران", f'data-today-dow="{weekday}"',
            f"<!-- Page optimized by LiteSpeed Cache @{today} ")):
        return
    panels = re.split(r'<div class="wst-panel[^"]*"\s+data-dow="([0-6])">', page)
    if panels[1::2] != list("1234560"):
        return
    starts = []
    for idx, panel in enumerate(panels[2::2]):
        if idx < today.weekday():
            continue
        day = today + timedelta(days=idx - today.weekday())
        for item in panel.split('<div class="wst-item ')[1:]:
            entry = re.search(r'class="wst-time">([0-9]{2}:[0-9]{2})</div>\s*'
                              r'<div class="wst-name">([^<]+)</div>', item)
            if not entry:
                return
            instant = datetime.fromisoformat(f"{day}T{entry[1]}:00+03:30")
            start = int(instant.timestamp())
            if starts and start <= starts[-1][0]:
                return
            starts.append((start, html.unescape(entry[2])))
    for (start, name), (end, _) in zip(starts, starts[1:]):
        if end - start <= 3 * 3600:
            yield "MohabatTV.ir", start, end, name


SOURCES = {
    nour: "https://nourtv.net/information/schedule",
    mohabat: "https://mohabat.tv/tvguide/",
}


def collect(now):
    def fetch(parser):
        try:
            page = read(SOURCES[parser])
            if "</html>" in page:
                return list(parser(page, now))
        except Exception as exc:
            logging.warning("%s skipped (%s)", parser.__name__, type(exc).__name__)
        return []

    with ThreadPoolExecutor(max_workers=2) as pool:
        for rows in pool.map(fetch, SOURCES):
            for station, start, end, title in rows:
                if (now < end and start < now + 72 * 3600 and 0 < end - start <= 6 * 3600
                        and any(c.isalpha() for c in title) and "://" not in title):
                    yield station, start, end, " ".join(title.split())[:160]
