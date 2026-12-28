"""Review-bound transcription of Iran-e Farda's seven published weekly grids."""
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta
from hashlib import sha256
import logging
from urllib.request import build_opener

from domestic10 import read, NoRedirect, TEHRAN

PAGE = "https://iranefardalive.com/schedule"
ROOT = "https://iranefardalive.com/wp-content/uploads/2026/03/"
REVIEWED = {
    "monday": "fe0b531b206f85a89aec9da4e1ef36e854293599f304f0af9ae3e2526a108c34",
    "tuesday": "011a51bf2a3a303424eeca6caad0f450c8bed898acb03a3d2cd806f635eb5537",
    "wednesday": "f8a4bf3a9f89f5668918f11c8d27babcf8fd2c9f75b013898e1b9c9fcca2acfe",
    "thursday": "2e3d22475334519c3dd58dcbddee96ce0d99320322309f656e374c66f2aafe62",
    "friday": "5e4672d7e66c630bd205a549fe6efef6796f5438933cd7c2cee3e47426c5f956",
    "saturday": "6951a53617ad86e8141e44fb930dd38c4f855ec76c5997f23466dc314f92b66b",
    "sunday": "64e768cce429303e1b44f40a72c337a8ed05afa1435892c36a460e3279e4febb",
}

# Times are HHMM in the Tehran column. The publisher lists the first repeat
# exactly 510 minutes later. The third block has weekday-specific changes.
NEWS = "۱۸۰ ثانیه با خبر"
PAGE_ONE = "صفحه یک"
WORLD = "در چهارسوی جهان"
LEAD = "سرصفحه"
WEEK = "ایران و جهان در هفته‌ای که گذشت"
SPORT = "ورزش از نگاه ایرج ادیب‌زاده"
ME = "شما و ایران فردا"
MOVE = "کوچ ایرانیان"
SHOWS = [
    ("1855 1900 2000 2030 2055 2100 2130 2230 2235 2240 2330 0000 0030 0035 0130 0200 0225 0250",
     ["نگاه", "دکه", LEAD, "چهره", "هادی و گربه‌اش", "زنگ سلامت", NEWS,
      "شاخه‌های این درخت کهن", "ایران سازان", "یادی از هنرمندان", "آژانس خبری موکریان", "آپوزیت"]),
    ("1855 1900 2000 2030 2055 2100 2130 2230 2235 2250 2300 2330 0030 0035 0130 0230 0300",
     ["با هم در مورد آب حرف بزنیم", "گزارش‌های کوتاه", "امروز و فردای ایران", LEAD,
      "در اینسوی آنسوی دهکده جهانی", "مرغ سحر", NEWS, MOVE, "چمتا", "ایران فردا در همین نزدیکی با شما", "نام‌ها و یادها"]),
    ("1855 1900 2000 2030 2055 2100 2130 2230 2235 2240 2330 0030 0035 0115 0130 0230",
     ["نگاه", "دکه", LEAD, "یکی بود یکی نبود", "نگاه پرویز کاردان", NEWS, "چهارسو", SPORT, ME, "سوت"]),
    ("1855 1900 2000 2030 2055 2100 2130 2230 2235 2300 2330 0000 0030 0035 0100 0130 0200 0250",
     ["آپوزیت", "گزارش‌های کوتاه", "صدای جوانان ایران", "دانش نوین", "از پشت میله‌ها", "هنر معاصر",
      NEWS, "نام‌ها و یادها", "در جستجوی عدالت", "آخر هفته با ایرج جمشیدی", "پادکست سکولار دموکرات‌ها", "زیر آسمان پاریس"]),
    ("1855 1900 2000 2030 2055 2100 2130 2230 2235 2240 2310 0000 0030 0035 0130 0200 0255",
     ["نگاه", "دکه", LEAD, "ایران فردا در همین نزدیکی با شما", "هفت اقلیم", "زنگ سلامت", NEWS,
      "مرغ سحر", "امروز و فردا با حسین لاجوردی", "ویژه برنامه هفتگی", "هادی و گربه‌اش"]),
    ("1900 1925 1930 2030 2100 2130 2215 2230 2245 2330 0000 0030 0130",
     [WEEK, WORLD, "گذری و نظری", "مستند", "زیر آسمان پاریس", "چمتا", SPORT, LEAD, "چهارسو",
      "دانش نوین", "ایران مدرنیته", "بر بال سیمرغ", "فیلم سینمایی"]),
    ("1900 1925 1930 2030 2130 2230 2245 2330 0030 0130",
     [WEEK, WORLD, "سوت", "چالش", ME, LEAD, MOVE, "نگاه پرویز کاردان", "گلگشت", "فیلم سینمایی"]),
]
LAST = [
    "1155 1200 1300 1330 1355 1400 1430 1530 1535 1540 1630 1700 1730 1735 1825",
    "1155 1200 1300 1330 1355 1400 1430 1530 1535 1550 1600 1630 1730 1735 1830",
    "1155 1200 1300 1330 1355 1400 1430 1530 1535 1540 1630 1730 1735 1830",
    "1155 1200 1300 1330 1355 1400 1430 1530 1535 1600 1630 1700 1730 1735 1750 1820",
    "1155 1200 1300 1330 1355 1400 1430 1530 1535 1540 1610 1700 1730 1735 1830",
    "1200 1225 1230 1330 1400 1430 1515 1530 1545 1630 1710",
    "1200 1225 1230 1330 1430 1530 1545 1620 1720",
]


def timetable(day):
    i = day.weekday()
    clocks, names = SHOWS[i]
    if i < 5:
        names = [NEWS, "پنجره‌ای رو به خانه پدری", names[0], PAGE_ONE, names[1], WORLD, "تفسیر خبر", NEWS] + names[2:]
    base = int(day.timestamp())

    def minute(clock):
        return int(clock[:2])*60 + int(clock[2:])

    times = [minute(x) for x in clocks.split()]
    if len(times) != len(names):
        raise ValueError("inconsistent table")
    first = [(m + (1440 if m < times[0] else 0), name) for m, name in zip(times,names)]
    repeats = [(m + 510, name) for m,name in first]
    last = [minute(x)+1440 for x in LAST[i].split()]
    final_names = names[:len(last)]
    if i in (1, 5):
        final_names[-1] = names[-1]
    if i == 6:
        final_names[-2:] = names[-2:]
    rows = first + repeats + list(zip(last,final_names))
    for (a,title),(b,_) in zip(rows,rows[1:]):
        if not 0 < b-a <= 120:
            raise ValueError("inconsistent interval")
        yield "IraneFardaTV.uk", base + a*60, base + b*60, title


def verified(day, page):
    key = tuple(REVIEWED)[day.weekday()]
    url = ROOT + key + ".jpg"
    if 'src="' + url + '"' not in page:
        return False
    try:
        with build_opener(NoRedirect).open(url, timeout=7) as response:
            return response.status == 200 and sha256(response.read(400001)).hexdigest() == REVIEWED[key]
    except OSError:
        logging.warning("Iran-e Farda %s unavailable",key)
        return False


def collect(now):
    page = read(PAGE)
    today = datetime.fromtimestamp(now, TEHRAN).replace(hour=0, minute=0, second=0, microsecond=0)
    days = [today + timedelta(days=i) for i in range(-1,4)]
    with ThreadPoolExecutor(max_workers=2) as pool:
        for day, ok in zip(days,pool.map(lambda day: verified(day,page),days)):
            if ok:
                for row in timetable(day):
                    if row[2]>now and row[1]<now+72*3600:
                        yield row
