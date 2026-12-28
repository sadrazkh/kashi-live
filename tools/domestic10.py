"""Read current official IRIB day tables and the Persian iFilm schedule."""
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta, timezone
import gzip
import html
import io
import json
import logging
import re
import urllib.request

TEHRAN = timezone(timedelta(hours=3, minutes=30))
LIMIT = 768 * 1024
PORTAL = "https://iribtv.ir/conductor?ch="
FILM = "https://www.ifilmtv.ir/Schedule/GetItemInDay?strDate={}%2000%3A00%3A00"
STATIONS = {
    "tv1": ("یک", "IRIB1.ir"),
    "tv2": ("دو", "IRIB2.ir"),
    "tv3": ("سه", "IRIB3.ir"),
    "tv4": ("چهار", "IRIB4.ir"),
    "tv5": ("پنج", "TehranTV.ir"),
    "tv7": ("آموزش", "AmouzeshTV.ir"),
    "tvnasim": ("نسیم", "Nasim.ir"),
    "doctv": ("مستند", "IRIBMostanad.ir"),
    "qurantv": ("قرآن", "QuranTV.ir"),
    "salamattv": ("سلامت", "SalamatTV.ir"),
    "namayeshtv": ("نمایش", "NamayeshTV.ir"),
    "tamashatv": ("تماشا", "Tamasha.ir"),
    "varzeshtv": ("ورزش", "VarzeshTV.ir"),
    "omidtv": ("امید", "IRIBOmid.ir"),
    "pooyatv": ("پویا", "PooyaTV.ir"),
}


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def read(url):
    with urllib.request.build_opener(NoRedirect).open(url, timeout=7) as response:
        data = response.read(LIMIT + 1)
        if response.status != 200 or len(data) > LIMIT:
            raise ValueError("bad HTTP response")
    if data.startswith(b"\x1f\x8b"):
        with gzip.GzipFile(fileobj=io.BytesIO(data)) as stream:
            data = stream.read(LIMIT + 1)
        if len(data) > LIMIT:
            raise ValueError("oversized page")
    return data.decode("utf-8-sig")


def film_day(page, day, *, verify_gmt=True):
    items = json.loads(page)
    if not isinstance(items, list) or not 1 <= len(items) <= 96:
        raise ValueError("invalid schedule")
    starts = {}
    for item in items:
        stamp = re.fullmatch(r"/Date\(([0-9]{10})000\)/", item["Date"])
        if not stamp:
            raise ValueError("invalid timestamp")
        start = int(stamp[1])
        local = datetime.fromtimestamp(start, TEHRAN)
        if (local.date() != day or local.strftime("%H:%M") != item["Time"]
                or (verify_gmt and local.astimezone(timezone.utc).strftime("%H:%M") != item["GMT_Time"])
                or start in starts):
            raise ValueError("inconsistent iFilm day or time")
        starts[start] = item["Title"].strip()
    return starts


def film_rows(days, now):
    starts = sorted(item for day in days for item in day.items())
    for (start, name), (end, _) in zip(starts, starts[1:]):
        if end > now and 0 < end - start <= 3 * 3600 and name:
            yield "iFilmPersian.ir", start, end, name


def portal_rows(page, key, now):
    day = datetime.fromtimestamp(now, TEHRAN).replace(hour=0, minute=0, second=0, microsecond=0)
    label, station = STATIONS[key]
    # Unknown keys can return a complete and correctly dated Channel One page.
    title = re.search(r"<title>\s*جدول پخش شبکه\s+([^<-]+?)\s*-", page)
    date = re.search(r"""data-date=['"]([0-9-]{10})['"]""", page)
    if (not title or title[1] != label or not date or date[1] != day.date().isoformat()
            or "</html>" not in page.lower()):
        return
    by_start = {}
    for row in page.split("</tr>")[:600]:
        row = row[-18000:]
        clock = re.search(r"""text-center['"]>\s*([0-9]{2}:[0-9]{2})\s*</div>""", row)
        name = re.search(r"""program-name['"]>\s*<a\s[^>]{0,500}?title=['"]([^'"<>]{1,180})['"]""", row)
        span = re.search(r"([0-9]{2}:[0-9]{2}:[0-9]{2})\s*</div>", row)
        if not (clock and name and span):
            continue
        h, m = map(int, clock[1].split(":"))
        hours, minutes, seconds = map(int, span[1].split(":"))
        length = hours * 3600 + minutes * 60 + seconds
        if h >= 24 or max(m, minutes, seconds) >= 60 or not 0 < length <= 21600:
            continue
        start = int(day.timestamp()) + h * 3600 + m * 60
        text = html.unescape(name[1]).strip()
        if text and length > by_start.get(start, (0,))[0]:
            by_start[start] = length, text
    if len(by_start) < 2:
        return
    times = sorted(by_start)
    for i, start in enumerate(times):
        length, text = by_start[start]
        end = start + length
        if i + 1 < len(times):
            end = min(end, times[i + 1])
        if end > now:
            yield station, start, end, text


def collect(now):
    today = datetime.fromtimestamp(now, TEHRAN).date()
    days = []
    for day in (today, today + timedelta(days=1)):
        try:
            days.append(film_day(read(FILM.format(day)), day))
        except Exception as exc:
            logging.warning("iFilm %s skipped (%s)", day, type(exc).__name__)
    yield from film_rows(days, now)

    def station_rows(key):
        try:
            return list(portal_rows(read(PORTAL + key), key, now))
        except Exception as exc:
            logging.warning("IRIB %s skipped (%s)", key, type(exc).__name__)
            return []

    with ThreadPoolExecutor(max_workers=3) as pool:
        for rows in pool.map(station_rows, STATIONS):
            yield from rows
