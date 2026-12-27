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
    "p": ("https://images.pluto.tv/channels/", r"[a-f0-9]{24}/[a-zA-Z0-9_-]{1,96}"),
    "b": ("https://i.ibb.co/", r"[a-zA-Z0-9]{6,12}/[a-zA-Z0-9_-]{1,96}"),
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


def build(source, out, fresh):
    raw = source.read_bytes()
    if not fresh and hashlib.sha256(raw).hexdigest() != DIGEST:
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
        rank = (bool(row.get("feed")), "pjwbi".index(ref[0]), abs(edge - 160), ref)
        by_id.setdefault(channel, set()).add(rank)
    lines = []
    for key, entries in sorted(by_id.items()):
        refs = {}
        for *_, ref in sorted(entries):
            refs.setdefault(ref[0], ref)
        lines.append("\t".join([key] + list(refs.values())[:3]))
    index = ("\n".join(lines) + "\n").encode("ascii")
    if len(by_id) < 4000 or len(index) > 384 * 1024:
        raise SystemExit("Unexpected index size")
    out.write_bytes(index)
    print(f"{len(by_id)} channel references, {len(index)} bytes")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path, help="iptv-org logos.json")
    parser.add_argument("--out", type=Path, default=ASSETS / "logos.tsv")
    parser.add_argument("--fresh", action="store_true")
    build(**vars(parser.parse_args()))
