"""Measure the same clock across the old and outgoing snapshots."""
import argparse
from collections import Counter
from datetime import datetime, timezone
import gzip
from pathlib import Path
import xml.etree.ElementTree as ET

from persian_feed import stamp, stations, utc, MAX_BYTES


def audit(payload, now, catalog):
    if len(payload) > MAX_BYTES:
        raise ValueError("Oversized bundle")
    rows = ET.fromstring(gzip.decompress(payload))
    current, later, horizon = set(), set(), set()
    counts = Counter()
    for item in rows:
        key = item.get("channel")
        start, stop = stamp(item.get("start")), stamp(item.get("stop"))
        if key not in catalog or stop <= now or start >= now+72*3600 or stop <= start:
            continue
        counts[key] += 1
        (current if start <= now else later).add(key)
        if start < now+86400:
            horizon.add(key)
    return counts, current, later, horizon


def compare(new, old, now):
    catalog = stations()
    counts, current, later, horizon = audit(new, now, catalog)
    before = audit(old, now, catalog)[0]
    print("### Persian guide at", utc(now))
    print()
    print("| Listings | 72h stations | 24h stations | Current | Current and later | Gzip bytes |")
    print("| ---: | ---: | ---: | ---: | ---: | ---: |")
    print(f"| {sum(counts.values())} | {len(counts)} | {len(horizon)} | {len(current)} | {len(current & later)} | {len(new)} |")
    for title, ids in [("Gained", counts.keys()-before.keys()), ("Lost", before.keys()-counts.keys())]:
        print()
        print(title, ", ".join(sorted(ids)) or "none")
    if before.keys()-counts.keys():
        raise ValueError("Still-valid station missing from output")


if __name__ == "__main__":
    args = argparse.ArgumentParser(description=__doc__)
    args.add_argument("output", type=Path)
    args.add_argument("--previous", type=Path, required=True)
    opts = args.parse_args()
    compare(opts.output.read_bytes(), opts.previous.read_bytes(), int(datetime.now(timezone.utc).timestamp()))
