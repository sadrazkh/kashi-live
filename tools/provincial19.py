"""Read Qazvin's dated television schedule card. Publisher only."""
from datetime import datetime, timedelta
from html import unescape
import io
import logging
import os
import re
import urllib.request

from cards14 import runs
from domestic10 import NoRedirect, TEHRAN, read
from gemcards13 import Albums
from provinces13 import DAYS, solar
from satellite16 import normalize

URL = "https://t.me/s/qazvintv"
# Reviewed Persian clock digit shapes (width, height, 8 by 8 binary mask).
FONT = {
    "0": (5, 6, 1746410393481133080), "1": (4, 14, 3529976855057600271),
    "2": (8, 14, 4755658511450904592), "3": (10, 15, 5332260241628213280),
    "4": (9, 15, 1078893019604725776), "5": (9, 15, 1169876310114435070),
    "6": (9, 16, 2049352227644031104), "7": (9, 14, 14044174713945067536),
    "8": (9, 15, 578739200214950659), "9": (7, 15, 8970852690507007494)
}


def decode(glyphs):
    if len(glyphs) != 5 or not (2 <= glyphs[2][0] <= 3 and 5 <= glyphs[2][1] <= 7):
        return ""
    label = ""
    for w,h,bits in glyphs[:2]+glyphs[3:]:
        options = sorted(((bits ^ mask).bit_count(), digit)
                         for digit,(width,height,mask) in FONT.items()
                         if abs(w-width) <= 1 and abs(h-height) <= 2)
        if not options or options[0][0] > 11 or len(options)>1 and options[1][0]-options[0][0] < 4:
            return ""
        label += options[0][1]
    return label if re.fullmatch(r"(?:[01]\d|2[0-3])[0-5]\d",label) else ""


def clock(patch, threshold):
    binary = patch.convert("L").point(lambda c:255 if c<threshold else 0)
    columns = [x for x in range(binary.width) if binary.crop((x,0,x+1,binary.height)).getbbox()]
    glyphs = []
    for left, right in runs(columns,1):
        part = binary.crop((left,0,right,binary.height))
        shape = part.crop(part.getbbox())
        if shape.height < 4:
            continue
        bits = int("".join("1" if c>=128 else "0" for c in shape.resize((8,8)).tobytes()),2)
        glyphs.append((shape.width,shape.height,bits))
    return decode(glyphs)


def bulletins(page, now):
    today = datetime.fromtimestamp(now,TEHRAN).date()
    for post in reversed(page.split('data-post="qazvintv/')[1:]):
        stamp = re.search(r'<time datetime="([^"]{1,35})"',post)
        number = re.match(r'([0-9]{1,10})"',post)
        if not stamp or not number:
            continue
        try:
            published = datetime.fromisoformat(stamp[1].replace("Z","+00:00"))
        except ValueError:
            continue
        if not published.tzinfo or not 0 <= now-published.timestamp() < 36*3600:
            continue
        text = normalize(unescape(re.sub("<[^>]*>"," ",post))).replace(" ","")
        if "جدولپخشبرنامههایتلویزیونی#شبکه_قزوین" not in text or "qazvin.irib.ir/tv/live" not in text:
            continue
        for day in (today,today+timedelta(days=1)):
            if not solar(day):
                continue
            year,month,index = solar(day)
            label = DAYS[day.weekday()]+str(index)+month+"ماه"+str(year)
            if label not in text:
                continue
            parser = Albums("qazvintv")
            parser.feed(post)
            if list(parser.photos)==[int(number[1])]:
                yield day,label,parser.photos[int(number[1])]


def extract(image, date, api):
    from PIL import ImageOps
    from satellite16 import ocr
    if image.size != (800,576):
        return []
    header = ImageOps.invert(image.getchannel("G").crop((122,72,261,90)))
    for threshold in (104,111):
        patch = header.point(lambda c:255 if c>=threshold else 0).resize((278,36))
        api.SetImage(ImageOps.expand(patch,12,fill=255))
        if normalize(api.GetUTF8Text()).replace(" ","") != date or api.MeanTextConf()<72:
            return []
    slots = []
    for x,y in [(413,126),(25,130)]:
        for i in range(11):
            mid=round(y+38.5*i)
            box=image.crop((x+4,mid-11,x+60,mid+11))
            stamps=[clock(box,t) for t in (125,135,155,160,165)]
            values=set(stamps)-{""}
            if len(values)!=1 or stamps.count("")>3:
                slots.append(None)
                continue
            key=values.pop()
            # The first left-hand clock is ambiguous on the reviewed image.
            if x==25 and i==0:
                slots.append(None)
                continue
            title=image.crop((x+94,mid-11,x+345,mid+11))
            options=[ocr(api,title,s,t,False).replace("\u200e","").replace("\u200f","")
                     for s in (2,3) for t in ((120,130,140) if i%2 else (140,155,170))]
            agreed=[v for v in set(options) if v and options.count(v)>=2]
            name=agreed[0] if len(agreed)==1 else ""
            if name not in {"زندگی سلام (زنده)","خانه مهر-بازبخش","ملت مبعوث (زنده)",
                            "گزارش مردمی- 9 دی","اخبار شامگاهی","خبر روز","پدر امت"}:
                name=""
            slots.append((key,name))
    return slots


def intervals(slots, day, now):
    times=[slot[0] for slot in slots if slot]
    if times != sorted(set(times)):
        return
    def stamp(key):
        return int(datetime(day.year,day.month,day.day,int(key[:2]),int(key[2:]),tzinfo=TEHRAN).timestamp())
    for a,b in zip(slots,slots[1:]):
        if a and b and a[1]:
            start,end=stamp(a[0]),stamp(b[0])
            if end>now and 60<=end-start<=10800:
                yield "QazvinTV.ir",start,end,a[1]


def collect(now):
    if os.getenv("KASHI_OCR") != "1":
        return
    from pathlib import Path
    import tesserocr
    folder = os.getenv("TESSDATA_PREFIX") or str(next(Path("/usr/share/tesseract-ocr").glob("*/tessdata")))
    from PIL import Image
    seen=set()
    for day,label,url in bulletins(read(URL),now):
        if day in seen:
            continue
        seen.add(day)
        try:
            with urllib.request.build_opener(NoRedirect).open(url,timeout=6) as response:
                raw=response.read(1000001)
                if response.status!=200 or len(raw)>1000000:
                    continue
            with Image.open(io.BytesIO(raw),formats=["JPEG"]) as img:
                if img.size!=(800,576):
                    continue
                with tesserocr.PyTessBaseAPI(path=folder,lang="fas",psm=7) as api:
                    slots=extract(img.convert("RGB"),label,api)
            yield from intervals(slots,day,now)
        except Exception as error:
            logging.warning("Qazvin schedule unavailable (%s)",type(error).__name__)
