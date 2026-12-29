"""Bounded Persiana schedule OCR for the publisher. Android never loads these tools."""
from datetime import datetime, timedelta
from html import unescape
import io
import logging
import os
from pathlib import Path
import re
import time
from urllib.request import build_opener

from domestic10 import NoRedirect, TEHRAN, read
from gemcards13 import Albums, PAGES
from persiana13 import expand
from provinces13 import DAYS, DIGITS, solar

# Channel-specific footer colour sampled from the reviewed 640 x 800 cards.
LAYOUTS = {
    "جونیور": ("Junior", (222, 23, 148)),
    "ایرانیان": ("Iranian", (1, 132, 126)),
    "کمدی": ("Comedy", (230, 113, 0)),
    "پلاس": ("Plus", (255, 130, 1)),
    "ریلیتی": ("Reality", (175, 21, 133)),
    "داکس": ("Docs", (0, 70, 119)),
    "تین": ("Teen", (190, 77, 1)),
    "پادکست": ("Podcast", (204, 96, 23)),
    "ویاژ": ("Voyage", (41, 125, 162)),
    "سینما": ("Cinema", (186, 12, 47)),
    "فمیلی": ("Family", (63, 158, 56)),
    "سریز": ("Series", (94, 53, 109)),
    "کره": ("Korea", (228, 27, 121)),
}
MONTH = "January February March April May June July August September October November December".split()


def captions(page, now):
    today = datetime.fromtimestamp(now, TEHRAN).date()
    for post in re.split(r'data-post="Persianatv/', page, flags=re.I)[1:]:
        number = re.match(r'([0-9]{1,10})"', post)
        stamp = re.search(r'<time datetime="([^"]{1,35})"', post)
        if not number or not stamp:
            continue
        try:
            when = datetime.fromisoformat(stamp[1].replace("Z", "+00:00"))
        except ValueError:
            continue
        if not when.tzinfo or not 0 <= now-when.timestamp() <= 48*3600:
            continue
        text = unescape(re.sub(r"<[^>]*>", " ", post)).translate(DIGITS)
        text = " ".join(text.replace("\u200c", "").split())
        header = re.search(r"جدول پخش شبکه پرشیانا (\S+) ([^0-9-]{2,16}) *- *(\d{1,2}) (\S+) ماه (\d{4})\b", text)
        if not header or header[1] not in LAYOUTS:
            continue
        for day in (today, today+timedelta(days=1)):
            if (DAYS[day.weekday()] != header[2].replace(" ", "")
                    or solar(day) != (int(header[5]), header[4], int(header[3]))):
                continue
            parser = Albums("Persianatv")
            parser.feed(post)
            ident = int(number[1])
            if ident in parser.photos:
                photos = [parser.photos[ident]]
                for n in (ident+1, ident+2):
                    if n not in parser.photos:
                        break
                    photos.append(parser.photos[n])
                yield day, header[1], ident, tuple(photos)


def fetch(url, widths=(640,), height=800):
    from PIL import Image
    with build_opener(NoRedirect).open(url, timeout=6) as res:
        raw = res.read(1000001)
        if res.status != 200 or len(raw) > 1000000:
            raise ValueError("Unexpected photo")
    with Image.open(io.BytesIO(raw), formats=["JPEG"]) as img:
        if img.width not in widths or img.height != height:
            raise ValueError("Unknown template")
        return img.convert("RGB")


def runs(ys, gap):
    first = last = None
    for y in ys:
        if first is None or y-last > gap:
            if first is not None:
                yield first, last+1
            first = y
        last = y
    if first is not None:
        yield first, last+1


def layout(img, channel):
    name, rgb = LAYOUTS[channel]
    pixel = img.load()

    def similar(x, y, tolerance):
        return max(abs(a-b) for a, b in zip(pixel[x, y], rgb)) <= tolerance

    if img.size != (640, 800) or not all(similar(16, y, 8) for y in (760, 780)):
        return []
    x, end, left, height, offset = 34, 161, 275, 91, 12
    if name == "Cinema":
        left, height, offset = 169, 114, 53
    elif name == "Voyage":
        x, end, left, height, offset = 62, 177, 185, 82, 6
    elif name == "Podcast":
        x, end, left, height, offset = 46, 169, 177, 87, 6
    marks = (y for y in range(65, 740)
             if sum(similar(a, y, 35) for a in range(left+3, 442, 4)) >= (440-left)//25)
    bands = [(a, b) for a, b in runs(marks, 7) if b-a >= 12]
    if not 1 <= len(bands) <= 7 or any(abs(b-a-height) > 5 for a,b in bands):
        return []
    if any(not 6 <= a-b <= 20 for (_, b), (a, _) in zip(bands, bands[1:])):
        return []
    return [(img.crop((x+2, a+offset, end-1, a+offset+40)),
             img.crop((left, a+3, 456 if left != 185 else 444, b-3))) for a,b in bands]


def mask(img, cutoff):
    from PIL import ImageChops
    red, green, blue = img.split()
    return ImageChops.darker(red, ImageChops.darker(green, blue)).point(
        lambda value: 0 if value >= cutoff else 255)


def agree(api, img, *, clocks=False, floor=78):
    from PIL import ImageOps
    readings = []
    for scale, cutoff in [(2, 169), (3, 182)]:
        clean = mask(img, cutoff)
        if clocks:
            bounds = clean.point(lambda v: 255-v).getbbox()
            if not bounds or bounds[3]-bounds[1] < 25:
                return ""
        api.SetImage(ImageOps.expand(clean.resize((scale*img.width, scale*img.height)), 20, fill=255))
        label = " ".join(api.GetUTF8Text().split())
        if not label or api.MeanTextConf() < floor:
            return ""
        readings.append(label)
    return readings[0] if readings[0] == readings[1] else ""


def tight(api, img, *, samples=((1,160), (2,176)), clock=False):
    from PIL import ImageOps
    texts = []
    for scale, cutoff in samples:
        clean = mask(img, cutoff)
        bounds = ImageOps.invert(clean).getbbox()
        if not bounds or (clock and bounds[3]-bounds[1] < 25):
            return ""
        clean = clean.crop(bounds)
        patch = clean.resize((clean.width*scale, clean.height*scale))
        api.SetImage(ImageOps.expand(patch, 15, fill=255))
        label = " ".join(api.GetUTF8Text().split()).translate(str.maketrans("يك", "یک"))
        if not label or api.MeanTextConf() < 78:
            return ""
        texts.append(label)
    return texts[0] if texts[0] == texts[1] else ""


def title(img, eng, fas, channel=None):
    if channel in ("ایرانیان", "ویاژ", "پادکست"):
        samples = ((2,150),(3,160)) if channel == "پادکست" else ((1,160),(2,176))
        label = tight(fas, img, samples=samples)
        if re.fullmatch(r"[\u0600-\u06ff\u200c .،!?()-]{3,100}", label):
            return label
        return ""

    # Only accept the full lower English line or an entirely Persian cell.
    plane = mask(img, 170).load()
    groups = list(runs((y for y in range(img.height)
                       if sum(plane[x,y] == 0 for x in range(img.width)) >= 3), 3))
    groups = [(a,b) for a,b in groups if b-a > 6]
    if not groups:
        return ""
    start = groups[0][0]
    api = fas
    if len(groups) == 2 and groups[1][0] > img.height//2-4:
        start = groups[1][0]
        api = eng
    label = agree(api, img.crop((0, max(0,start-2), img.width, img.height)))
    if not 3 <= len(label) <= 100 or "://" in label:
        return ""
    if api is eng:
        if not re.fullmatch(r"[a-zA-Z0-9 .,:!?'&()-]+", label) or not re.search("[A-Za-z]{2}", label):
            return ""
    elif not re.fullmatch(r"[\u0600-\u06ff\u200c .،!?()-]+", label):
        return ""
    return label


def events(img, day, channel, post, now, eng, fas):
    rows = []
    for card in (img if isinstance(img, tuple) else (img,)):
        part = layout(card, channel)
        if not part:
            return []
        footer = agree(eng, card.crop((15, 753, 222, 796)))
        if not footer:
            footer = tight(eng, card.crop((27, 756, 205, 791)), samples=((1,160),(4,175)))
        if footer not in (f"{MONTH[day.month-1]} {day.day}", f"{MONTH[day.month-1]} {day.day:02d}"):
            return []
        rows.extend(part)
    times = []
    for clock, _ in rows:
        value = agree(eng, clock, clocks=True)
        if not value:
            value = tight(eng, clock, samples=((1,150),(2,155)), clock=True)
        times.append(value.replace(" ", ""))
    known = [t for t in times if t]
    # Two different shows with the same final start cannot bound one another.
    if len(times) >= 4 and times[-1] and times[-2] == times[-1]:
        rows, times, known = rows[:-2], times[:-2], known[:-2]
        if len(known) < 2:
            return []
    elif len(known) < 3:
        return []
    if (any(not re.fullmatch(r"(?:[01]\d|2[0-3]):[0-5][05]", t) for t in known)
            or known != sorted(set(known))):
        return []
    starts = {}
    for i, (clock, (_, text)) in enumerate(zip(times, rows)):
        if clock:
            adjacent = i+1 < len(rows) and times[i+1]
            starts[clock.replace(":", "")] = title(text, eng, fas, channel) if adjacent else None
    page = dict(station="Persiana"+LAYOUTS[channel][0]+".fr", day=day.isoformat(), post=post, starts=starts)
    return list(expand([page], now))


def collect(now):
    if os.getenv("KASHI_OCR") != "1":
        return
    import tesserocr
    base = PAGES["Persianatv"]
    end = time.monotonic()+105
    available = {}
    url = base
    for _ in range(3):
        try:
            page = read(url)
            for day, channel, ident, image in captions(page, now):
                key = day, channel
                if key not in available or available[key][0] < ident:
                    available[key] = ident, image
            before = re.search(r'data-post="Persianatv/([0-9]{1,10})"', page, re.I)
            if not before:
                break
            url = base+"?before="+before[1]
        except Exception as error:
            logging.warning("Card index unavailable (%s)", type(error).__name__)
            break
    folder = os.getenv("TESSDATA_PREFIX") or str(next(Path("/usr/share/tesseract-ocr").glob("*/tessdata")))
    with tesserocr.PyTessBaseAPI(path=folder, lang="eng", psm=6) as eng, \
            tesserocr.PyTessBaseAPI(path=folder, lang="fas", psm=6) as fas:
        for (day, channel), (post, images) in sorted(available.items(), reverse=True):
            if time.monotonic() > end:
                break
            try:
                cards = []
                for image in images:
                    if time.monotonic() > end:
                        return
                    cards.append(fetch(image))
                yield from events(tuple(cards), day, channel, post, now, eng, fas)
            except Exception as error:
                logging.warning("Persiana post %d skipped (%s)", post, type(error).__name__)
