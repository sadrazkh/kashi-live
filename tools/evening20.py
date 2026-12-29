"""Read reviewed layouts of four daily satellite TV bulletins on the publisher."""
from datetime import datetime
from hashlib import sha256
import re

from domestic10 import TEHRAN
from provinces13 import DAYS, solar

# The caption must include both the station and its broadcast marker.
LAYOUTS = {
    "NewFlix.ir": ("برنامه های شبکه NEWFLIX", "12149 V 27500", 718, 800),
    "SetarehTV.uk": ("شبکه ستاره تی وی", "10762 H 30000", 767, 800),
    "4UFamily.tr": ("فوریو فمیلی", "4U FAMILY TV HD", 591, 800),
    "KhaneHonarmandan.live": ("شبکه خانه هنرمندان", "10845", 720, 696),
}

# Exact binarized clock patches. Each crop is checked independently, so any
# movement or change to one printed clock invalidates its adjacent boundaries.
CLOCKS = {
    "4UFamily.tr": (132,204,[
        (356,960,"6432a3e9c4ea095f933b"), (416,1020,"ad347c0423bc5049fe6c"),
        (474,1080,"1e4a765a66eab1147274"), (534,1140,"208489be9d7d4e416bf3"),
        (592,1200,"157bff97ed9eef09533d")]),
    "KhaneHonarmandan.live": (588,689,[
        (443,1090,"0cf7beb0daf5797ca621"), (497,1260,"9d973c40fa3cdad0bdcb"),
        (550,1325,"5e291ef4b4aa8103802a"), (601,1440,"822a46cb6f7ff740e76b")]),
}


def patch_clock(image, left, right, row):
    y, minute, expected = row
    tile = image.crop((left,y-17,right,y+17)).convert("L").point(lambda c:255 if c>=131 else 0)
    if sha256(tile.tobytes()).hexdigest()[:20] == expected:
        return minute


def minute(value):
    if re.fullmatch(r"(?:[01][0-9]|2[0-3]):[0-5][0-9]", value):
        return 60*int(value[:2])+int(value[3:])


def intervals(key, day, slots, now):
    base = int(datetime(day.year, day.month, day.day, tzinfo=TEHRAN).timestamp())
    known = [row[0] for row in slots if row[0] is not None]
    if sorted(set(known)) != known:
        return
    for i,(start,title,length) in enumerate(slots):
        if start is None or not title or not any(c.isalpha() for c in title):
            continue
        following = slots[i+1][0] if i+1<len(slots) else None
        if length is None:
            if following is None:
                continue
            length = following-start
        if not (10<=length<=180) or (following is not None and start+length>following):
            continue
        end = base+60*(start+length)
        if end>now:
            yield key, base+60*start, end, title


def events(key, day, image, eng, fas, now, ocr):
    if image.size != LAYOUTS[key][2:] or not solar(day):
        return

    def read(api, box, invert=True, threshold=None):
        tile = image.crop(box)
        a,b = [ocr(api,tile,scale,threshold,invert) for scale in (2,3)]
        return a if a==b else ""

    def fa_date(box, invert=True, threshold=None):
        _,month,index = solar(day)
        value = read(fas, box, invert, threshold).replace(" ","")
        return value == DAYS[day.weekday()]+str(index)+month

    slots = []
    if key=="NewFlix.ir":
        if (read(eng,(178,17,561,109))!="NEWFLIX"
                or read(eng,(357,350,700,400))!=day.strftime("%A, %d %b %Y")):
            return
        for y,z,lines in [(481,550,[(478,504),(504,529)]), (566,625,[(563,597)]),
                          (636,698,[(638,671)]), (710,772,[(711,738)])]:
            clock = minute(read(eng,(13,y,81,z)))
            duration = read(eng,(390,y,437,z))
            parts = [read(eng,(178,a,325,b)) for a,b in lines]
            name = " ".join(parts) if all(parts) else ""
            if not re.fullmatch(r"[A-Za-z0-9 .'&():-]{3,80}",name):
                name = ""
            slots.append((clock,name,int(duration) if re.fullmatch("[0-9]{2,3}",duration) else 0))
    elif key=="SetarehTV.uk":
        if read(eng,(647,113,737,136)).upper()!="SETAREH TV" or not fa_date((345,57,621,125)):
            return
        for y,box in [(321,(285,259,538,302)), (432,(423,373,537,411)),
                      (543,(420,484,537,522)), (654,(425,595,537,633)), (765,None)]:
            clock = minute(read(eng,(384,y-18,462,y+18)))
            name = read(fas,box) if box else ""
            if name not in {"ویژه برنامه ماداگاسکار","بلورستان","ستاره شو","خبرنامه"}:
                name = ""
            slots.append((clock,name,None))
    else:
        left,right,rows = CLOCKS[key]
        if key=="4UFamily.tr":
            if not fa_date((419,32,550,77),False) or read(eng,(260,742,367,766))!="@4U_FAMILYTV":
                return
            for row in rows:
                y = row[0]
                name = read(fas,(344,y-20,530,y+20))
                if not re.fullmatch(r"سریال: (نهنگ آبی|جیران|برگ ریزان) قسمت [0-9]{1,3}",name):
                    name = ""
                slots.append((patch_clock(image,left,right,row),name,None))
        else:
            if not fa_date((414,55,666,96),True,160):
                return
            for row,box in zip(rows,[(350,425,564,466),(260,474,563,519),(322,530,564,572),None]):
                name = read(fas,box,False) if box else ""
                if name not in {"فیلم دنیای آبی","برنامه شب های تهران","فیلم مردان خلیج"}:
                    name = ""
                slots.append((patch_clock(image,left,right,row),name,None))
    yield from intervals(key,day,slots,now)
