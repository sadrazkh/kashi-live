"""Build the bounded release supplement from reviewed repository files only."""
import json
import re
import sqlite3
import sys
import unicodedata
from contextlib import closing
from pathlib import Path
from urllib.parse import urlsplit

from build_catalog import DATABASE, TOOLS, accepted, normalize

PROVIDER = re.compile(r"(?:live-[a-z0-9]{1,32}\.telewebion\.ir|[a-z0-9-]{1,63}\.(?:[a-z0-9-]{1,63}\.){0,3}(?:amagi\.tv|wurl\.com|wurl\.tv)|streams2\.sofast\.tv|[a-z0-9-]{1,40}\.(?:wns|persiana)\.live)")


def valid_label(label):
    return 1 <= len(label) <= 80 and normalize(label) and all(
        unicodedata.category(c)[0] in "LMN" or c in " .+&()!,’'\u200c-" for c in label)


def encode(extra):
    seed = json.loads((TOOLS / "reviewed9.json").read_bytes())
    if not isinstance(extra, list) or len(extra) + len(seed) > 200:
        raise ValueError("Invalid channel count")
    with closing(sqlite3.connect(DATABASE.as_uri()+"?mode=ro", uri=True)) as db:
        ids = {i for i, in db.execute("SELECT id FROM channel")}
        urls = {u for u, in db.execute("SELECT url FROM stream")}
        titles = {normalize(n) for n, in db.execute("SELECT name FROM channel")}
    for row in extra:
        if set(row) != {"id", "name", "fa", "country", "cats", "lang", "url"}:
            raise ValueError("Unexpected channel fields")
        i, url = row["id"], row["url"]
        if (i in ids or url in urls or normalize(row["name"]) in titles
                or not re.fullmatch(r"[A-Za-z0-9+_-]{1,64}[.][a-z]{2}", i)
                or row["country"] != i[-2:].upper() or not all(valid_label(row[k]) for k in ("name","fa"))
                or not re.fullmatch("[a-z]{2,24}(,[a-z]{2,24}){0,3}", row["cats"])
                or row["lang"] not in "fas eng ara tur aze fra deu ita spa prd por hin urd".split()
                or not accepted(row) or len(url) > 512 or not PROVIDER.fullmatch(urlsplit(url).netloc)
                or not re.fullmatch(r"/[A-Za-z0-9_./+-]+\.m3u8", urlsplit(url).path)
                or ".." in url or "//" in url[8:]):
            raise ValueError("Invalid or duplicate release channel " + i)
        ids.add(i)
        urls.add(url)
        titles.add(normalize(row["name"]))
    data = json.dumps(seed + extra, ensure_ascii=False, separators=(",", ":")).encode()
    if len(data) > 65536:
        raise ValueError("Release exceeds client limit")
    return data


if __name__ == "__main__":
    Path(sys.argv[1]).write_bytes(encode(json.loads((TOOLS/"daily22.json").read_bytes())))
