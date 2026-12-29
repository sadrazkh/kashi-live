"""Compare public metadata with the APK, without contacting any candidate stream."""
import argparse
import json
import sqlite3
from contextlib import closing
from pathlib import Path
from urllib.parse import urlsplit

from build_catalog import DATABASE, TOOLS, accepted, load


def candidates(data, stations, urls):
    blocked = {r["channel"] for r in data["blocklist"]}
    active = {r["id"]: r for r in data["channels"]
              if not r["closed"] and not r["is_nsfw"] and r["id"] not in blocked}
    languages = {}
    for f in data["feeds"]:
        languages[f["channel"], f["id"]] = set(f["languages"])
        if f["is_main"]:
            languages[f["channel"], None] = set(f["languages"])
    seen = set()
    for stream in data["streams"]:
        i = stream["channel"]
        if i not in active or not accepted(stream) or stream["url"] in urls:
            continue
        lang = languages.get((i, stream["feed"]), set())
        persian = bool(lang & {"fas", "far", "pes", "prs", "prd"})
        if not persian and "sports" not in active[i]["categories"]:
            continue
        host = urlsplit(stream["url"]).hostname
        if (i, host) in seen:
            continue
        seen.add((i, host))
        yield dict(id=i, host=host, languages=sorted(lang), kind="alternate" if i in stations else "new")


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("folder", type=Path)
    cli.add_argument("--fetch", action="store_true")
    args = cli.parse_args()
    data, hashes = load(args.folder, args.fetch)
    with closing(sqlite3.connect(DATABASE.as_uri()+"?mode=ro", uri=True)) as db:
        stations = {i for i, in db.execute("SELECT id FROM channel")}
        urls = {u for u, in db.execute("SELECT url FROM stream")}
    for r in json.loads((TOOLS / "daily22.json").read_bytes()):
        stations.add(r["id"])
        urls.add(r["url"])
    report = list(candidates(data, stations, urls))
    print(json.dumps({"exports": hashes, "review": report}, indent=2))
