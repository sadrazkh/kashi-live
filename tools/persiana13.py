"""Reviewed main starts on dated Persiana Media Group cards."""
from datetime import date, datetime
import json
from pathlib import Path
import re

from domestic10 import TEHRAN


def expand(pages, now):
    seen = set()
    if not 1 <= len(pages) <= 120:
        raise ValueError("Invalid card count")
    for page in pages:
        day = date.fromisoformat(page["day"])
        station = page["station"]
        times = page["starts"]
        if (not re.fullmatch(r"Persiana[A-Za-z]+[.]fr", station)
                or type(page["post"]) is not int or page["post"] <= 0
                or (station, day) in seen or not 2 <= len(times) <= 96):
            raise ValueError("Unrecognized or duplicate card")
        seen.add((station, day))
        last = None
        for clock, title in sorted(times.items()):
            if not re.fullmatch(r"(?:[01][0-9]|2[0-3])[0-5][0-9]", clock):
                raise ValueError("Invalid start time")
            if title is not None and (not isinstance(title, str) or len(title) > 160 or "://" in title):
                raise ValueError("Invalid title")
            start = int(datetime(day.year, day.month, day.day,
                                 int(clock[:2]), int(clock[2:]), tzinfo=TEHRAN).timestamp())
            if last:
                then, name = last
                if name and 0 < start-then <= 10800 and now < start and then < now+72*3600:
                    yield station, then, start, name
            last = start, title


def collect(now):
    yield from expand(json.loads(Path(__file__).with_suffix(".json").read_bytes()), now)
