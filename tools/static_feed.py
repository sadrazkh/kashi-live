"""Build Kashi Live static data in a new directory. Network access requires --fetch."""
import argparse
import contextlib
from datetime import datetime, timezone
import gzip
import hashlib
import io
import json
import os
from pathlib import Path
import re
import sqlite3
import subprocess
import sys
import tempfile
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET

import build_catalog
import build_logos

ASSETS = build_logos.ASSETS
XML_MAX = 16 * 1024 * 1024


def ensure(ok, message):
    if not ok:
        raise ValueError(message)


def packed(raw):
    output = io.BytesIO()
    with gzip.GzipFile(fileobj=output, mode="wb", mtime=0, compresslevel=9) as f:
        f.write(raw)
    return output.getvalue()


def stamp(text):
    match = re.fullmatch(r"([0-9]{12}(?:[0-9]{2})?)\s*(Z|UTC|GMT|[+-][0-9]{2}:?[0-9]{2})?", text.strip())
    if not match:
        return None
    digits, offset = match.groups()
    if offset in (None, "Z", "UTC", "GMT"):
        offset = "+0000"
    try:
        return int(datetime.strptime(digits.ljust(14, "0") + offset, "%Y%m%d%H%M%S%z").timestamp())
    except ValueError:
        return None


def utc(ts):
    return datetime.fromtimestamp(ts, timezone.utc).strftime("%Y%m%d%H%M%S +0000")


def trim(xml, ids, now, hours=48):
    """Keep current and upcoming titles with exact station IDs. Discard all other XML data."""
    ensure(len(xml) <= XML_MAX, "Encoded XMLTV exceeds limit")
    if xml.startswith(b"\x1f\x8b"):
        with gzip.GzipFile(fileobj=io.BytesIO(xml)) as f:
            xml = f.read(XML_MAX + 1)
    ensure(len(xml) <= XML_MAX, "Decoded XMLTV exceeds limit")
    xml = xml.decode("utf-8-sig").replace('<!DOCTYPE tv SYSTEM "xmltv.dtd">', "")
    ensure("<!DOCTYPE" not in xml and "<!ENTITY" not in xml and "\0" not in xml, "Unsupported XML declaration")
    root = ET.fromstring(xml)
    ensure(root.tag == "tv", "Expected XMLTV")
    out = ET.Element("tv")
    seen = set()
    for show in root.iterfind("programme"):
        channel = show.get("channel")
        if channel not in ids:
            continue
        start, stop = stamp(show.get("start", "")), stamp(show.get("stop", ""))
        if start is None or stop is None or not (now < stop and start < now + hours * 3600
                                                and 0 < stop - start <= 86400):
            continue
        titles = [t for t in show.iterfind("title") if (t.text or "").strip()]
        if not titles or (channel, start) in seen:
            continue
        seen.add((channel, start))
        target = ET.SubElement(out, "programme", channel=channel, start=utc(start), stop=utc(stop))
        title = min(titles, key=lambda t: t.get("lang", "").split("-")[0] != "fa")
        ET.SubElement(target, "title").text = title.text.strip()[:160]
    ensure(0 < len(out) <= 50000, "No fresh mapped shows or too many entries")
    return ET.tostring(out, encoding="utf-8", xml_declaration=True)


def combine(payloads, ids, now, hours=48):
    """Give earlier sources priority, with no overlapping events from lower ranked feeds."""
    import bisect
    merged = ET.Element("tv")
    intervals = {}
    for data in payloads:
        try:
            tree = ET.fromstring(trim(data, ids, now, hours))
        except (ValueError, ET.ParseError, EOFError, OSError):
            continue
        for item in sorted(tree, key=lambda row: row.get("start")):
            channel = item.get("channel")
            start, stop = item.get("start"), item.get("stop")
            times = intervals.setdefault(channel, [])
            pos = bisect.bisect_left(times, (start,))
            if (pos and times[pos-1][1] > start) or (pos < len(times) and times[pos][0] < stop):
                continue
            times.insert(pos, (start, stop))
            merged.append(item)
            ensure(len(merged) <= 50000, "Too many merged shows")
    ensure(len(merged), "No usable schedules")
    raw = ET.tostring(merged, encoding="utf-8", xml_declaration=True)
    ensure(len(raw) <= XML_MAX, "Merged schedule exceeds Android limit")
    return raw


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def fetch(url, max_size):
    parts = urllib.parse.urlsplit(url)
    ensure(parts.scheme == "https" and parts.hostname and not parts.username and
           parts.port in (None, 443) and not parts.query and not parts.fragment, "Expected public HTTPS URL")
    with urllib.request.build_opener(NoRedirect).open(url, timeout=30) as res:
        data = res.read(max_size + 1)
    ensure(0 < len(data) <= max_size, "Bad response size")
    return data


def sources(folder, temp, online):
    if online:
        folder = temp / "metadata"
        folder.mkdir()
        for name in (*build_catalog.FILES, "logos"):
            filename = name + ".json"
            (folder / filename).write_bytes(fetch(build_catalog.BASE + filename, 64 * 1024 * 1024))
    if not folder:
        return ASSETS / "catalog.db", ASSETS / "logos.tsv"
    dbpath = temp / "catalog.db"
    data, hashes = build_catalog.load(folder, False)
    with contextlib.closing(sqlite3.connect(dbpath)) as db:
        build_catalog.populate(db, data, hashes)
    index = temp / "logos.tsv"
    # The logo tool reads the catalog next to its assets. Use only this candidate's IDs.
    # Isolate the tool's global asset root and SQLite connection lifetime on Windows.
    subprocess.run([sys.executable, "-B", "-c",
                    "import sys,pathlib,build_logos as b; b.ASSETS=pathlib.Path(sys.argv[1]); "
                    "b.build(pathlib.Path(sys.argv[2]),b.ASSETS/'logos.tsv',fresh=True)",
                    str(temp.resolve()), str((folder / "logos.json").resolve())],
                   cwd=Path(__file__).resolve().parent, check=True)
    return dbpath, index


def build(dest, now, metadata=None, guides=None, online=False):
    if dest.exists():
        raise FileExistsError("Choose a new output path. Existing snapshots are immutable.")
    dest.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=dest.parent) as tmp:
        site = Path(tmp) / "site"
        site.mkdir()
        manifest = {"schema": 1, "generated_at": now}

        def emit(path, raw, limit):
            data = packed(raw)
            ensure(len(data) <= limit, f"Compressed {path} exceeds client limit")
            file = site / path
            file.parent.mkdir(exist_ok=True)
            file.write_bytes(data)
            manifest[path] = hashlib.sha256(data).hexdigest()

        catalog, index = sources(metadata, Path(tmp), online)
        with contextlib.closing(sqlite3.connect(catalog.resolve().as_uri() + "?mode=ro", uri=True)) as db:
            ensure(db.execute("PRAGMA quick_check").fetchone() == ("ok",), "Bad catalog")
            ids = {row[0] for row in db.execute("SELECT id FROM channel")}
            ensure(4800 <= len(ids) <= 25000, "Channel count out of range")
            bad = db.execute("""SELECT 1 FROM channel WHERE length(id) NOT BETWEEN 1 AND 160
                               OR id LIKE 'm3u:%' OR length(name) NOT BETWEEN 1 AND 256
                               OR length(fa)>256 OR length(country)>3 OR length(langs)>512
                               OR length(cats)>512 OR id NOT IN (SELECT id FROM stream)
                               OR id NOT IN (SELECT id FROM term) LIMIT 1""").fetchone()
            ensure(not bad, "Catalog does not meet Android row requirements")
        ensure(catalog.stat().st_size <= 6000000, "Catalog too large")
        emit("channels.db.gz", catalog.read_bytes(), 2000000)
        logos = index.read_text(encoding="ascii").splitlines()
        keys = [line.split("\t")[0] for line in logos]
        ensure(4000 <= len(keys) <= 12000 and keys == sorted(set(keys)) and set(keys) <= ids,
               "Invalid logo IDs")
        for line in logos:
            fields = line.split("\t")
            ensure(len(line) <= 850 and 2 <= len(fields) <= 4, "Invalid logo row")
            for ref in fields[1:]:
                host = build_logos.HOSTS.get(ref[:1])
                ensure(host and build_logos.locator(host[0] + ref[1:] + ".png") == ref, "Invalid logo reference")
        raw = ("\n".join(logos) + "\n").encode("ascii")
        ensure(len(raw) <= 384 * 1024, "Logo index too large")
        emit("logos.tsv.gz", raw, 400000)

        if online:
            regions = json.loads(os.environ["KASHI_GUIDES"])
            ensure(isinstance(regions, dict) and regions, "Configure at least one authorized XMLTV feed")
        else:
            regions = {}
            if guides is not None:
                for path in guides.iterdir():
                    if path.name.endswith((".xml", ".xml.gz")):
                        region = path.name.split(".")[0]
                        ensure(region not in regions, "Duplicate regional file")
                        regions[region] = path
                ensure(regions, "Empty guide input directory")
        for region, source in regions.items():
            ensure(re.fullmatch("[a-z]{2}", region) and region != "ir", "Use fa for IR and lowercase ISO2 elsewhere")
            feeds = source if isinstance(source, list) else [source]
            ensure(1 <= len(feeds) <= 6, "Expected one to six schedules per region")

            def payloads():
                for item in feeds:
                    if online:
                        ensure(isinstance(item, str), "Expected a schedule URL")
                        try:
                            yield fetch(item, XML_MAX)
                        except OSError:
                            print(f"Unavailable schedule in {region}", file=sys.stderr)
                    else:
                        yield item.read_bytes()
            emit(f"epg/{region}.xml.gz", combine(payloads(), ids, now), 4 * 1024 * 1024)
        data = json.dumps(manifest, sort_keys=True, indent=2) + "\n"
        ensure(len(data) <= 16384, "Manifest exceeds limit")
        (site / "manifest.json").write_text(data, encoding="ascii", newline="\n")
        site.rename(dest)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--metadata", type=Path)
    parser.add_argument("--guides", type=Path)
    parser.add_argument("--at", type=int, help="Override UTC epoch seconds for offline tests")
    parser.add_argument("--fetch", action="store_true")
    args = parser.parse_args()
    if args.fetch and any(x is not None for x in (args.metadata, args.guides, args.at)):
        parser.error("Do not mix online and offline options")
    build(args.out, args.at if args.at is not None else int(datetime.now(timezone.utc).timestamp()),
          args.metadata, args.guides, args.fetch)
