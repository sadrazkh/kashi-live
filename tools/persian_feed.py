"""Collect dated schedule facts into the small Persian XMLTV delivery file."""
import argparse
from concurrent.futures import ThreadPoolExecutor
from contextlib import closing
from datetime import datetime, timezone
from pathlib import Path
import re
import sqlite3
import xml.etree.ElementTree as ET

import domestic10
import domestic20
import extra11
import foreign11
import farda12
import provinces13
import regional16
import provincial19
import satellite16
import gemguide13
import persiana13
import cards14
import gemauto14
import world14
import broadcast11
import satellite10
from static_feed import ASSETS, combine, ensure, packed, stamp, utc

MAX_BYTES = 500_000
BAD = re.compile(r"[\x00-\x1f\x7f\u202a-\u202e\u2066-\u2069]")
EMPTY = {"live", "no information", "no program", "unknown", "tba", "tbd", "no data", "پخش زنده", "نامشخص"}


def stations():
    with closing(sqlite3.connect((ASSETS / "catalog.db").as_uri() + "?mode=ro", uri=True)) as db:
        return {key: {name.strip().casefold(), fa.strip().casefold()}
                for key, name, fa in db.execute(
                    "SELECT id,name,fa FROM channel WHERE instr(','||langs||',', ',fas,')>0")}


def encode(rows, allowed, now):
    shows = ET.Element("tv")
    for n, (channel, start, stop, title) in enumerate(rows):
        ensure(n < 20000, "Excessive schedule rows")
        if (channel not in allowed or type(start) is not int or type(stop) is not int or
                not isinstance(title, str) or stop <= now or start >= now + 72 * 3600
                or not 0 < stop - start <= 6 * 3600):
            continue
        title = " ".join(BAD.sub(" ", title).split())[:160]
        if (not any(c.isalpha() for c in title) or title.casefold() in EMPTY
                or title.casefold() in allowed[channel]):
            continue
        node = ET.SubElement(shows, "programme", channel=channel, start=utc(start), stop=utc(stop))
        ET.SubElement(node, "title").text = title
    return ET.tostring(shows, encoding="utf-8")


def build(providers, now, previous=None, *, automatic=None):
    allowed = stations()

    gem_direct = b"<tv/>"

    def collect(provider):
        nonlocal gem_direct
        try:
            if provider is gemauto14:
                one_off = set()
                items = list(provider.collect(now, delivery_only=one_off))
                payload = encode(items, allowed, now)
                gem_direct = encode((r for r in items if r not in one_off), allowed, now)
            else:
                payload=encode(provider.collect(now), allowed, now)
            rows=ET.fromstring(payload)
            print(provider.__name__, len(rows), "listings on", len({s.get("channel") for s in rows}), "stations")
            if not len(rows):
                print(f"::notice title=Empty provider {provider.__name__}::No usable listings. Check freshness and source layout.")
            return payload
        except Exception as error:
            print(f"::warning title=Guide provider {provider.__name__}::{type(error).__name__}")
            return b"<tv/>"

    with ThreadPoolExecutor(max_workers=2) as pool:
        payloads = list(pool.map(collect, providers))
    if automatic is not None:
        # Same responses and clock as production. No prior snapshot or manually dated cards.
        live = []
        for provider, payload in zip(providers, payloads):
            if provider is gemguide13 or provider is persiana13:
                continue
            live.append(gem_direct if provider is gemauto14 else payload)
        try:
            direct = combine(live, allowed, now, hours=72)
        except ValueError:
            direct = b"<tv/>"
        automatic.write_bytes(packed(direct))
    # Do not refresh stale files by copying them forward after a complete outage.
    fresh = combine(payloads, allowed, now, hours=72)
    if previous and len(previous) <= MAX_BYTES:
        fresh = combine([fresh, previous], allowed, now, hours=72)
    tree = ET.fromstring(fresh)
    current = set()
    upcoming = set()
    for show in tree:
        (current if stamp(show.get("start")) <= now else upcoming).add(show.get("channel"))
    data = packed(fresh)
    ensure(len(data) <= MAX_BYTES, "Bundle exceeds client budget")
    print(f"{utc(now)}: {len(tree)} listings, {len(current | upcoming)} stations, "
          f"{len(current)} current, {len(current & upcoming)} current and next, {len(data)} bytes")
    return data


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--previous", type=Path)
    parser.add_argument("--automatic", type=Path)
    args = parser.parse_args()
    old = args.previous.read_bytes() if args.previous and args.previous.is_file() else None
    now = int(datetime.now(timezone.utc).timestamp())
    content = build([domestic10, domestic20, satellite10, extra11, foreign11, broadcast11, farda12, provinces13, gemguide13, persiana13, world14, cards14, gemauto14, regional16, satellite16, provincial19], now, old, automatic=args.automatic)
    from documentaries24 import extend
    try:
        content = extend(content, old, now)
    except Exception as exc:
        print("Documentary supplement unavailable", type(exc).__name__)
    args.out.parent.mkdir(parents=True, exist_ok=True)
    temp = args.out.with_suffix(".tmp")
    temp.write_bytes(content)
    temp.replace(args.out)
