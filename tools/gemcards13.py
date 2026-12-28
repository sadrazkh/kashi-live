"""Build a review report for the publishing workflow. OCR never supplies schedule rows."""
import argparse
from datetime import datetime, timezone
from hashlib import sha256
from html.parser import HTMLParser
import json
from pathlib import Path
import re
import subprocess
from urllib.request import build_opener

from domestic10 import NoRedirect, read

PAGES = {"gemtvhub": "https://t.me/s/gemtvhub", "Persianatv": "https://t.me/s/Persianatv"}


class Albums(HTMLParser):
    def __init__(self, channel):
        super().__init__()
        self.channel = channel
        self.photos = {}

    def handle_starttag(self, tag, attrs):
        fields = dict(attrs)
        classes = fields.get("class", "").split()
        target = "grouped_media_wrap" if self.channel == "gemtvhub" else "tgme_widget_message_photo_wrap"
        if tag != "a" or target not in classes:
            return
        item = re.fullmatch(r"https://t\.me/"+self.channel+r"/([0-9]{1,10})(?:\?single)?",
                            fields.get("href", ""), re.I)
        image = re.search(r"url\('(https://cdn[0-9]{1,3}\.telesco\.pe/file/[A-Za-z0-9_=-]{20,1024}\.jpg)'\)",
                          fields.get("style", ""))
        if item and image and len(self.photos) < 24:
            self.photos[int(item[1])] = image[1]


def inspect(url, ocr):
    with build_opener(NoRedirect).open(url, timeout=8) as res:
        image = res.read(1000001)
        if res.status != 200 or len(image) > 1000000 or not image.startswith(b"\xff\xd8\xff"):
            raise ValueError("Expected a small JPEG")
    result = dict(sha256=sha256(image).hexdigest())
    if ocr:
        raw = subprocess.run(["tesseract", "stdin", "stdout", "-l", "fas+eng", "--psm", "11"],
                             input=image, timeout=20, check=True, capture_output=True)
        result["unverified_text"] = raw.stdout.decode("utf8", errors="replace")[:3000]
    return result


def report(page, ocr=False, check=inspect, channel="gemtvhub"):
    if channel not in PAGES:
        raise ValueError("Unreviewed channel")
    parser = Albums(channel)
    if channel == "Persianatv":
        for post in re.split(r'data-post="Persianatv/[0-9]+"', page, flags=re.I)[1:]:
            if "جدول پخش شبکه" in post:
                parser.feed(post)
    else:
        parser.feed(page)
    cards = []
    for ident, url in parser.photos.items():
        card = dict(post="https://t.me/"+channel+"/"+str(ident))
        try:
            card.update(check(url, ocr))
        except Exception as error:
            card["error"] = type(error).__name__
        cards.append(card)
    return dict(checked=datetime.now(timezone.utc).isoformat(), review_required=True, cards=cards)


if __name__ == "__main__":
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument("--ocr", action="store_true")
    args.add_argument("--out", type=Path, required=True)
    args.add_argument("--channel", choices=list(PAGES), default="gemtvhub")
    options = args.parse_args()
    page = read(PAGES[options.channel])
    if options.channel == "Persianatv":
        before = re.search(r'data-post="Persianatv/([0-9]{1,10})"', page, re.I)
        if before:
            page += read(PAGES[options.channel]+"?before="+before[1])
    result = report(page, options.ocr, channel=options.channel)
    options.out.write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding="utf8")
    print(len(result["cards"]), "album items to review")
