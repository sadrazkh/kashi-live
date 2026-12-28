"""Resolve Shabakeh 7's public weekly grid in Tehran time."""
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta
import json
import logging
import re

from domestic10 import TEHRAN, read


def clock(value):
    if not isinstance(value, str) or not re.fullmatch(r"(?:[01][0-9]|2[0-3]):[0-5][0-9]", value):
        raise ValueError("bad time")
    return int(value[:2]) * 3600 + int(value[3:]) * 60


def grid(midnight):
    weekday = (midnight.weekday() + 2) % 7  # Saturday is 0
    try:
        rows = json.loads(read(f"https://shabakeh7.com/api/schedule?day={weekday}"))
        if not isinstance(rows, list) or len(rows) > 144:
            return []
        base = int(midnight.timestamp())
        result = []
        for row in rows:
            if type(row.get("dayOfWeek")) is not int or row["dayOfWeek"] != weekday:
                return []
            start, stop = clock(row["airTime"]), clock(row["endTime"])
            if stop < start:
                stop += 86400
            title = row.get("title")
            if 0 < stop - start <= 10800 and isinstance(title, str) and title.strip():
                result.append((base + start, base + stop, title.strip()))
        return result
    except Exception as error:
        logging.warning("Shabakeh7 day %s unavailable (%s)", weekday, type(error).__name__)
        return []


def collect(now):
    today = datetime.fromtimestamp(now, TEHRAN).replace(hour=0, minute=0, second=0, microsecond=0)
    days = [today + timedelta(days=i) for i in range(-1, 4)]
    with ThreadPoolExecutor(max_workers=2) as pool:
        slots = sorted(set(item for batch in pool.map(grid, days) for item in batch))
    # Exclude both sides of an ambiguous overlap, including overnight slots.
    last_end = 0
    for i, (start, stop, title) in enumerate(slots):
        conflict = start < last_end or (i + 1 < len(slots) and stop > slots[i + 1][0])
        last_end = max(last_end, stop)
        if not conflict and now < stop and start < now + 72 * 3600:
            yield "Shabakeh7.us", start, stop, title
