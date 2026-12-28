"""Offline importer for reviewed Persian-language HLS alternatives."""
import argparse
import collections
import hashlib
import json
import pathlib
import re
import sqlite3
from urllib.parse import urlsplit

from build_catalog import DATABASE, accepted

ASSET = DATABASE.with_name("backups.tsv")
SNAPSHOT = "23f681237c8a24943127c8f3f700f2624e31f4e34aa75f00c2141ec9b63fe4ce"

# Only reviewed, channel-specific endpoints. Never generate URLs for an unknown feed.
EXACT = {
    "PBCTapeshTV.us": "https://hls.tapeshtv.live/hls/stream.m3u8",
    "ParsTV.us": "https://livestream.5centscdn.com/parstvtvweb1/e8ac8f595b3003ea3d22178c05c67593.sdp/playlist.m3u8",
    "PayvandTV.ir": "https://tgn.bozztv.com/cus01/ucur1/Payvand/playlist.m3u8",
    "KalemehTV.uk": "https://player.kalemeh.tv/live/ngrp:kalemeh_all/playlist.m3u8",
}
PRIMARY = re.compile(r"https://ncdn\.telewebion\.ir/([a-z0-9_-]+)/live/playlist\.m3u8")
EDGE = re.compile(
    r"https://live-aburayhan11(?:0[1-9]|1[0-3])\.telewebion\.(?:ir|net)/(?:ek|na)/"
    r"([a-z0-9_-]+)/live/(240|360|480|576|720|1080|1440|2160)p/index\.m3u8"
)


def candidates(lines):
    entry = None
    for raw in lines:
        line = raw.strip()
        if line.startswith("#EXTINF:"):
            entry = dict(re.findall(r'tvg-([a-z]+)="([^"]+)"', line))
        elif line:
            # Any directive, including a custom header, disqualifies this entry.
            if entry and accepted({"url": line}):
                yield entry.get("id"), entry.get("language", "").split(";"), line
            entry = None


def build(db, lines):
    originals = collections.defaultdict(list)
    for key, url, feed, lang in db.execute("""
        SELECT id,url,feed,lang FROM stream JOIN channel USING(id)
        WHERE ','||langs||',' LIKE '%,fas,%' ORDER BY id,rank
    """):
        originals[key].append((url, feed, lang))
    choices = collections.defaultdict(list)
    for key, languages, url in candidates(lines):
        if key not in originals:
            continue
        rows = originals[key]
        anchor, feed, lang = rows[0]
        if lang not in languages or len({r[1:] for r in rows}) != 1:
            continue
        host = urlsplit(url).hostname
        if any(urlsplit(r[0]).hostname == host for r in rows):
            continue
        base, edge = PRIMARY.fullmatch(anchor), EDGE.fullmatch(url)
        if base and edge and base[1] == edge[1]:
            height = int(edge[2])
        elif EXACT.get(key) == url and languages == ["fas"] and feed == "SD":
            height = 0
        else:
            continue
        choices[key].append((height, host, url))

    result = []
    for key, values in sorted(choices.items()):
        rows = originals[key]
        hosts = set()
        for height, host, url in sorted(values, key=lambda v: abs(720 - v[0])):
            if len(rows) + len(hosts) >= 5:
                break
            if host in hosts:
                continue
            hosts.add(host)
            result.append("\t".join([key, *rows[0], f"{height}p" if height else "", url]))
    return result


def reviewed():
    return [item for name in ("alternates10.json", "alternates11.json")
            for item in json.loads(pathlib.Path(__file__).with_name(name).read_bytes())]


def generate(playlist):
    data = playlist.read_bytes()
    if hashlib.sha256(data).hexdigest() != SNAPSHOT:
        raise ValueError("Review the new source and license before updating SNAPSHOT")
    with sqlite3.connect(DATABASE.as_uri() + "?mode=ro", uri=True) as db:
        rows = build(db, data.decode("utf-8-sig").splitlines())
        for item in reviewed():
            key, url = item["id"], item["url"]
            streams = db.execute("SELECT url,feed,lang FROM stream WHERE id=? ORDER BY rank", (key,)).fetchall()
            if not streams or not accepted(item) or {s[2] for s in streams} != {"fas"} or len({s[1] for s in streams}) != 1:
                raise ValueError("Review alternative for " + key)
            if db.execute("SELECT 1 FROM stream WHERE url=?", (url,)).fetchone():
                raise ValueError("Duplicate catalog link for " + key)
            rows.append("\t".join([key, *streams[0], "", url]))
    return ("\n".join(rows) + "\n").encode()


if __name__ == "__main__":
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("playlist", type=pathlib.Path)
    data = generate(cli.parse_args().playlist)
    assert 0 < len(data) < 65536
    ASSET.write_bytes(data)
    print(len(data), "bytes", len(data.splitlines()), "backup URLs")
