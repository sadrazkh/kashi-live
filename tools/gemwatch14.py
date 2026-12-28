"""Watch public list metadata for a possible second origin. Never open candidate URLs."""
import re
from urllib.parse import urlsplit

from build_catalog import accepted, labels, normalize
from domestic10 import read
from gem12 import inventory


DIRECTORIES = {
    "IPTV-org Iran": "https://iptv-org.github.io/iptv/countries/ir.m3u",
    "Vidarco Persian": "https://raw.githubusercontent.com/Vidarco/IPTV/main/output/iran-persian.m3u",
    "IPTV-org TR": "https://raw.githubusercontent.com/iptv-org/iptv/master/streams/tr_gem.m3u",
    "IPTV-org Farsi": "https://iptv-org.github.io/iptv/languages/fas.m3u",
    "Shayanline": "https://raw.githubusercontent.com/shayanline/iptv-iran/main/playlists/iran-all-streams.m3u",
    "Open TV Atlas": "https://iman-py.github.io/open-tv-atlas/playlists/fas/all.m3u",
    "Persiana EPG": "https://raw.githubusercontent.com/Samhouston010/persiana-tv-epg/main/final.m3u",
}


def key(title):
    for _ in range(3):
        title = re.sub(r"\s*(?:\(\d{3,4}p\)|\b(?:HD|FHD|UHD|SD|TV|4K|1080p|720p))\s*$",
                       "", title, flags=re.I)
    return normalize(title)


def matches(body, reviewed):
    known = {urlsplit(r["url"]).hostname for r in reviewed}
    stations = {key(r["id"].split(".")[0]): r["id"] for r in reviewed}
    aliases = labels()
    for station in list(stations.values()):
        for title in aliases.get(station, []):
            canonical = key(title)
            if canonical and stations.setdefault(canonical, station) != station:
                stations[canonical] = None
    hint = None
    for line_no, raw in enumerate(body.splitlines(), 1):
        line = raw.strip()
        if line.startswith("#EXTINF:"):
            ident = re.search(r'\btvg-id="([^"]+)"', line)
            title = re.sub(r'"[^"]*"', '', line).partition(",")[2]
            hint = stations.get(key(title))
            if ident and ident[1] in stations.values():
                hint = ident[1] if hint in (None, ident[1]) else None
            continue
        if not line or line.startswith("#"):
            continue
        station, hint = hint, None
        if station is None or len(line) > 512:
            continue
        if not re.fullmatch(r"https://[a-zA-Z0-9.-]+/[a-zA-Z0-9_.:/-]+\.m3u8", line):
            continue
        host = urlsplit(line).hostname
        if (host in known or not accepted(dict(url=line)) or host.endswith(".workers.dev")
                or any(host.endswith("."+name) for name in known)):
            continue
        yield station, host, line_no


def audit():
    reviewed = inventory()
    print("### GEM directory watch")
    print()
    print("Review only. Candidate hosts have not been contacted or added to playback.")
    print()
    for label, url in DIRECTORIES.items():
        try:
            entries = list(matches(read(url), reviewed))
        except Exception as error:
            print(f"- {label} unavailable ({type(error).__name__})")
            continue
        print(f"- [{label}]({url}) found {len(entries)} possible matches")
        for station, host, line in entries[:32]:
            print(f"  - {station} on {host} at line {line}")


if __name__ == "__main__":
    audit()
