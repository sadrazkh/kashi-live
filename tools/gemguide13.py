"""Expand reviewed, date-limited Tehran starts from the public GEM Group cards."""
from datetime import date, datetime, timedelta
import json
from pathlib import Path
import re

from domestic10 import TEHRAN
from gem12 import inventory


def reviewed(grid):
    ids = {entry["id"] for entry in inventory()}
    if (grid["timezone"] != "Asia/Tehran" or not grid["stations"]
            or not re.fullmatch(r"https://t.me/gemtvhub/[0-9]+", grid["source"])
            or not 1 <= len(grid["cards"]) <= 32
            or not all(type(n) is int and n > 0 for n in grid["cards"])):
        raise ValueError("Missing review provenance")
    for station, ranges in grid["stations"].items():
        if station not in ids or not 1 <= len(ranges) <= 14:
            raise ValueError("Unknown GEM station or too many ranges")
        previous = date.min
        for span in ranges:
            first = date.fromisoformat(span["first"])
            last = date.fromisoformat(span["through"])
            fields = span["starts"]
            if first <= previous or not 0 <= (last-first).days < 7 or not 1 <= len(fields) <= 96:
                raise ValueError("Overlapping or oversized date range")
            previous = last
            for day in range((last-first).days+1):
                local = first+timedelta(days=day)
                for clock, title in sorted(fields.items()):
                    if not re.fullmatch(r"(?:[01][0-9]|2[0-3])[0-5][0-9]", clock):
                        raise ValueError("Invalid clock")
                    if title is not None and (not isinstance(title, str) or not title.strip()
                                              or len(title) > 120 or "://" in title):
                        raise ValueError("Invalid programme")
                    start = datetime(local.year, local.month, local.day,
                                     int(clock[:2]), int(clock[2:]), tzinfo=TEHRAN)
                    yield station, int(start.timestamp()), title


def collect(now):
    yield from expand(now, json.loads(Path(__file__).with_name("gem13.json").read_bytes()))


def expand(now, grid):
    previous = {}
    for station, start, title in reviewed(grid):
        if station in previous:
            then, name = previous[station]
            # A known start with no usable title still bounds the preceding programme.
            if name and 0 < start-then <= 3600 and start > now and then < now+72*3600:
                yield station, then, start, name
        previous[station] = start, title
