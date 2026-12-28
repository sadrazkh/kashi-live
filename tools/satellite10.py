"""Optional public broadcaster listings for the static build. See docs/SATELLITE.md."""
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta, timezone
import html
import json
import re
import sys
from urllib.parse import urlencode
from urllib.request import urlopen

UTC = timezone.utc
TEHRAN = timezone(timedelta(hours=3, minutes=30))
PERSIANA = {name.lower(): "Persiana" + name + ".fr" for name in (
    "Family", "Series", "Cinema", "Korea", "Plus", "Iranian", "Comedy", "Reality",
    "Medical", "Docs", "Junior", "Fight", "Nostalgia", "Folk", "SetMix", "Travel",
    "Podcast", "Voyage")}
PERSIANA["turkey"] = "PersianaTurkiye.fr"


def read(url, form=None):
    with urlopen(url, data=urlencode(form).encode() if form else None, timeout=10) as res:
        buf = res.read(2_000_001)
    if len(buf) > 2_000_000:
        raise ValueError("oversize response")
    return buf.decode("utf-8-sig")


def instant(value):
    dt = datetime.fromisoformat(value.replace("Z", "+00:00"))
    if dt.tzinfo is None:
        raise ValueError("timezone required")
    return int(dt.timestamp())


def mbc(day):
    data = json.loads(read("https://api2.shahid.net/proxy/v2.1/shahid-epg-api/"
        f"?csvChannelIds=418308&from={day}T00:00:00.000Z"
        f"&to={day + timedelta(days=2)}T23:59:59.999Z&country=SA&language=en&Accept-Language=en"))
    for channel in data["items"]:
        if str(channel["channelId"]) == "418308":
            for row in channel["items"]:
                yield ("MBCPersia.ae", instant(row["actualFrom"]), instant(row["actualTo"]), row["title"])


def persiana(day):
    data = json.loads(read(f"https://persianagroup.tv/api/v1/programs?date={day}"))
    if data["date"] != str(day):
        return
    for row in data["programs"]:
        station = PERSIANA.get(str(row["channel_id"]).lower())
        if station and row["airs_on"] == str(day):
            yield station, row.get("starts_at"), row.get("ends_at"), row.get("title_fa") or row.get("title_en")


def ava(day, kind, nonce):
    data = json.loads(read("https://avatvnetwork.com/wp-admin/admin-ajax.php",
        dict(action="ava_get_schedule", nonce=nonce, date=day, type=kind)))
    if data.get("success") is not True:
        return
    station = "AVAFamily.ir" if kind == "movie" else "AVASeries.ir"
    midnight = int(datetime(day.year, day.month, day.day, tzinfo=TEHRAN).timestamp())
    starts = {}
    for card in data["data"]["html"].split('class="ava-card"')[1:]:
        attrs = re.match(r'\s+data-title="([^"]*)"\s+data-tehran-time="(\d\d:\d\d)"', card)
        if not attrs:
            raise ValueError("unknown AVA card")
        title, first = attrs.groups()
        # Only the Tehran column, never Kabul or a calculated repeat interval.
        column = card.partition('class="ava-city-label">تهران</span>')[2].split("</div>")[0]
        repeats = re.search(r'class="ava-repeat-row">([^<]+)', column)
        times = [first] + (re.findall(r"\d\d:\d\d", repeats[1]) if repeats else [])
        for clock in times:
            h, m = map(int, clock.split(":"))
            if h > 24 or m >= 60 or (h == 24 and m):
                raise ValueError("invalid clock")
            offset = (h * 60 + m) * 60 + (86400 if clock < first else 0)
            if offset in starts:
                raise ValueError("ambiguous AVA schedule")
            starts[offset] = html.unescape(title)
    ordered = sorted(starts)
    for a, b in zip(ordered, ordered[1:]):
        if b - a <= 3 * 3600:
            yield station, midnight + a, midnight + b, starts[a]


def collect(now):
    utc = datetime.fromtimestamp(now, UTC).date()
    local = datetime.fromtimestamp(now, TEHRAN).date()
    jobs = [(mbc, utc)] + [(persiana, utc + timedelta(days=i)) for i in range(-1, 3)]
    try:
        page = read("https://avatvnetwork.com/schedule/")
        nonce = re.search(r'var AVA_FE\s*=\s*(\{.*?\});', page)
        token = json.loads(nonce[1])["nonce"] if nonce else None
        for i in range(-1, 3):
            day = local + timedelta(days=i)
            if token and f'data-date="{day}"' in page:
                jobs.extend((ava, day, kind, token) for kind in ("movie", "series"))
    except Exception as exc:
        print("AVA schedule unavailable", type(exc).__name__, file=sys.stderr)

    def fetch(job):
        try:
            return list(job[0](*job[1:]))
        except Exception as exc:
            print(job[0].__name__, job[1], type(exc).__name__, file=sys.stderr)
            return []

    with ThreadPoolExecutor(max_workers=3) as pool:
        for batch in pool.map(fetch, jobs):
            for channel, start, end, title in batch:
                if (type(start) is int and type(end) is int and now < end
                        and start < now + 48 * 3600 and 0 < end - start <= 86400
                        and isinstance(title, str) and any(c.isalnum() for c in title)
                        and "://" not in title and title.strip().lower() not in {"tba", "tbd", "n/a"}):
                    yield channel, start, end, " ".join(title.split())[:160]
