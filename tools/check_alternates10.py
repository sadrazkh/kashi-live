"""Opt-in check of the reviewed 0.10 media playlists. Never request HLS segments."""
import argparse
import concurrent.futures
import hashlib
import http.client
import json
from pathlib import Path
import re
import time
from urllib.parse import urlsplit

from build_catalog import accepted


REVIEWED = "21238face0f7b984e2bd469fef785d4c4180d7547f8732b55672bdcbf4071241"


def sequence(body):
    if len(body) > 16384 or not body.startswith(b"#EXTM3U"):
        return None
    if (b"#EXTINF:" not in body or b"#EXT-X-ENDLIST" in body
            or b"#EXT-X-KEY:" in body or b"#EXT-X-SESSION-KEY:" in body):
        return None
    match = re.search(rb"^#EXT-X-MEDIA-SEQUENCE:(\d{1,20})\r?$", body, re.MULTILINE)
    return int(match[1]) if match else None


def sample(row):
    url = urlsplit(row["url"])
    client = http.client.HTTPSConnection(url.hostname, timeout=6)
    try:
        client.request("GET", url.path)
        with client.getresponse() as response:
            if response.status != 200:
                return f"HTTP {response.status}"
            value = sequence(response.read(16385))
            return value if value is not None else "invalid playlist"
    except (OSError, http.client.HTTPException) as exc:
        return type(exc).__name__
    finally:
        client.close()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--check-live", action="store_true", help="Request the 15 playlists twice")
    args = parser.parse_args()
    raw = Path(__file__).with_name("alternates10.json").read_bytes().replace(b"\r\n", b"\n")
    if hashlib.sha256(raw).hexdigest() != REVIEWED:
        raise SystemExit("Review all hosts and paths before changing REVIEWED")
    rows = json.loads(raw)
    if any(not accepted(row) or not row["url"].endswith(".m3u8") for row in rows):
        raise SystemExit("Ineligible URL")
    if not args.check_live:
        print(f"Verified {len(rows)} reviewed addresses offline")
        return 0
    with concurrent.futures.ThreadPoolExecutor(max_workers=4) as pool:
        first = list(pool.map(sample, rows))
        time.sleep(12)
        second = list(pool.map(sample, rows))
    failed = False
    for row, a, b in zip(rows, first, second):
        advanced = isinstance(a, int) and isinstance(b, int) and b > a
        print(row["id"], a, b, "advanced" if advanced else "unconfirmed")
        failed |= not advanced
    return int(failed)


if __name__ == "__main__":
    raise SystemExit(main())
