"""Publisher-only extraction for a dated Pooya morning grid. No interpolation."""
from datetime import datetime
from cards14 import runs
from domestic10 import TEHRAN
from provinces13 import DAYS, solar


# Size and 6x8 masks of reviewed Persian clock digits. Reject unfamiliar fonts.
def parts(p,threshold):
    p=p.getchannel("B").point(lambda c:255 if c>threshold else 0)
    for a,b in runs([x for x in range(p.width) if p.crop((x,0,x+1,p.height)).getbbox()],1):
        col=p.crop((a,0,b,p.height))
        g=col.crop(col.getbbox())
        sig=int("".join("1" if c>=128 else "0" for c in g.resize((6,8)).tobytes()),2)
        yield g.width,g.height,sig


def clock(tile,threshold):
    glyphs=list(parts(tile,threshold))
    if len(glyphs)!=5 or not (1<=glyphs[2][0]<=2 and 5<=glyphs[2][1]<=7):
        return ""
    digits=[]
    for w,h,sig in glyphs[:2]+glyphs[3:]:
        if 4<=w<=5 and 4<=h<=5:
            digits.append("0")
            continue
        if h not in (10,11):
            return ""
        choices=sorted((min((sig^v).bit_count() for v in values),digit)
                       for digit,(low,high,values) in FONT.items() if low<=w<=high)
        if not choices or choices[0][0]>10 or (len(choices)>1 and choices[1][0]-choices[0][0]<3):
            return ""
        digits.append(choices[0][1])
    return "".join(digits)

FONT={
    "1": (2,3,(268019099825091,250207614562759,268036229362639)),
    "2": (6,7,(156404400849936,156392623244304)),
    "3": (9,10,(25151194268688,25151269765120,6989493109776)),
    "4": (7,8,(276553451766800,206219084104720)),
    "5": (8,9,(107501731586006,36028635552095,107496866191966)),
}


TITLES = {"آنی و مانی 3": "آنی و مانی ۳", "وومبتهای با هوش": "وومبت‌های باهوش",
          "خانم دکتر کوچک 2": "خانم دکتر کوچک ۲"}


def consistent(values):
    reads = [value for value in values if value]
    return reads[0] if len(reads) >= 2 and len(set(reads)) == 1 else ""


def intervals(day, times, titles, now):
    midnight = int(datetime(day.year,day.month,day.day,tzinfo=TEHRAN).timestamp())
    stamps = []
    for value in times:
        if not value:
            stamps.append(None)
            continue
        hour, minute = int(value[:2]), int(value[2:])
        if not (8 <= hour < 14 and minute in (0,15,30,45)):
            return
        stamps.append(midnight + hour*3600 + minute*60)
    known = [v for v in stamps if v]
    if known != sorted(set(known)):
        return
    for start,end,title in zip(stamps,stamps[1:],titles):
        if start and end and end>now and end-start<=1800 and title in TITLES:
            yield "PooyaTV.ir", start, end, TITLES[title]


def events(day, image, fas, now, ocr):
    if image.size != (572,800) or not solar(day):
        return
    _,month,index = solar(day)
    header = image.crop((196,82,368,114))
    date = consistent([ocr(fas,header,2,t,True).replace(" ","") for t in (85,95,105)])
    if date != DAYS[day.weekday()] + str(index) + month:
        return
    times, titles = [], []
    for i in range(12):
        y = round(160 + 51.55*i)
        tile = image.crop((124,y-14,199,y+14))
        times.append(consistent([clock(tile,t) for t in (149,152,155,158,161)]))
        field = image.crop((298,y-15,502,y+14)).getchannel("B")
        titles.append(consistent([ocr(fas,field,s,t,True) for s,t in
                                  ((2,80),(2,95),(3,115),(4,115))]))
    yield from intervals(day,times,titles,now)
