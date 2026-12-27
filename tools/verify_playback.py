"""Decode a short authorized MPEG-TS sample in memory on the host. No proxy or persistent media."""
import argparse
import hashlib
import http.client
import json
import re
import sqlite3
import subprocess
import time
from pathlib import Path
from urllib.parse import urljoin, urlsplit

ASSETS = Path(__file__).resolve().parents[1] / "app/src/main/assets"
MAX_BYTES = 8 * 1024 * 1024


def decode(data):
    if len(data) > MAX_BYTES or len(data) < 188 or data[0] != 0x47:
        raise ValueError("unsupported container")
    # Force the transport stream demuxer. The decoder cannot open network playlists.
    result = subprocess.run(["ffmpeg", "-v", "error", "-nostdin", "-threads", "2",
                             "-protocol_whitelist", "pipe", "-f", "mpegts", "-i", "pipe:0",
                             "-t", "8", "-map", "0:v:0", "-map", "0:a:0?", "-vf", "scale=80:44,fps=4",
                             "-ac", "1", "-ar", "8000", "-f", "framemd5", "pipe:1"],
                            input=data, capture_output=True, timeout=18)
    frames = [[], []]
    for line in result.stdout.decode("ascii").splitlines():
        if line.startswith(("0,", "1,")):
            frames[int(line[0])].append(line.rsplit(",", 1)[1].strip())
    if result.returncode or len(frames[0]) < 3:
        raise ValueError("video decode failed")
    return dict(video_frames=len(frames[0]), distinct_frames=len(set(frames[0])),
                audio_blocks=len(frames[1]), warnings=bool(result.stderr))


def fetch(root, url, limit):
    address = urlsplit(url)
    if (address.scheme != "https" or address.netloc != root or address.username
            or address.query or address.fragment or address.port not in (443, None)):
        raise ValueError("unsupported origin or URL")
    conn = http.client.HTTPSConnection(address.hostname, timeout=6)
    try:
        conn.request("GET", address.path, headers={"User-Agent": "KashiLive/0.7"})
        response = conn.getresponse()
        if response.status != 200:
            raise ValueError("HTTP " + str(response.status))
        if limit == MAX_BYTES:
            # Live HD segments can span more than the sample budget. Decode a packet-aligned prefix.
            data = response.read(limit)
            if len(data) == limit:
                data = data[:len(data) // 188 * 188]
        else:
            data = response.read(limit + 1)
            if len(data) > limit:
                raise ValueError("playlist exceeds size cap")
        return data
    finally:
        conn.close()


def sample(url):
    root = urlsplit(url).netloc
    for _ in range(3):
        text = fetch(root, url, 1024 * 1024).decode("utf-8-sig")
        if not text.startswith("#EXTM3U") or any(tag in text for tag in
                ("#EXT-X-KEY:", "#EXT-X-SESSION-KEY:", "#EXT-X-MAP:", "#EXT-X-BYTERANGE:")):
            raise ValueError("unsupported or encrypted playlist")
        choices = re.findall(r"#EXT-X-STREAM-INF:.*?\bBANDWIDTH=(\d+).*?\r?\n([^#\r\n]+)", text)
        if choices:
            url = urljoin(url, min(choices, key=lambda pair: abs(int(pair[0]) - 900000))[1])
            continue
        chunks = [line.strip() for line in text.splitlines() if line.strip() and not line.startswith("#")]
        if "#EXTINF:" in text and chunks:
            return fetch(root, urljoin(url, chunks[-1]), MAX_BYTES)
        break
    raise ValueError("no usable HLS segments")


def candidates(station):
    with sqlite3.connect((ASSETS / "catalog.db").as_uri() + "?mode=ro", uri=True) as db:
        rows = [url for url, in db.execute("SELECT url FROM stream WHERE id=? ORDER BY rank", (station,))]
    for line in (ASSETS / "backups.tsv").read_text(encoding="utf-8").splitlines():
        fields = line.split("\t")
        if fields[0] == station and fields[1] in rows:
            rows.append(fields[-1])
    return list(dict.fromkeys(u for u in rows if u.endswith(".m3u8")))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--file", type=Path)
    parser.add_argument("--authorized", nargs="+", metavar="STATION_ID")
    args = parser.parse_args()
    if args.file:
        with args.file.open("rb") as f:
            print(json.dumps(decode(f.read(MAX_BYTES + 1))))
    for station in args.authorized or []:
        seen = set()
        for i, url in enumerate(candidates(station)):
            row = dict(channel=station, index=i + 1, host=urlsplit(url).hostname)
            began = time.monotonic()
            try:
                data = sample(url)
                key = hashlib.sha256(data).digest()
                row.update(decode(data), repeated_sample=key in seen)
                seen.add(key)
            except (ValueError, OSError, http.client.HTTPException, subprocess.SubprocessError) as exc:
                row["issue"] = str(exc)[:64] if type(exc) == ValueError else type(exc).__name__
            row["elapsed_ms"] = int((time.monotonic() - began) * 1000)
            print(json.dumps(row), flush=True)


if __name__ == "__main__":
    main()
