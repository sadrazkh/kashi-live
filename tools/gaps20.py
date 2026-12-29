"""Export one row per Persian directory station at the publisher's observation time."""
import argparse
import csv
import json
from pathlib import Path

from coverage14 import audit, stations, utc


def rows(history, fresh, published, catalog):
    at = history[-1]["at"]
    direct, live, future, day = audit(fresh, at, catalog)
    delivered, current, later, available = audit(published, at, catalog)
    if sorted(day) != history[-1]["automatic"]["day"] or sorted(available) != history[-1]["delivered"]["day"]:
        raise ValueError("Snapshots do not match the recorded observation")
    for key in sorted(catalog):
        slots = [r["at"] for r in history if key in r["automatic"]["day"]]
        if key in day:
            status = "automatic"
        elif key in available:
            status = "delivered_only"
        elif key in direct or key in delivered:
            status = "later_only"
        elif slots:
            status = "recently_missing"
        else:
            status = "no_observation"
        yield dict(utc=utc(at), station_id=key, status=status,
                   automatic_24h=int(key in day), delivered_24h=int(key in available),
                   automatic_now=int(key in live), automatic_later_72h=int(key in future),
                   delivered_now=int(key in current), delivered_later_72h=int(key in later),
                   automatic_listings=direct[key], delivered_listings=delivered[key],
                   observed_slots=len(slots), sampled_slots=len(history),
                   last_automatic_utc=utc(slots[-1]) if slots else "")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for name in ("fresh", "published", "history", "out"):
        parser.add_argument(name, type=Path)
    args = parser.parse_args()
    history = json.loads(args.history.read_bytes())
    report = list(rows(history, args.fresh.read_bytes(), args.published.read_bytes(), stations()))
    with args.out.open("w", encoding="utf8", newline="") as output:
        writer = csv.DictWriter(output, fieldnames=list(report[0]))
        writer.writeheader()
        writer.writerows(report)
    print("### Persian station gaps")
    print()
    for status in ("automatic", "delivered_only", "later_only", "recently_missing", "no_observation"):
        matches = [r["station_id"] for r in report if r["status"] == status]
        print("-", status, len(matches), " ".join(matches) if 0 < len(matches) <= 24 else "")
