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


def encode(extra, packs=False):
    seed = json.loads((TOOLS / "reviewed9.json").read_bytes())
    if not isinstance(extra, list) or len(extra) + len(seed) > 200:
        raise ValueError("Invalid channel count")
    with closing(sqlite3.connect(DATABASE.as_uri()+"?mode=ro", uri=True)) as db:
        ids = {i for i, in db.execute("SELECT id FROM channel")}
        urls = {u for u, in db.execute("SELECT url FROM stream")}
        titles = {normalize(n) for n, in db.execute("SELECT name FROM channel")}
    approved = (DATABASE.parent / "pack-hosts.txt").read_text().splitlines() if packs else []
    for row in extra:
        if set(row) != {"id", "name", "fa", "country", "cats", "lang", "url"}:
            raise ValueError("Unexpected channel fields")
        i, url = row["id"], row["url"]
        if (i in ids or url in urls or normalize(row["name"]) in titles
                or not re.fullmatch(r"[A-Za-z0-9+_-]{1,64}[.][a-z]{2}", i)
                or row["country"] != i[-2:].upper() or not all(valid_label(row[k]) for k in ("name","fa"))
                or not re.fullmatch("[a-z]{2,24}(,[a-z]{2,24}){0,3}", row["cats"])
                or row["lang"] not in "fas eng ara tur aze fra deu ita spa prd por hin urd tgk ind fin kor kur".split()
                or not accepted(row) or len(url) > 512 or (not PROVIDER.fullmatch(urlsplit(url).netloc) and urlsplit(url).netloc not in approved)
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


def link_delta():
    # Publish approved alternate URLs only. Readers keep their primary feed and language.
    rows = json.loads((TOOLS/"alternates11.json").read_bytes())
    for name in ("gem27", "farsi27", "gem30"):
        for r in json.loads((TOOLS/(name+".json")).read_bytes()):
            if not r.get("alternate") or r["lang"] != "fas" or not re.fullmatch(
                    r"https://cp1[23]\.adabmedia\.com/hls/[A-Za-z0-9_-]{1,36}/stream\.m3u8", r["url"]):
                raise ValueError("Invalid mirror")
            rows.append(dict(id=r["id"],url=r["url"]))
    if len(rows)>160 or len({row["url"] for row in rows})!=len(rows):
        raise ValueError("Oversized or duplicate path supplement")
    with closing(sqlite3.connect(DATABASE.as_uri()+"?mode=ro", uri=True)) as db:
        for row in rows:
            if (not accepted(row) or not re.fullmatch(r"[A-Za-z0-9+_-]{1,64}[.](?:[a-z]{2}|live)",row["id"])
                    or not db.execute("SELECT 1 FROM stream WHERE id=? AND lang='fas'",(row["id"],)).fetchone()):
                raise ValueError("Unknown or invalid Persian feed")
    data = json.dumps(rows,separators=(",",":")).encode()
    if len(data)>32768:
        raise ValueError("Path supplement exceeds client limit")
    return data


if __name__ == "__main__":
    Path(sys.argv[1]).write_bytes(encode(json.loads((TOOLS/"daily22.json").read_bytes())))

    import hashlib
    folder = Path(sys.argv[1]).parent
    (folder/"links.json").write_bytes(link_delta())
    packs = json.loads((TOOLS / "packs23.json").read_bytes())
    encode(json.loads((TOOLS / "daily22.json").read_bytes()) + sum(packs.values(), []), packs=True)
    edition = dict(version=1, base=json.loads(Path(sys.argv[1]).read_bytes()), packs={})
    for key, rows in packs.items():
        if key not in ("europe", "america", "world", "caucasus") or not rows:
            raise ValueError("Invalid pack")
        payload = json.dumps(rows, ensure_ascii=False, separators=(",", ":")).encode()
        (folder / (key+".json")).write_bytes(payload)
        edition["packs"][key] = hashlib.sha256(payload).hexdigest()
    (folder / "edition.json").write_bytes(json.dumps(edition, ensure_ascii=False).encode())
