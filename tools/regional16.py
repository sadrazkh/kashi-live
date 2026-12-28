"""Publisher-only IRIB fallback from the public Sepehr XMLTV export."""
from collections import Counter, defaultdict
import gzip
import io
import logging
import re
import urllib.request
import xml.etree.ElementTree as ET

from domestic10 import NoRedirect
from static_feed import stamp

URL = "https://raw.githubusercontent.com/Samhouston010/sepehr-irib-epg/main/sepehr.xml.gz"
# Require both the exact nonempty ID and the reviewed edition label.
LABELS = {
    "IRIB1.ir": "شبکه یک",
    "IRIB2.ir": "شبکه دو",
    "IRIB3.ir": "شبکه سه",
    "IRIB4.ir": "شبکه چهار",
    "TehranTV.ir": "شبکه پنج (تهران)",
    "VarzeshTV.ir": "شبکه ورزش",
    "OfoghTV.ir": "شبکه افق",
    "AmouzeshTV.ir": "شبکه آموزش",
    "IRINN.ir": "شبکه خبر",
    "Nasim.ir": "شبکه نسیم",
    "NamayeshTV.ir": "شبکه نمایش",
    "IRIBMostanad.ir": "شبکه مستند",
    "iFilmPersian.ir": "آی‌فیلم",
    "SalamatTV.ir": "شبکه سلامت",
    "PooyaTV.ir": "شبکه پویا",
    "IRIBOmid.ir": "شبکه امید",
    "SepehrTV.ir": "شبکه سپهر",
    "IRINN2.ir": "شبکه خبر ۲",
    "IRIBUHD.ir": "شبکه فراتر (UHD)",
    "AbadanTV.ir": "شبکه آبادان",
    "AftabTV.ir": "شبکه آفتاب (مرکزی)",
    "AtrakTV.ir": "شبکه اترک (خراسان شمالی)",
    "EshraghNetwork.ir": "شبکه اشراق (زنجان)",
    "IsfahanTV.ir": "شبکه اصفهان",
    "AlborzTV.ir": "شبکه البرز",
    "IlamTV.ir": "شبکه ایلام",
    "BaranTV.ir": "شبکه باران (گیلان)",
    "JahanbinTV.ir": "شبکه جهان‌بین",
    "KhorasanRazaviTV.ir": "شبکه خراسان رضوی",
    "KhalijeFarsTV.ir": "شبکه خلیج فارس (هرمزگان)",
    "DenaTV.ir": "شبکه دنا (کهگیلویه)",
    "SabalanTV.ir": "شبکه سبلان (اردبیل)",
    "SemnanTV.ir": "شبکه سمنان",
    "SahandTV.ir": "شبکه سهند (آذربایجان شرقی)",
    "FarsTV.ir": "شبکه فارس",
    "QazvinTV.ir": "شبکه قزوین",
    "MahabadTV.ir": "شبکه مهاباد",
    "HamoonTV.ir": "شبکه هامون (سیستان)",
    "HamedanTV.ir": "شبکه همدان (سینا)",
    "KordestanTV.ir": "شبکه کردستان",
    "YazdTV.ir": "شبکه یزد (تابان)",
}
MAX_GZIP = 2 * 1024 * 1024
MAX_XML = 8 * 1024 * 1024
FILLERS = ("میان برنامه", "آگهی", "پیام بازرگانی", "آرم ", "هویت بصری",
           "وله ", "اعلام برنامه", "تیزر ", "برنامک ", "بک اکنون", "تبلیغات")


def unpack(data):
    if len(data) > MAX_GZIP:
        raise ValueError("oversized compressed input")
    with gzip.GzipFile(fileobj=io.BytesIO(data)) as src:
        raw = src.read(MAX_XML + 1)
    if len(raw) > MAX_XML or b"\0" in raw or b"<!" in raw:
        raise ValueError("unsupported XML")
    root = ET.fromstring(raw.decode("utf-8-sig"))
    if root.tag != "tv" or len(root) > 30000:
        raise ValueError("bad guide")
    return root


def rows(root, now):
    channels = root.findall("channel")
    counts = Counter(c.get("id") for c in channels)
    ids = {c.get("id") for c in channels
           if c.get("id") in LABELS and counts[c.get("id")] == 1
           and c.findtext("display-name") == LABELS[c.get("id")]}
    grids = defaultdict(dict)
    for item in root.findall("programme"):
        key = item.get("channel")
        if key not in ids:
            continue
        fields = item.get("start", ""), item.get("stop", "")
        if not all(re.fullmatch(r"[0-9]{14} [+]0000", field) for field in fields):
            continue
        start, stop = map(stamp, fields)
        if start is None or stop is None or start < now - 21600 or start > now + 72 * 3600:
            continue
        # Keep even a rejected title as a boundary. Short stings can have
        # an upstream 30-minute default duration that overlaps the next show.
        grid = grids[key]
        title = " ".join(item.findtext("title", "").split())
        grid[start] = (stop, title) if start not in grid else (start, "")
    for key, grid in grids.items():
        times = sorted(grid)
        for i, start in enumerate(times):
            stop, title = grid[start]
            if not 0 < stop - start <= 21600:
                continue
            if i + 1 < len(times):
                stop = min(stop, times[i+1])
            if (stop <= now or stop - start < 60 or not re.search("[آ-یA-Za-z]", title)
                    or not any(c.isalpha() for c in title) or len(title) > 160
                    or title.startswith(FILLERS) or title == LABELS[key]
                    or title in {"پخش زنده", "نامشخص", "بدون عنوان", "اعلام نشده"}):
                continue
            yield key, start, stop, title


def collect(now):
    try:
        with urllib.request.build_opener(NoRedirect).open(URL, timeout=10) as response:
            if response.status != 200:
                return
            root = unpack(response.read(MAX_GZIP + 1))
        yield from rows(root, now)
    except Exception as error:
        logging.warning("Regional schedule unavailable (%s)", type(error).__name__)
