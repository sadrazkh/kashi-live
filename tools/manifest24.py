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


def advertised(master):
    """Record declarations only. Never return a variant URL or arbitrary tag values."""
    sizes, audio, subs = set(), set(), set()
    variants = []
    for line in master.splitlines():
        if line.startswith("#EXT-X-STREAM-INF:"):
            match = re.search(r"(?:[:,])RESOLUTION=(\d{1,5}x\d{1,5})(?:,|$)", line)
            if match:
                sizes.add(match[1])
                fps = re.search(r"(?:[:,])FRAME-RATE=(\d{1,3}(?:\.\d{1,3})?)(?:,|$)",line)
                rate = re.search(r"(?:[:,])AVERAGE-BANDWIDTH=(\d{1,9})(?:,|$)",line)
                if (fps or rate) and len(variants)<12:
                    entry = dict(size=match[1])
                    if fps:
                        entry["fps"] = float(fps[1])
                    if rate:
                        entry["averageBps"] = int(rate[1])
                    if entry not in variants:
                        variants.append(entry)
        elif line.startswith("#EXT-X-MEDIA:"):
            kind = re.search(r"(?:[:,])TYPE=(AUDIO|SUBTITLES)(?:,|$)", line)
            lang = re.search(r'(?:[:,])LANGUAGE="([a-zA-Z]{2,3}(?:-[a-zA-Z0-9]{2,8})?)"',line)
            if kind and lang:
                (audio if kind[1]=="AUDIO" else subs).add(lang[1].lower())
    result = dict(resolutions=sorted(sizes)[:16],audio=sorted(audio)[:16],subtitles=sorted(subs)[:16])
    if variants:
        result["variants"] = variants
    return result


def history(rows, previous, now):
    """Keep the last sixty 12-hour UTC slots per URL. Repeated runs cannot mask a failure."""
    slot = now // 43200
    saved = {}
    for ref, values in previous.items():
        if isinstance(values,dict) and re.fullmatch("[0-9a-f]{24}",ref):
            kept = {str(i):values[str(i)] for i in range(slot-59,slot+1)
                    if type(values.get(str(i))) is bool}
            if kept:
                saved[ref] = kept
    for row in rows:
        values = saved.setdefault(row["ref"],{})
        values[str(slot)] = values.get(str(slot),True) and row["advanced"]
        for hours in (24,48,168,720):
            samples = [values[str(i)] for i in range(slot-hours//12+1,slot+1) if str(i) in values]
            row[f"window{hours}h"] = dict(observed=len(samples),advancing=sum(samples),
                                          expected=hours//12)
    return saved


def priority_paths():
    # Include GEM primaries and newly reviewed routes independently of the daily rotation.
    from gem12 import inventory
    return inventory() + [row for name in ("routes25.json", "sport25.json", "farsi26.json", "sport26.json", "farsi27.json", "sport27.json", "farsi28.json", "sport28.json", "farsi29.json", "sport29.json", "farsi30.json", "sport30.json", "nature31.json", "farsi32.json", "sports32.json")
                          for row in json.loads(Path(__file__).with_name(name).read_bytes())]


# Explicitly reviewed public metadata destinations. Never install these in the app.
RECHECK = [
    dict(id="PROSportInternational.my", url="https://proshls.wns.live/hls/stream.m3u8"),
    dict(id="ITVLife.ir", url="https://ca1.buximedia.com/itv/life/tracks-v1a1/mono.m3u8"),
    dict(id="VOX1.ir", url="https://hls.vox1.live/hls/stream.m3u8"),
]


def sample(url, fetch=read, details=None):
    root = urlsplit(url).netloc
    for level in range(2):
        text = fetch(url)
        if not text.startswith("#EXTM3U") or any(tag in text for tag in (
                "#EXT-X-SESSION-KEY:", "#EXT-X-KEY:", "#EXT-X-ENDLIST")):
            raise ValueError("not clear live HLS")
        if level == 0 and details is not None:
            details.update(advertised(text))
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
        return sample(row["url"], details=row.setdefault("advertised",{}))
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
                 advertised=r.get("advertised",{}), advanced=type(a) is int and type(b) is int and b > a)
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
    parser.add_argument("--history", type=Path)
    opts = parser.parse_args()
    now = datetime.now(timezone.utc)
    # Keep a cohort for two UTC days so the twice-daily job can compare four windows.
    paths = rotation(now.toordinal()) + priority_paths()
    additions = json.loads(Path(__file__).with_name("global32.json").read_bytes())
    paths.extend(additions[i] for i in range(len(additions)) if i % 8 == now.toordinal() % 8)
    rows = audit(list({r["url"]: r for r in paths}.values()))
    retry = audit(RECHECK)
    previous = {}
    if opts.history and opts.history.is_file() and opts.history.stat().st_size <= 2_000_000:
        try:
            state = json.loads(opts.history.read_bytes())
            if isinstance(state,dict):
                previous = state
        except ValueError:
            pass
    saved = history(rows+retry,previous,int(now.timestamp()))
    if opts.history:
        opts.history.write_text(json.dumps(saved,sort_keys=True),encoding="utf8")
    opts.out.write_text(json.dumps(dict(utc=now.isoformat(),samples=rows,reviewOnly=retry),indent=2),encoding="utf8")
    print(sum(r["advanced"] for r in rows), "advancing playlists of", len(rows))
