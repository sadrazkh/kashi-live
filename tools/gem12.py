"""Audit reviewed GEM media playlists. Live sampling is opt-in."""
import argparse
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timezone
import hashlib
import json
import os
from pathlib import Path
import time
from urllib.parse import urlsplit

from build_catalog import accepted
from check_alternates10 import sample


# Only GEM station/address pairs determine the review digest.
REVIEWED = "191b6f22a6cbd6b6a45fad97f03ecc3e6485f4a12ae2c43f67a9a316f54e175d"


def select(primary, backups):
    rows = []
    ids = set()
    addresses = set()
    for group, role in [(primary, "primary"), (backups, "backup")]:
        for row in group:
            station = row["id"]
            if not station.startswith("GEM"):
                continue
            url = row["url"]
            if not accepted(row) or not url.endswith(".m3u8") or url in addresses:
                raise ValueError("Ineligible or duplicate GEM endpoint")
            if (role == "backup") != (station in ids):
                raise ValueError("Duplicate primary or unmatched backup")
            ids.add(station)
            addresses.add(url)
            rows.append(dict(id=station, url=url, role=role))
    if len(ids) != 18 or len(rows) > 65:
        raise ValueError("Unexpected GEM inventory")
    return rows


def inventory():
    def load(name):
        return json.loads(Path(__file__).with_name(name).read_bytes())

    extra = load("gem26.json") + load("gem27.json") + load("gem30.json")
    rows = select(load("reviewed9.json") + [r for r in extra if not r.get("alternate")],
                  load("alternates11.json") + [r for r in extra if r.get("alternate")])
    pairs = sorted((row["id"], row["url"]) for row in rows)
    digest = hashlib.sha256(json.dumps(pairs).encode()).hexdigest()
    if digest != REVIEWED:
        raise ValueError("Review all GEM address changes before approving digest " + digest)
    return rows


def audit(rows, fetch=sample, pause=time.sleep):
    with ThreadPoolExecutor(max_workers=4) as pool:
        first = list(pool.map(fetch, rows))
        pause(15)
        second = list(pool.map(fetch, rows))
    report = []
    for row, before, after in zip(rows, first, second):
        advanced = type(before) is int and type(after) is int and after > before
        report.append(dict(id=row["id"], role=row["role"], host=urlsplit(row["url"]).hostname,
                           first=before, second=after, advanced=advanced))
    return report


def summary(rows):
    moving = sum(row["advanced"] for row in rows)
    lines = ["### GEM manifest checks", "",
             f"{moving} of {len(rows)} reviewed playlists advanced in a 15-second sample.",
             "This check reads playlist metadata only. It cannot verify decoding or independent failover.", "",
             "| Station | Role | Host | First | Second | Progress |",
             "| --- | --- | --- | --- | --- | --- |"]
    for row in rows:
        fields = [row[k] for k in ("id", "role", "host", "first", "second")]
        lines.append("| " + " | ".join(map(str, fields)) + (" | Yes |" if row["advanced"] else " | Unconfirmed |"))
    return "\n".join(lines) + "\n\n"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check-live", action="store_true")
    args = parser.parse_args()
    rows = inventory()
    if not args.check_live:
        print(f"Reviewed {len(rows)} GEM playlist addresses offline")
        return 0
    results = audit(rows)
    print(json.dumps(dict(checked=datetime.now(timezone.utc).isoformat(), results=results)))
    if os.getenv("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"],"a",encoding="utf8") as output:
            output.write(summary(results))
    return int(any(not result["advanced"] for result in results))


if __name__ == "__main__":
    raise SystemExit(main())
