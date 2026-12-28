"""Read dated Persian satellite TV bulletins on the publisher only."""
from datetime import datetime, timedelta
from html import unescape
import logging
import os
from pathlib import Path
import re
import time

from cards14 import fetch, MONTH, runs
from domestic10 import TEHRAN, read
from gemcards13 import Albums
from provinces13 import DAYS, DIGITS, solar

URL = "https://t.me/s/EPGnews"
# Caption, independent station marker, width, date, clock, title, row step, rows.
CARDS = {
    "PersianaTurkiye.fr": ("شبکه پرشیانا ترکیه", "Türksat", 725, (60,750,247,794),
                          (76,149,203,197), (319,153,496,219), 106.5, 5),
    "ClassicTV.ir": ("شبکه کلاسیک", "ClassicTV.wns.live", 640, (421,88,634,132),
                     (125,205,245,263), (257,193,477,251), 93.5, 6),
    "RaviTV.us": ("شبکه راوی", "LIVE.RAVITV.COM", 693, (405,5,683,58),
                  (534,73,675,119), (100,83,198,132), 91.1, 8),
    "IranFilmTV.ir": ("در شبکه ایران فیلم", "Iran Film HD", 600, (390,5,591,54),
                      (490,151,590,216), (165,152,486,211), 72.5, 7),
}


def normalize(value):
    return " ".join(value.translate(DIGITS).replace("\u200c","").split())


def posts(page, now):
    today = datetime.fromtimestamp(now, TEHRAN).date()
    for post in re.split(r'data-post="EPGnews/', page, flags=re.I)[1:]:
        num = re.match(r'(\d{1,10})"', post)
        stamp = re.search(r'<time datetime="([^"]{1,35})"', post)
        if not num or not stamp:
            continue
        try:
            when = datetime.fromisoformat(stamp[1].replace("Z","+00:00"))
        except ValueError:
            continue
        if not when.tzinfo or not 0 <= now-when.timestamp() <= 48*3600:
            continue
        text = normalize(unescape(re.sub("<[^>]*>", " ", post.split(">",1)[-1])))
        for key,(label,marker,*_) in CARDS.items():
            if label not in text or marker not in text:
                continue
            for day in (today,today+timedelta(days=1)):
                if not solar(day):
                    continue
                year,month,index = solar(day)
                if not re.search(DAYS[day.weekday()]+f"0?{index}{month}",text.replace(" ","")):
                    continue
                parser = Albums("EPGnews")
                parser.feed(post)
                if int(num[1]) in parser.photos:
                    yield key,day,int(num[1]),parser.photos[int(num[1])]


def ocr(api, image, scale, threshold, invert):
    from PIL import ImageOps
    patch = image.convert("L")
    if invert:
        patch = ImageOps.invert(patch)
    if threshold:
        patch = patch.point(lambda c:255 if c>=threshold else 0)
    patch = patch.resize((patch.width*scale,patch.height*scale))
    api.SetImage(ImageOps.expand(patch,12,fill=255))
    value = normalize(api.GetUTF8Text())
    return value if api.MeanTextConf() >= 80 else ""


# Reviewed 8x8 Persian clock glyphs on the Iran Film layout. Reject other fonts.
DIGIT = {"1":(8,25,3529764511068653318), "0":(8,9,1746337273789291528),
         "2":(14,25,4755658751969073168), "5":(16,24,1168750377928228862),
         "4":(15,25,5688186225850060816), "6":(15,24,2044743628952199296),
         "3":(18,24,14555491540994633776), "8":(17,24,1159703551038374851)}


def persian_clock(image, threshold):
    p = image.convert("L").point(lambda c:255 if c>threshold else 0)
    columns = [x for x in range(p.width) if p.crop((x,0,x+1,p.height)).getbbox()]
    result = ""
    for a,b in runs(columns,1):
        part = p.crop((a,0,b,p.height))
        glyph = part.crop(part.getbbox())
        if len(result)==2 and 3<=glyph.width<=6 and 12<=glyph.height<=17:
            result += ":"
            continue
        code = int("".join("1" if c>=128 else "0" for c in glyph.resize((8,8)).tobytes()),2)
        possible = sorted(((v^code).bit_count(),k) for k,(w,h,v) in DIGIT.items()
                          if abs(glyph.width-w)<=1 and abs(glyph.height-h)<=1)
        if not possible or possible[0][0]>10 or (len(possible)>1 and possible[1][0]-possible[0][0]<3):
            return ""
        result += possible[0][1]
    return result


def events(key, day, image, eng, fas, now):
    _,_,width,header,clock,title,step,count = CARDS[key]
    if image.size != (width,800) or not solar(day):
        return
    year,month,index = solar(day)
    classic = key=="ClassicTV.ir"
    film = key=="IranFilmTV.ir"
    turkey = key=="PersianaTurkiye.fr"
    expected = DAYS[day.weekday()]+str(index)+month+("" if film else str(year))
    if turkey:
        expected = MONTH[day.month-1]+str(day.day)
    for scale in (2,3):
        line = ocr(eng if turkey else fas,image.crop(header),scale,60 if turkey else None,not classic)
        if line.replace(" ","") != expected:
            return

    def crop(box,n):
        x,y,z,b = box
        return image.crop((x,y+round(n*step),z,b+round(n*step)))

    starts = []
    for n in range(count):
        patch = crop(clock,n)
        if film:
            values = {persian_clock(patch,t) for t in (183,190)}
        else:
            values = {ocr(eng,patch,s,65 if turkey else 140,turkey) for s in (2,3)}
        if len(values)!=1:
            continue
        value = values.pop()
        if re.fullmatch(r"(?:[01]\d|2[0-3]):[0-5][05]",value):
            when = datetime.fromisoformat(f"{day}T{value}:00+03:30")
            if n==count-1 and classic and when.hour<3:
                when += timedelta(days=1)
            starts.append((n,int(when.timestamp())))
    if len(starts)<3 or any(a>=b for (_,a),(_,b) in zip(starts,starts[1:])):
        return
    for (n,start),(j,end) in zip(starts,starts[1:]):
        if end<=now or j!=n+1 or end-start>10800:
            continue
        patch = crop(title,n)
        texts = [ocr(fas,patch,s,t,not classic) for s,t in
                 ([(2,125),(3,145),(2,165)] if classic else
                  [(1,48),(1,68),(3,76),(4,92)] if film else [(2,60),(3,76),(2,84),(4,92)])]
        for name in sorted(set(texts)):
            if texts.count(name)<2 or sum(texts.count(t)>=2 for t in set(texts) if t)!=1 or not re.fullmatch(r"[\u0621-\u06ff][\u0621-\u06ff 0-9]{2,64}",name):
                continue
            if key=="RaviTV.us" and name not in ("افبیآی","افبیای","گستره","دنیای مالکوم","خیابان کارناوال","عشق ابدی"):
                continue
            yield key,start,end,name
            break


def collect(now):
    if os.getenv("KASHI_OCR")!="1":
        return
    import tesserocr
    folder = os.getenv("TESSDATA_PREFIX") or str(next(Path("/usr/share/tesseract-ocr").glob("*/tessdata")))
    url = URL
    available = {}
    deadline = time.monotonic()+65
    for _ in range(5):
        try:
            page = read(url)
            for key,day,num,image in posts(page,now):
                available.setdefault((key,day),image)
            before = re.search(r'data-post="EPGnews/(\d{1,10})"',page,re.I)
            if not before or time.monotonic()>deadline:
                break
            url = URL+"?before="+before[1]
        except Exception as exc:
            logging.warning("Satellite bulletin unavailable (%s)",type(exc).__name__)
            break
    with tesserocr.PyTessBaseAPI(path=folder,lang="eng",psm=7) as eng, \
            tesserocr.PyTessBaseAPI(path=folder,lang="fas",psm=7) as fas:
        for (key,day),url in available.items():
            if time.monotonic()>deadline:
                break
            try:
                yield from events(key,day,fetch(url,widths=(CARDS[key][2],)),eng,fas,now)
            except Exception as exc:
                logging.warning("Satellite %s skipped (%s)",key,type(exc).__name__)
