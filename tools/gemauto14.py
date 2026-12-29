"""Only extend GEM cards whose schedule pixels and reviewed mappings are identical."""
from datetime import datetime, timedelta, date
from hashlib import sha256
import json
import logging
import os
from pathlib import Path
import re
import time

from cards14 import fetch, MONTH
from domestic10 import TEHRAN, read
from gemcards13 import Albums, PAGES
from gemguide13 import expand

# Schedule bounds, pixel checksum, reviewed mapping checksum, date crops and thresholds.
KNOWN = {
    "GEMNature.tr": (
        190, 660, "f6679491d00f1fdb0b40cbeabce9330dba2f310df4cc545751917a6a14348245",
        "5947ef5f90c68545873eae45b86eacd1e1bf3d5121832e48b66afc544fdbd50b",
        [(462,145,486,161), (508,145,533,161), (533,145,572,161)], 180),
    "GEMFood.tr": (
        172, 685, "6c291b0f7025e62d94c136a3536d429bde1501d5f18db29a76d287f6c55647dd",
        "cdbb1667869a30cd4f546d4b147802f773dad7e26111eeaff81681ac50064d29",
        [(481,136,500,153), (522,136,537,153), (537,136,559,153)], 95),
    "GEMFood2.tr": (
        192, 660, "80b1ee933d97fb45558ce960c8f9199ff462ce65113cfd280c590fbebd3ace13",
        "a5cd2a9d313a3c7444fbb3be1b66c71697ae3e7b90ad0d9245c5dd9ef902fee4",
        [(491,159,508,173), (533,158,548,174), (548,158,572,174)], 140),
    "bollywood": (
        210, 598, "737c32d925c520635766eaec200c27742227459c128753e0e9f0102e10b6fd64",
        "4454bd56f357b475bb6ae1f22b7733c54f808bb106cca4f999563dd263c1477a",
        [(491, 170, 511, 185), (533, 170, 549, 185), (549, 170, 571, 185)], 160),
    "pixel_day": (
        190, 678, "36fc14b070b7a73316ad166fdce61f0d6411472b586d040748ff29a5091b8c94",
        "f5a2042c8ad3fc66ff57d1655ff0a4fdbc70ed2aabf6c82d951b854618b597eb",
        [(463, 164, 486, 180), (506, 164, 528, 180), (528, 164, 566, 180)], 160),
    "pixel_evening": (
        212, 632, "858168acf153a752762ba4e8425f79b07b3741ef9350250833d0b6754b8f283b",
        "f5a2042c8ad3fc66ff57d1655ff0a4fdbc70ed2aabf6c82d951b854618b597eb",
        [(469, 178, 490, 196), (514, 178, 535, 196), (535, 178, 566, 196)], 160),
}


def check_date(api, image, boxes, threshold, start, *, card=None):
    from PIL import ImageOps, Image
    # Pixel's two grids cover Sunday through Thursday and Sunday through Friday.
    last = start+timedelta(days=5 if card in ("bollywood","pixel_day") else 6)
    if card in ("pixel_day","pixel_evening"):
        start += timedelta(days=1)
    expected = (f"{start.day:02d}", f"{last.day:02d}", MONTH[last.month-1][:3])
    for j, box in enumerate(boxes):
        tile = ImageOps.autocontrast(ImageOps.invert(image.crop(box).convert("L")))
        chars = "0123456789" if j < 2 else "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz"
        api.SetVariable("tessedit_char_whitelist", chars)
        cutoff = threshold if j == 0 else 180
        if card in ("bollywood", "pixel_day", "pixel_evening"):
            cutoff = 160
        scales = (8, 10) if j == 0 and threshold == 95 else (6, 8)
        if card == "bollywood" and j == 1:
            cutoff, scales = 190, (6, 7)
        for scale in scales:
            patch = tile.resize((tile.width*scale, tile.height*scale), Image.Resampling.LANCZOS)
            binary = patch.point(lambda x: 255 if x > cutoff else 0)
            api.SetImage(ImageOps.expand(binary, 15, fill=255))
            if api.GetUTF8Text().strip() != expected[j] or api.MeanTextConf() < 80:
                return False
    return True


def matching(image):
    for station, (top, bottom, code, *_) in KNOWN.items():
        area = image.crop((0, top, image.width, bottom)).convert("L")
        if sha256(area.tobytes()).hexdigest() == code:
            return station
    return None


# These references include every pixel, including the printed dates. Never renew
# them using just a weekday, a similar layout or the other page of the album.
DATED = {
    22146: (date(2026, 12, 25), "bollywood_second",
            "b0989cab2b68ce5798e8cda6c668f5c82754e12b932a33296d81ba5d1b1b8a43"),
    22154: (date(2026, 12, 27), "classic_friday",
            "8882fa6d3c414f03040b07095ef8437a5f633da3e22ef7af4a1f67347fc0edf9"),
}


def classic_friday(now):
    # Only Friday has successive film slots within three hours on 22154.
    starts = [(17, 0, "سوارکار رنگ پریده"), (19, 30, "نابخشوده"), (22, 0, None)]
    slots = [(int(datetime(2027, 1, 1, h, m, tzinfo=TEHRAN).timestamp()), title)
             for h, m, title in starts]
    for (start, title), (end, _) in zip(slots, slots[1:]):
        if end > now and start < now+72*3600:
            yield "GEMClassic.tr", start, end, title


def extend(card, first, now, paired=False):
    station = {"bollywood":"GEMBollywood.tr", "pixel_day":"GEMPixel.tr",
               "pixel_evening":"GEMPixel.tr"}.get(card,card)
    grid = json.loads(Path(__file__).with_name("gem13.json").read_bytes())
    ranges = grid["stations"][station]
    if first.weekday() != 5 or sha256(json.dumps(ranges, sort_keys=True).encode()).hexdigest() != KNOWN[card][3]:
        return []
    shift = first-date(2026,12,26)
    for row in ranges:
        for field in ("first", "through"):
            row[field] = (date.fromisoformat(row[field])+shift).isoformat()
    # Explicit repeat clocks printed beside each premiere. Use a null boundary
    # when a repeat could refer to either of two different weekday titles.
    for span in ranges:
        s = span["starts"]
        if card == "bollywood":
            if not paired or first != date(2026, 12, 26):
                # Page one prints 20:00 only on Saturday, Monday and Wednesday.
                weekday = date.fromisoformat(span["first"]).weekday()
                limit = "2000" if weekday in (5, 0, 2) else "1900"
                span["starts"] = s = {k:v for k,v in s.items() if k <= limit}
            else:
                s.update({"0700":None, "1200":None})
            s.update({"0500":s["1900"], "0600":s["1800"], "0900":s["1700"],
                      "1000":s["1800"], "1100":s["1900"]})
        elif card == "pixel_day":
            span["starts"] = {k:v for k,v in s.items() if k <= ("1800" if paired else "1700")}
            if "1600" in s:
                span["starts"].update({"0800":s["1600"], "0900":None,
                                       "2000":s["1600"], "2100":s["1700"]})
                if paired:
                    span["starts"]["2200"] = None
        elif card == "pixel_evening":
            span["starts"] = {k:v for k,v in s.items() if k >= "1800"}
            span["starts"].update({"1000":s["1800"], "1100":s["1900"], "1130":s["1930"],
                                   "2200":s["1800"], "2300":s["1900"], "2330":s["1930"]})
            day = date.fromisoformat(span["first"])
            if paired and day.weekday() != 4:
                span["starts"]["2000"] = None
    ranges = [span for span in ranges if span["starts"]]
    grid["stations"] = {station:ranges}
    return list(expand(now, grid))


def albums(page, now):
    for post in re.split(r'data-post="gemtvhub/[0-9]+"', page, flags=re.I)[1:]:
        field = re.search(r'<time datetime="([^"]{1,35})"', post)
        if not field:
            continue
        try:
            when = datetime.fromisoformat(field[1].replace("Z", "+00:00"))
        except ValueError:
            continue
        if not when.tzinfo or not 0 <= now-when.timestamp() < 8*86400:
            continue
        day = when.astimezone(TEHRAN).date()
        parser = Albums("gemtvhub")
        parser.feed(post)
        for ident, url in parser.photos.items():
            if ident in DATED:
                if day == DATED[ident][0]:
                    yield ident, date(2026, 12, 26), url
            elif day.weekday() == 4:
                yield ident, day+timedelta(days=1), url


def collect(now, *, delivery_only=None):
    if os.getenv("KASHI_OCR") != "1":
        return
    import tesserocr
    folder = os.getenv("TESSDATA_PREFIX") or str(next(Path("/usr/share/tesseract-ocr").glob("*/tessdata")))
    deadline = time.monotonic()+85
    photos = {}
    base = url = PAGES["gemtvhub"]
    for _ in range(3):
        try:
            page = read(url)
            photos.update({n:(day, link) for n,day,link in albums(page, now)})
            before = re.search(r'data-post="gemtvhub/([0-9]{1,10})"', page, re.I)
            if len(photos) >= 14 or not before:
                break
            url = base+"?before="+before[1]
        except Exception as error:
            logging.warning("GEM album index skipped (%s)", type(error).__name__)
            break
    seen = {}
    with tesserocr.PyTessBaseAPI(path=folder, lang="eng", psm=7) as api:
        for post in sorted(photos, reverse=True)[:24]:
            if time.monotonic() > deadline:
                break
            try:
                first, url = photos[post]
                image = fetch(url, widths=(640, 641))
                if post in DATED:
                    _, name, digest = DATED[post]
                    if image.size == (640, 800) and sha256(image.tobytes()).hexdigest() == digest:
                        seen[name] = first
                    continue
                station = matching(image)
                if station is None or station in seen:
                    continue
                boxes, threshold = KNOWN[station][-2:]
                if check_date(api, image, boxes, threshold, first, card=station):
                    seen[station] = first
            except Exception as error:
                logging.warning("GEM card %d skipped (%s)", post, type(error).__name__)
    for card, first in seen.items():
        if card == "classic_friday":
            rows = list(classic_friday(now))
            if delivery_only is not None:
                delivery_only.update(rows)
            yield from rows
            continue
        if card == "bollywood_second":
            continue
        partner = {"pixel_day":"pixel_evening", "pixel_evening":"pixel_day",
                   "bollywood":"bollywood_second"}.get(card)
        paired = seen.get(partner) == first
        rows = extend(card, first, now, paired)
        if paired and card == "bollywood" and delivery_only is not None:
            # A reviewed second page is useful in delivery, but cannot renew itself.
            delivery_only.update(set(rows)-set(extend(card, first, now, False)))
        yield from rows
