"""Publisher-only extraction of the dated Pooya and Nahal grids."""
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


def clock(tile,threshold,*,afternoon=False):
    glyphs=list(parts(tile,threshold))
    if len(glyphs)!=5 or not (1<=glyphs[2][0]<=2 and 5<=glyphs[2][1]<=7):
        return ""
    digits=[]
    for w,h,sig in glyphs[:2]+glyphs[3:]:
        if 4<=w<=(6 if afternoon else 5) and 4<=h<=5:
            digits.append("0")
            continue
        if h not in (10,11) and not (afternoon and h==12):
            return ""
        font = NAHAL_FONT if afternoon else FONT
        choices=sorted((min((sig^v).bit_count() for v in values),digit)
                       for digit,(low,high,values) in font.items() if low<=w<=high)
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


def intervals(day, times, titles, now, *, afternoon=False):
    midnight = int(datetime(day.year,day.month,day.day,tzinfo=TEHRAN).timestamp())
    stamps = []
    for value in times:
        if not value:
            stamps.append(None)
            continue
        hour, minute = int(value[:2]), int(value[2:])
        if afternoon:
            if not (14 <= hour < 22 and minute in (0,15,30,45,50)):
                return
        elif not (8 <= hour < 14 and minute in (0,15,30,45)):
            return
        stamps.append(midnight + hour*3600 + minute*60)
    known = [v for v in stamps if v]
    if known != sorted(set(known)):
        return
    for start,end,title in zip(stamps,stamps[1:],titles):
        if start and end and end>now and end-start<=(3600 if afternoon else 1800):
            if afternoon and title in NAHAL_TITLES:
                yield "PooyaTV.ir", start, end, title
            elif not afternoon and title in TITLES:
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


# Nahal uses a heavier clock font. Each digit is matched independently.
NAHAL_FONT = {
    "1": (2,3,(56964355781583,268019099825091,215019970163660,250482477789639,250688650899911)),
    "3": (9,10,(165853890937872,20753252680720,147746854141952,148296505100320,7264916342784,3161066636288)),
    "4": (7,8,(281261828572688,100667026899984,30710088926224,206357068317712)),
    "5": (8,9,(106397941866462,36041524649936,71225917709182,106410826670046,54733239623640)),
    "6": (7,7,(56952197057584,54864909993520,63660533318672)),
    "7": (7,8,(227837515711244,219041422688512)),
    "8": (7,8,(53614549789923,35747490130113,36022099471843)),
    "9": (7,7,(125265373835459,127464933699778)),
}

# Reviewed word shapes, keyed by title only. No row, day or time information.
NAHAL_TITLES = {
    "بچه رئیس": (69, 18,
        0x800000000000000000000000000c38004918441e6f3c7fffce1fffffc0030c00808000001800180000000000000),
    "جعبه کاردستی": (89, 14,
        0x130000000000120000000004130404400026118c1ef9ffe25f9ffff9ffee4f0fffcd8000c000000700008000800),
    "راز شهر سوخته": (103, 15,
        0x800000000100840c000000008c4f604060608ecf77e2e7e213fc7fc3ffc210003006f0063000200460042),
    "راستی مکانیک ۳": (111, 16,
        0x2006000000b0403400000cf0403400000cc020b22000118336fff20d7101ff9ff2ffe100000003e00300040001c002),
    "رعنا دختر دهقان ۲": (130, 14,
        0x2000000200c02000000200c034c8022308c036ec03b31880fee4539359825fec7f31fd02c008402001018000800003),
    "فوتبالیست‌ها": (85, 15,
        0x800008000000b00008000000b00069c40000b036f9ec4f4cb3377fe7ffff9fe7e003000000078000000002060),
    "قصه‌های ناخوانده": (117, 16,
        0x4010030000004010030003c849900b7313c559d21b777bdf5f8e79f7ff9a1e0c6c8096001800380000),
    "ماجراهای میرزا بلد": (129, 16,
        0x20000000000820000830100820000db0906920082df1d33f2bfceff7dffe2bfcb7878f001a00e00c00001000e00800),
    "ماجراهای نوید": (99, 15,
        0x203002000080303002020000333062022cc1b3b0f2336ecd97f63b7fef8d9f87e3f4060d800600004c078004200),
    "ماجراهای پدینگتون": (135, 15,
        0x200004100800640004100800601004d0882d209214d0ebbdb69677f6cbbfffbc53d78fec0000580400680000700400),
    "ماجراهای چیپ و دیل ۲": (145, 14,
        0x20000008408c20000008408c2220082b468829601c2b47b8bb67fcefdef8ba27f8a75c70c06000e0300000000040200),
    "کتاب شیرین ۷": (97, 16,
        0x103900000000104600000000106600240088d0361264db88db161be7ff0f8fe00e0c0000000000080000000),
}


def signature(field, threshold):
    mask = field.getchannel("B").point(lambda c: 255 if c > threshold else 0)
    box = mask.getbbox()
    if not box:
        return None
    ink = mask.crop(box)
    sig = int("".join("1" if c>=96 else "0" for c in ink.resize((48,8)).tobytes()),2)
    return ink.width, ink.height, sig


def nahal_title(field, threshold):
    pattern = signature(field, threshold)
    if not pattern:
        return ""
    w, h, bits = pattern
    matches = [name for name, (width, height, mask) in NAHAL_TITLES.items()
               if (w, h) == (width, height) and (bits ^ mask).bit_count() <= 5]
    return matches[0] if len(matches) == 1 else ""


def nahal(day, image, fas, now, ocr):
    if image.size != (569,800) or not solar(day):
        return
    _, month, index = solar(day)
    station = image.crop((91,2,180,52)).getchannel("B")
    if consistent([ocr(fas,station,2,t,True) for t in (75,95,115)]) != "نهال":
        return
    header = image.crop((208,77,386,109))
    date = consistent([ocr(fas,header,2,t,True).replace(" ","") for t in (60,90,105)])
    if date != DAYS[day.weekday()] + str(index) + month:
        return
    times, titles = [], []
    # The last start has no printed end. Its predecessor spans over an hour.
    for i in range(15):
        y = round(157 + 35.55*i)
        tile = image.crop((157,y-11,219,y+11))
        times.append(consistent([clock(tile,t,afternoon=True) for t in (168,170,172,174,176)]))
        field = image.crop((300,y-11,457,y+12))
        titles.append(consistent([nahal_title(field,t) for t in (161,164,166,169)]))
    yield from intervals(day,times,titles,now,afternoon=True)
