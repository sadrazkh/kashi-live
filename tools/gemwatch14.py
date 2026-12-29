"""Watch public list metadata for a possible second origin. Never open candidate URLs."""
import re
from urllib.parse import urlsplit

from build_catalog import accepted, labels, normalize
from domestic10 import read
from gem12 import inventory


DIRECTORIES = {
    "MyIPTV Iran": "https://raw.githubusercontent.com/mehrdad-dd/myiptv/main/core.m3u",
    "IPTV for Iran": "https://raw.githubusercontent.com/hodhodfarsi/iptv-for-iran/main/ir2.m3u",
    "Persian Satellite TV": "https://raw.githubusercontent.com/eliasbrandt-dev/persian-satellite-tv/main/persian-satellite-tv.m3u",
    "Persian IPTV": "https://raw.githubusercontent.com/sajjadshiasi/persian-iptv/main/persian-tv.m3u",
    "Deutschland Iran Persisch": "https://raw.githubusercontent.com/chitozso-del/TV-Playlist/main/TV-Deutschland-Iran-Persisch-FINAL-838.m3u",
    "StarDustyList": "https://raw.githubusercontent.com/stardustbro/StarDustyList/main/clean_playlist.m3u",
    "IPTV-org Turkey": "https://iptv-org.github.io/iptv/countries/tr.m3u",
    "Free-TV Iran": "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlists/playlist_iran.m3u8",
    "IPTV-org Iran": "https://iptv-org.github.io/iptv/countries/ir.m3u",
    "Vidarco Persian": "https://raw.githubusercontent.com/Vidarco/IPTV/main/output/iran-persian.m3u",
    "IPTV-org TR": "https://raw.githubusercontent.com/iptv-org/iptv/master/streams/tr_gem.m3u",
    "IPTV-org Farsi": "https://iptv-org.github.io/iptv/languages/fas.m3u",
    "Shayanline": "https://raw.githubusercontent.com/shayanline/iptv-iran/main/playlists/iran-all-streams.m3u",
    "Open TV Atlas": "https://iman-py.github.io/open-tv-atlas/playlists/fas/all.m3u",
    "Persiana EPG": "https://raw.githubusercontent.com/Samhouston010/persiana-tv-epg/main/final.m3u",
}


def key(title):
    title = re.sub(r"^(?:IR|TR|FA|FARSI|PERSIAN)\s*[:|\-]\s*", "", title, flags=re.I)
    for _ in range(3):
        title = re.sub(r"\s*\[(?:HD|FHD|SD|UHD|4K|\d{3,4}p)\]\s*$", "", title, flags=re.I)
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
    seen = set()
    for line_no, raw in enumerate(body.splitlines(), 1):
        line = raw.strip()
        if line.upper().startswith("#EXTINF:"):
            hint = None
            if len(line) > 4096:
                continue
            # Attribute values can contain commas in either quoting style.
            boundary = re.match(r"""(?:[^"',]|"[^"]*"|'[^']*')*,""", line)
            if not boundary:
                continue
            attrs = re.findall(r"""(?:^|\s)tvg-(id|name)\s*=\s*(["'])(.*?)\2""",
                               line[:boundary.end()], re.I)
            hints = set()
            for field, _, value in attrs + [("title", "", line[boundary.end():])]:
                if field.lower() == "id":
                    value = re.sub(r"[.]tr(?:@main)?$", "", value, flags=re.I)
                alias = key(value.strip())
                station = stations.get(alias)
                if station:
                    hints.add(station)
                elif alias.startswith(("gem", "جم")):
                    # An unknown edition cannot borrow a known station's metadata.
                    hints.clear()
                    break
            if len(hints) == 1:
                hint = hints.pop()
            continue
        if line.upper().startswith(("#EXTVLCOPT:", "#KODIPROP:", "#EXTHTTP:")):
            hint = None
        if not line or line.startswith("#"):
            continue
        station, hint = hint, None
        if station is None or len(line) > 512:
            continue
        if not re.fullmatch(r"https://[a-zA-Z0-9.-]+/[a-zA-Z0-9_.:/-]+\.m3u8", line):
            continue
        parsed = urlsplit(line)
        # A relay embedding another URL cannot establish a distinct upstream.
        if "//" in parsed.path:
            continue
        host = parsed.hostname
        if (host in known or not accepted(dict(url=line)) or host.endswith(".workers.dev")
                or any(host.endswith("."+name) for name in known)):
            continue
        if host == "abntv.live" or host.endswith(".abntv.live") or (station, host) in seen:
            continue
        seen.add((station, host))
        yield station, host, line_no


def audit():
    reviewed = inventory()
    observed = set()
    available = 0
    print("### GEM directory watch")
    print()
    print("Review only. Candidate hosts have not been contacted or added to playback.")
    print()
    for label, url in DIRECTORIES.items():
        try:
            body = read(url)
            if not re.search(r"^[ \t]*#EXTINF:", body, re.I | re.M):
                print(f"- {label} unavailable (no EXTINF records)")
                continue
            entries = list(matches(body, reviewed))
        except Exception as error:
            print(f"- {label} unavailable ({type(error).__name__})")
            continue
        available += 1
        print(f"- [{label}]({url}) found {len(entries)} possible matches")
        observed.update((station, host) for station, host, _ in entries)
        for station, host, line in entries[:32]:
            print(f"  - {station} on {host} at line {line}")
    print()
    print(f"Directories with EXTINF records: {available}/{len(DIRECTORIES)}.")
    print(f"Distinct station and host pairs across available lists: {len(observed)}.")
    print("A different hostname alone does not establish an independent upstream.")


if __name__ == "__main__":
    audit()
