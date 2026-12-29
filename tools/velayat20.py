"""Read recurring rows on Velayat's dated official television bulletin."""
from datetime import datetime
from hashlib import sha256
from html import unescape
import logging
import re
from urllib.parse import quote

from cards14 import fetch
from domestic10 import TEHRAN, read
from gemcards13 import Albums
from provinces13 import DAYS, DIGITS, solar

URL = "https://t.me/s/velayattv?q="+quote("#کنداکتور")
# Reviewed masks for the telewebion.net/live/velayat footer and main airtime
# column. Repeat columns at the left are never used to infer a duration.
FOOTER = "2dae8f529f6ac0408aa0"
CLOCKS = {
    "669267c79212be19382a": 18*60+55,
    "7adc27d0dab7887564a0": 19*60+10,
    "e7282c91286bc44a3c08": 20*60+25,
    "6f506fed06386fa82485": 20*60+40,
    "31b816d17bc7a8f478f0": 20*60+45,
}
NAMES = {
    "f06fd2687451639b6319": "رواق - عتبات عالیات",
    "400bbb16989eb42b40d8": "این الرجبیون (استاد ضیایی)",
}


def photo(page, now):
    today = datetime.fromtimestamp(now, TEHRAN).date()
    if not solar(today):
        return
    _,month,index = solar(today)
    label = f"امروز{DAYS[today.weekday()]}{index}{month}"
    for post in reversed(page.split('data-post="velayattv/')[1:]):
        number = re.match(r'([0-9]{1,10})"',post)
        stamp = re.search(r'<time datetime="([^"]{1,35})"',post)
        if not number or not stamp:
            continue
        try:
            at = datetime.fromisoformat(stamp[1].replace("Z","+00:00"))
        except ValueError:
            continue
        if not at.tzinfo or at.timestamp()>now or at.astimezone(TEHRAN).date()!=today:
            continue
        text = unescape(re.sub("<[^>]*>", " ", post.split(">",1)[-1])).translate(DIGITS)
        text = re.sub(r"[\s\u200c]","",text)
        if not all(token in text for token in (label,"#کنداکتور","شبکهجهانیولایت","@velayattv")):
            continue
        images = Albums("velayattv")
        images.feed(post)
        if list(images.photos)==[int(number[1])]:
            return images.photos[int(number[1])]


def mask(image, box):
    ink = image.crop(box).convert("L").point(lambda c:255 if c>=141 else 0)
    return sha256(ink.tobytes()).hexdigest()[:20]


def events(image, now, fas, ocr):
    day = datetime.fromtimestamp(now, TEHRAN)
    if image.size!=(450,800) or mask(image,(47,757,254,788))!=FOOTER:
        return
    weekday = image.crop((248,57,377,84)).getchannel("R")
    for threshold in (110,130):
        value = ocr(fas,weekday,2,threshold,True).replace(" ","").replace("آمروز","امروز")
        if value != "امروز"+DAYS[day.weekday()]:
            return
    midnight = int(day.replace(hour=0,minute=0,second=0,microsecond=0).timestamp())
    for row in (6,10):
        y = round(182+32.2*row)
        y2 = round(182+32.2*(row+1))
        title = NAMES.get(mask(image,(258,y-10,428,y+10)))
        start = CLOCKS.get(mask(image,(177,y-10,235,y+10)))
        stop = CLOCKS.get(mask(image,(177,y2-10,235,y2+10)))
        if title and start and stop and 10<=stop-start<=20 and midnight+stop*60>now:
            yield "VelayatTV.ir", midnight+start*60, midnight+stop*60, title


def collect(now, fas, ocr):
    try:
        url = photo(read(URL),now)
        if url:
            yield from events(fetch(url,widths=(450,)),now,fas,ocr)
    except Exception as exc:
        logging.warning("Velayat bulletin unavailable (%s)",type(exc).__name__)
