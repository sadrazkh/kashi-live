"""Compare fresh station IDs and delivered IDs in UTC four-hour windows."""
import argparse
import json
from pathlib import Path
import time
from coverage14 import audit, stations, utc

WINDOW = 4*3600
SLOTS = 42


def sample(data, now, allowed):
    rows, current, upcoming, day = audit(data, now, allowed)
    return dict(day=sorted(day), stations=len(rows), current=len(current),
                paired=len(current & upcoming), listings=sum(rows.values()))


def append(previous, fresh, published, now, allowed):
    index = now//WINDOW
    record = dict(at=now, automatic=sample(fresh, now, allowed), delivered=sample(published, now, allowed))
    # A repeated check within the same slot cannot erase an earlier coverage miss.
    by_slot = {r["at"]//WINDOW:r for r in previous if 0 <= index-r["at"]//WINDOW < SLOTS}
    same = by_slot.get(index, record)
    record["minimum"] = min(same.get("minimum", len(record["automatic"]["day"])), len(record["automatic"]["day"]))
    by_slot[index] = record
    return [by_slot[k] for k in sorted(by_slot)]


def sustained(history):
    return (len(history) == SLOTS and all(row["minimum"] >= 81 for row in history)
            and len({row["at"]//WINDOW for row in history}) == SLOTS
            and history[-1]["at"]//WINDOW-history[0]["at"]//WINDOW == SLOTS-1)


def changes(previous, current):
    before = set(previous[-1]["automatic"]["day"]) if previous else set()
    after = set(current["automatic"]["day"])
    missing = sorted(before-after)
    gained = sorted(after-before) if previous else []
    return missing, gained, max(0,81-len(after))


def report(history, previous=None):
    latest = history[-1]
    print("### Automatic guide coverage at", utc(latest["at"]))
    print()
    print("| Source | Stations in 24h | Current | Current and later | Listings in 72h |")
    print("| --- | ---: | ---: | ---: | ---: |")
    for key in ("automatic","delivered"):
        row = latest[key]
        print(f"| {key} | {len(row['day'])} | {row['current']} | {row['paired']} | {row['listings']} |")
    print()
    lost, added, gap = changes(previous or [], latest)
    print("Additional distinct automatic stations needed for 81", gap)
    if lost:
        print("Lost since the previous publication", ", ".join(lost))
    if added:
        print("Added since the previous publication", ", ".join(added))
    print()
    print("UTC four-hour intervals recorded", len(history), "of", SLOTS)
    print()
    print("Sustained 81-station goal", "passed" if sustained(history) else "not established")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("fresh", type=Path)
    parser.add_argument("published", type=Path)
    parser.add_argument("previous", type=Path)
    parser.add_argument("out", type=Path)
    args = parser.parse_args()
    old = json.loads(args.previous.read_bytes()) if args.previous.is_file() else []
    history = append(old, args.fresh.read_bytes(), args.published.read_bytes(), int(time.time()), stations())
    raw = json.dumps(history, separators=(",",":")).encode("ascii")
    if len(raw) > 1000000:
        raise ValueError("History exceeded limit")
    args.out.write_bytes(raw)
    report(history, old)
