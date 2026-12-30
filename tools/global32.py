"""Find unassigned FAST entries in the public directory, for human review only."""
from collections import defaultdict
import hashlib
import re
from urllib.parse import urlsplit

from build_catalog import accepted, normalize
from lineup22 import valid_label

PROVIDERS = ("amagi.tv", "wurl.com", "wurl.tv", "sofast.tv", "frequency.stream",
             "akamaized.net", "cloudfront.net", "streamingfast.net")


def identity(title):
    value = normalize(title or "")
    return re.sub(r"(?:channel|tv|hd|live|4k)$", "", value) if len(value) > 4 else value


def candidates(data, stations, paths):
    # Include country packs, embedded alternates and alternative directory spellings.
    excluded = {s["id"] for s in stations} | {s["channel"] for s in data["blocklist"]}
    names = {identity(s[field]) for s in stations for field in ("name", "fa") if s.get(field)}
    for row in data["channels"]:
        if row["closed"] or row["is_nsfw"] or row["id"] in excluded:
            excluded.add(row["id"])
            names.update(identity(n) for n in [row["name"], *row.get("alt_names", [])])
    existing = set(paths) | {s["url"] for s in data["streams"] if s["channel"]}
    groups = defaultdict(list)
    for number, row in enumerate(data["streams"], 1):
        url = row.get("url")
        title = row.get("title")
        if row["channel"] or not accepted(row) or url in existing or not isinstance(title,str):
            continue
        if not valid_label(title) or re.search(r"radio|adult|xxx|رادیو", title, re.I):
            continue
        key = identity(title)
        if not key or key in names:
            continue
        host = urlsplit(url).hostname
        if not any(host == h or host.endswith("."+h) for h in PROVIDERS):
            continue
        if not re.fullmatch(r"https://[a-z0-9.-]+/[A-Za-z0-9_./+-]+\.m3u8",url) or "//" in url[8:]:
            continue
        existing.add(url)
        if len(groups[key]) < 5:
            groups[key].append(dict(title=title, host=host, row=number,
                                    restricted="Geo-blocked" in row.get("labels",[]),
                                    ref=hashlib.sha256(url.encode()).hexdigest()[:24]))
    ordered = sorted(groups, key=lambda k:(all(r["restricted"] for r in groups[k]),k))
    return [groups[k] for k in ordered[:1000]]
