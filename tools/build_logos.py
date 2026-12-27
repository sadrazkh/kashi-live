"""Build the optional local PNG locator index. No image is fetched or packaged."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import sqlite3

ASSETS = Path(__file__).resolve().parents[1] / "app/src/main/assets"
DIGEST = "80f00cf928b977a89374313a225c139f01cb1fc178ff08c8dedcd4f93ed9f686"
HOSTS = {
    "i": ("https://i.imgur.com/", r"[a-zA-Z0-9]{7}"),
    "j": ("https://jiotvimages.cdn.jio.com/dare_images/images/", r"[A-Za-z0-9_-]{1,96}"),
    "w": ("https://upload.wikimedia.org/wikipedia/", r"[a-zA-Z0-9_.,()/-]{1,220}"),
}


def locator(url):
    for key, (prefix, expression) in HOSTS.items():
        if url.startswith(prefix) and url.endswith(".png"):
            path = url[len(prefix):-4]
            if re.fullmatch(expression, path) and ".." not in path and "//" not in path:
                return key + path
    return None


def build(source):
    raw = source.read_bytes()
    if hashlib.sha256(raw).hexdigest() != DIGEST:
        raise SystemExit("Unexpected export digest. Review the new snapshot before updating DIGEST.")
    with sqlite3.connect((ASSETS / "catalog.db").as_uri() + "?mode=ro", uri=True) as db:
        ids = {row[0] for row in db.execute("SELECT id FROM channel")}
    by_id = {}
    for row in json.loads(raw):
        channel = row.get("channel")
        if channel not in ids or not row.get("in_use") or row.get("format") != "PNG":
            continue
        ref = locator(row["url"])
        if not ref or "white" in row.get("tags", []):
            continue
        edge = max(row.get("width") or 0, row.get("height") or 0)
        if edge > 2048:
            continue
        rank = (bool(row.get("feed")), ref[0] != "i", abs(edge - 160), ref)
        if channel not in by_id or rank < by_id[channel]:
            by_id[channel] = rank
    index = "".join(f"{key}\t{by_id[key][-1]}\n" for key in sorted(by_id)).encode("ascii")
    if len(by_id) < 4000 or len(index) > 384 * 1024:
        raise SystemExit("Unexpected index size")
    (ASSETS / "logos.tsv").write_bytes(index)
    print(f"{len(by_id)} channel references, {len(index)} bytes")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="iptv-org logos.json")
    build(parser.parse_args().source)
