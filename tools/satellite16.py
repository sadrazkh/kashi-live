"""Read dated Persian satellite TV bulletins on the publisher only."""
from datetime import datetime, timedelta
from html import unescape
import logging
import os
import pooya20
import evening20
import velayat20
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
    **evening20.LAYOUTS,
    "PooyaTV.ir": ("جدول پخش شبکه پویا", "11881 H 27500", 572, None, None, None, 0, 12),
    # Internal layout key only. Both children's blocks emit PooyaTV.ir.
    "Nahal": ("جدول پخش شبکه نهال", "11881 H 27500", 569, None, None, None, 0, 16),
    "PersianaChina.fr": ("شبکه پرشیانا آسیا", "#پرشیانا_آسیا", 640, (30,750,220,795),
                         (30,113,161,155), (274,146,456,186), 102, 6),
    "PersianaFight.fr": ("شبکه پرشیانا فایت", "#جدول_پخش", 640, (32,750,225,798),
                         (34,148,162,191), (175,100,455,189), 102, 6),
    "4UTV.tr": ("جهانی فوریو", "4U TV HD", 552, (359,33,491,66),
                (157,119,248,150), (258,136,488,168), 88.5, 8),
    "FX1.ir": ("در FX1", "FX 1 HD", 600, (408,52,525,82),
               (11,97,101,137), (106,100,438,137), 102.8, 6),
    "FX2.ir": ("در FX2", "FX 2 HD", 600, (401,39,527,72),
               (21,193,105,231), (63,245,206,270), 89, 6),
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


def posts(page, now, channel="EPGnews"):
    today = datetime.fromtimestamp(now, TEHRAN).date()
    for post in re.split(r'data-post="'+re.escape(channel)+'/', page, flags=re.I)[1:]:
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
            if key.startswith("FX") != (channel == "FXTVFANS"):
                continue
            caption = text.replace("ي","ی") if key=="PersianaChina.fr" else text
            if key in evening20.LAYOUTS:
                caption = caption.replace("ہ","ه").replace("ي","ی")
            if label not in caption or marker not in caption:
                continue
            for day in (today,today+timedelta(days=1)):
                if not solar(day):
                    continue
                year,month,index = solar(day)
                dated = caption.replace(" ","")
                if key in ("PooyaTV.ir","Nahal"):
                    prefix = re.escape(label.replace(" ",""))+"🔰?"+DAYS[day.weekday()]
                    if channel!="EPGnews" or not re.search(prefix+f"0?{index}{month}",dated):
                        continue
                elif key=="PersianaChina.fr":
                    if not re.search(DAYS[day.weekday()]+f"-?0?{index}{month}ماه{year}",dated):
                        continue
                elif not re.search(DAYS[day.weekday()]+f"0?{index}{month}",dated):
                    continue
                parser = Albums(channel)
                parser.feed(post)
                photo = int(num[1])
                if key=="PersianaFight.fr":
                    if str(year) not in text or list(parser.photos)!=[photo,photo+1,photo+2]:
                        continue
                    photo += 1  # Cover, daytime, overnight. Exclude overnight.
                if photo in parser.photos:
                    yield key,day,photo,parser.photos[photo]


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


# Clock glyphs of the 4U main column. Unreviewed shapes are deliberately absent.
FOUR_U = {"1":(6,22,18374404452783193983), "2":(14,22,16710604761386213472),
          "3":(20,22,15852670688323223744), "4":(17,22,14398004710166552800),
          "5":(23,24,1159743316722188158), "7":(18,23,14044306656414414872),
          "9":(15,23,4359193610919741191), "0":(13,13,4359201796086726168)}


def persian_clock(image, threshold, font=DIGIT):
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
        possible = sorted(((v^code).bit_count(),k) for k,(w,h,v) in font.items()
                          if abs(glyph.width-w)<=1 and abs(glyph.height-h)<=1)
        if not possible or possible[0][0]>10 or (len(possible)>1 and possible[1][0]-possible[0][0]<3):
            return ""
        result += possible[0][1]
    return result


def events(key, day, image, eng, fas, now):
    if key in evening20.LAYOUTS:
        yield from evening20.events(key,day,image,eng,fas,now,ocr)
        return
    if key=="Nahal":
        yield from pooya20.nahal(day, image, fas, now, ocr)
        return
    if key=="PooyaTV.ir":
        yield from pooya20.events(day, image, fas, now, ocr)
        return
    _,_,width,header,clock,title,step,count = CARDS[key]
    if image.size != (width,800) or not solar(day):
        return
    year,month,index = solar(day)
    classic = key=="ClassicTV.ir"
    film = key=="IranFilmTV.ir"
    turkey = key=="PersianaTurkiye.fr"
    expected = DAYS[day.weekday()]+str(index)+month+("" if film else str(year))
    fight = key=="PersianaFight.fr"
    china = key=="PersianaChina.fr"
    if turkey or fight or china:
        expected = MONTH[day.month-1]+str(day.day)
    four = key=="4UTV.tr"
    fx1 = key=="FX1.ir"
    fx2 = key=="FX2.ir"
    if four or fx2:
        expected = DAYS[day.weekday()]+str(index)+month
    if fx1:
        expected = str(index)+month+str(year)
    for scale in (2,3):
        if china:
            # Asia carries the original PersianaChina social label on these daily cards.
            if (ocr(eng,image.crop(header),scale,80,True).replace(" ","")!=expected or
                    ocr(eng,image.crop((75,5,225,49)),scale,None,True)!="PersianaChina"):
                return
            continue
        if fight:
            if (ocr(eng,image.crop(header),scale,120,True).replace(" ","") != expected or
                    ocr(eng,image.crop((255,752,390,798)),scale-1,120,True)!="FIGHT"):
                return
            continue
        line = ocr(eng if turkey else fas,image.crop(header),scale,60 if turkey else 115 if fx1 else None,not (classic or four))
        if line.replace(" ","") != expected:
            return

    def crop(box,n):
        x,y,z,b = box
        return image.crop((x,y+round(n*step),z,b+round(n*step)))

    starts = []
    for n in range(count):
        patch = crop(clock,n)
        if four:
            values = {persian_clock(patch,t,FOUR_U) for t in (168,172)}
        elif china:
            values = {ocr(eng,patch,s,t,True) for s,t in ((2,None),(3,80))}
        elif fight:
            values = {ocr(eng,patch,s,t,True) for s,t in ((2,120),(3,130))}
        elif film:
            values = {persian_clock(patch,t) for t in (183,190)}
        else:
            values = {ocr(eng,patch,s,65 if turkey else 105 if fx1 else 130 if fx2 else 140,turkey or fx1 or fx2) for s in (2,3)}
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
        if china:
            english = {ocr(eng,patch,s,t,True) for s,t in ((1,60),(2,85))}
            if len(english)!=1:
                continue
            name = english.pop()
            if not re.fullmatch(r"[A-Z][A-Za-z0-9 .:'-]{2,50}",name):
                continue
            native = {ocr(fas,crop((274,104,456,150),n),s,60,True) for s in (1,2,3)}
            if len(native)==1:
                text = native.pop()
                if re.fullmatch(r"[آ-ی][آ-ی ]{2,50}",text):
                    name = text
            yield key,start,end,name
            continue
        if fight:
            labels = {"UFC":"UFC", "PFLMMA":"PFL MMA", "کیو کوشین کاراته":"کیو کوشین کاراته",
                      "مسابقة سیلی قدرتی":"مسابقه سیلی قدرتی", "بوکس بدون دستکش":"بوکس بدون دستکش",
                      "جودو گرند اسلم آستانه":"جودو گرند اسلم آستانه"}
            texts = [ocr(api,patch,s,t,True) for api in (fas,eng)
                     for s,t in ((1,120),(2,120),(3,130),(2,None))]
            names = {labels[t] for t in texts if t in labels and texts.count(t)>=2}
            if len(names)==1:
                yield key,start,end,names.pop()
            continue
        if fx1 or fx2 or four:
            # FX2 uses the left column only. Never bridge the two columns.
            passes = [(2,50),(2,82),(3,70)] if fx1 else [(2,None),(3,None),(3,85),(2,90)]
            texts = [ocr(eng if fx1 else fas,patch,s,t,True) for s,t in passes]
            names = [v for v in set(texts) if v and texts.count(v)>=2]
            if len(names)!=1:
                continue
            name = names[0]
            if fx1:
                if not re.fullmatch(r"[A-Z][A-Z0-9 :'\-]{3,55}",name) or name.endswith(("PART","-")):
                    continue
            elif fx2:
                if name not in ("وقت ماجراجویی","زنده باد شاه جولین","نمایش کله فنجونی","دخترکفشدوزکی"):
                    continue
            elif not re.fullmatch(r"زنها فرشتهاند 2 - 1398|ساعتی با فوریو [0-9]{1,4}|خدا همان خداست 2026",name):
                continue
            yield key,start,end,name
            continue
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
    try:
        for key,day,num,image in posts(read("https://t.me/s/FXTVFANS"),now,"FXTVFANS"):
            available.setdefault((key,day),image)
    except Exception as exc:
        logging.warning("FX bulletin unavailable (%s)",type(exc).__name__)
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
                height = CARDS[key][3] if key in evening20.LAYOUTS else 800
                image = fetch(url,widths=(CARDS[key][2],),height=height)
                yield from events(key,day,image,eng,fas,now)
            except Exception as exc:
                logging.warning("Satellite %s skipped (%s)",key,type(exc).__name__)
        yield from velayat20.collect(now,fas,ocr)
