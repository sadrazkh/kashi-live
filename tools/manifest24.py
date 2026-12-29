"""Bounded HLS metadata sampling of reviewed channels. No redirects, media or keys."""
import argparse
from concurrent.futures import ThreadPoolExecutor
from contextlib import closing
from datetime import datetime, timezone
import http.client
import hashlib
import json
from pathlib import Path
import re
import sqlite3
import time
from urllib.parse import urljoin, urlsplit

from broadcasters23 import allowed
from build_catalog import accepted, DATABASE

LIMIT = 98304


def read(url):
    dest = urlsplit(url)
    if not accepted({"url": url}) or not dest.path.endswith(".m3u8") or not allowed(dest.hostname):
        raise ValueError("invalid destination")
    conn = http.client.HTTPSConnection(dest.hostname, timeout=5)
    try:
        conn.request("GET", dest.path, headers={"Accept":"application/vnd.apple.mpegurl"})
        with conn.getresponse() as response:
            if response.status != 200:
                raise ValueError("HTTP " + str(response.status))
            cap = 768 * 1024 if dest.hostname.endswith(".telewebion.ir") else LIMIT
            data = response.read(cap+1)
            if len(data) > cap:
                raise ValueError("size")
            return data.decode("utf-8-sig")
    finally:
        conn.close()


def sample(url, fetch=read):
    root = urlsplit(url).netloc
    for level in range(2):
        text = fetch(url)
        if not text.startswith("#EXTM3U") or any(tag in text for tag in (
                "#EXT-X-SESSION-KEY:", "#EXT-X-KEY:", "#EXT-X-ENDLIST")):
            raise ValueError("not clear live HLS")
        match = re.search(r"^#EXT-X-MEDIA-SEQUENCE:(\d{1,20})\s*$", text, re.M)
        if match and "#EXTINF:" in text and any(s.strip() and not s.startswith("#") for s in text.splitlines()):
            return int(match[1])
        stream = re.search(r"^#EXT-X-STREAM-INF:[^\n]*\n([^#\s]+)", text, re.M)
        if level or not stream:
            break
        url = urljoin(url, stream[1])
        if urlsplit(url).netloc != root or not accepted({"url": url}):
            break
    raise ValueError("unsupported playlist")


def check(row):
    try:
        return sample(row["url"])
    except (OSError, http.client.HTTPException, ValueError) as err:
        return str(err) if type(err) is ValueError else type(err).__name__


def audit(rows, pause=time.sleep, probe=check):
    with ThreadPoolExecutor(max_workers=5) as pool:
        first = list(pool.map(probe, rows))
        if rows:
            pause(20)
        after = list(pool.map(probe, rows))
    return [dict(id=r["id"], host=urlsplit(r["url"]).hostname,
                 ref=hashlib.sha256(r["url"].encode()).hexdigest()[:24], first=a, second=b,
                 advanced=type(a) is int and type(b) is int and b > a)
            for r,a,b in zip(rows, first, after)]


def rotation(day, limit=52):
    with closing(sqlite3.connect(DATABASE.as_uri()+"?mode=ro",uri=True)) as db:
        paths = [dict(id=i,url=u) for i,u in db.execute("""
            SELECT id,url FROM channel JOIN stream USING(id)
            WHERE (instr(langs,'fas') OR instr(cats,'sports') OR instr(cats,'documentary'))
            AND url LIKE 'https://%.m3u8' AND id NOT LIKE 'GEM%'
            ORDER BY id,rank,url""") if accepted({"url":u})]
    return [paths[((day//2)*limit+n) % len(paths)] for n in range(min(limit,len(paths)))]


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--out", type=Path, required=True)
    opts = parser.parse_args()
    now = datetime.now(timezone.utc)
    # Keep a cohort for two UTC days so the twice-daily job can compare four windows.
    rows = audit(rotation(now.toordinal()))
    opts.out.write_text(json.dumps(dict(utc=now.isoformat(),samples=rows),indent=2),encoding="utf8")
    print(sum(r["advanced"] for r in rows), "advancing playlists of", len(rows))
