"""Watch public list metadata for a possible second origin. Never open candidate URLs."""
from concurrent.futures import ThreadPoolExecutor
from itertools import islice
import re
from urllib.parse import urlsplit

from build_catalog import accepted, labels, normalize
from domestic10 import read
from gem12 import inventory


DIRECTORIES = {
    "Persian channels Kakhademi": "https://raw.githubusercontent.com/kakhademi/Persian-New-2025.09.25-IPTV/HEAD/persian_channels.m3u",
    "Sorted IPTV Persian": "https://raw.githubusercontent.com/THEROCKSSS/sorted-iptv/HEAD/playlists/languages/persian.m3u",
    "Validated Farsi": "https://raw.githubusercontent.com/AdeelWajid/iptv_validated_list/HEAD/playlists/languages/fas.m3u",
    "Validated Turkey": "https://raw.githubusercontent.com/AdeelWajid/iptv_validated_list/HEAD/playlists/countries/tr.m3u",
    "Validated Iran": "https://raw.githubusercontent.com/AdeelWajid/iptv_validated_list/HEAD/playlists/countries/ir.m3u",
    "Shovo Turkey": "https://raw.githubusercontent.com/shovo127/IPTV-By-Shovo/HEAD/streams/tr.m3u",
    "Shovo GEM": "https://raw.githubusercontent.com/shovo127/IPTV-By-Shovo/HEAD/streams/tr_gem.m3u",
    "Shovo OneTV": "https://raw.githubusercontent.com/shovo127/IPTV-By-Shovo/HEAD/streams/tr_onetv.m3u",
    "Shovo Iran": "https://raw.githubusercontent.com/shovo127/IPTV-By-Shovo/HEAD/streams/ir.m3u",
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
    "Iran GEM IPTV": "https://raw.githubusercontent.com/shahabfarshidi-cell/iran-gem-iptv/HEAD/iran.txt",
    "Shahram Iranian IPTV": "https://raw.githubusercontent.com/shahram7/iranianiptv/HEAD/playlist.m3u",
    "Shahrokh IranTV": "https://raw.githubusercontent.com/shahrokhtorkan/IPTV/HEAD/IranTV.m3u",
    "Shahrokh IPTV": "https://raw.githubusercontent.com/shahrokhtorkan/IPTV/HEAD/iptv.m3u",
    "Momo Iran": "https://raw.githubusercontent.com/Momo1530/iptv-iran/HEAD/playlists/momo.m3u",
    "Ebrahimi Iran": "https://raw.githubusercontent.com/mebrahimid72/Iran-IPTV-Lists/HEAD/iptv-iran.m3u",
    "Abtin Iran v3": "https://raw.githubusercontent.com/Abtin-Iri/iran-iptv-ch-/HEAD/iran_tv_complete_all_channels_v3.m3u",
    "Zarei Iran free IPTV": "https://raw.githubusercontent.com/Thehosseinzarei/iran-free-iptv-playlist/HEAD/playlist.m3u",
    "Aghamorad Iran": "https://raw.githubusercontent.com/aghamorad/iptv-ir/HEAD/ir.m3u",
    "Tehranifard Persian": "https://raw.githubusercontent.com/hamidtehranifard/persian-iptv/HEAD/persian.m3u",
    "Reza Farsi movies and music": "https://raw.githubusercontent.com/Reza389177/reza-iptv/HEAD/farsi-movies-music.m3u",
    "Iran Selection": "https://raw.githubusercontent.com/IR-Playlist/Selection/HEAD/Iran-Selection.m3u",
    "Lashkari Iran": "https://raw.githubusercontent.com/lashkari20/iptv/HEAD/ir-m3u-bestfreeiptv-10-03-22%20%281%29.m3u",
    "IPTV-org Afghanistan": "https://iptv-org.github.io/iptv/countries/af.m3u",
    "Open TV Atlas Turkish": "https://iman-py.github.io/open-tv-atlas/playlists/tur/all.m3u",
    "Free-TV Turkey": "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlists/playlist_turkey.m3u8",
    "Türkiye and Azerbaijan": "https://raw.githubusercontent.com/Yusiff0/IPTV-Azerbaycan-ve-Turkiye-kanallari/HEAD/az_tr.m3u",
    "Bloodhound Turkish stations": "https://gist.githubusercontent.com/Bloodhoundl/f06faf7ebfb6b23c88219005b06be97f/raw",
    "Thebitbrine": "https://gist.githubusercontent.com/thebitbrine/1ffd6a2444c4d897521b16f5f876717a/raw",
    "Samfellow": "https://gist.githubusercontent.com/samfellow/607b8a4393069cfacee05c9c4d3ad25f/raw",
    "AliSyH Farsi HD": "https://gist.githubusercontent.com/AliSyH/4d4d93f389cd2d55318555d842e44580/raw",
    "AliSyH Farsi selection": "https://gist.githubusercontent.com/AliSyH/ecda2af236326188a47975573622eed9/raw",
    "IPTV Iran Titan": "https://raw.githubusercontent.com/wireguardvpn20/IPTV-Iran-/HEAD/titaniptv.m3u8",
    "Afshinkobi playlist 4": "https://raw.githubusercontent.com/afshinkobi/iptv/main/playlist%204.m3u",
    "GEM Online two-column list": "https://raw.githubusercontent.com/iptv-restream/mxtv/main/countries/GEM%20ONLINE.txt",
    "IPTV-org cooking": "https://iptv-org.github.io/iptv/categories/cooking.m3u",
    "IPTV-org lifestyle": "https://iptv-org.github.io/iptv/categories/lifestyle.m3u",
    "IPTV-org series": "https://iptv-org.github.io/iptv/categories/series.m3u",
    "IPTV-org kids": "https://iptv-org.github.io/iptv/categories/kids.m3u",
    "IPTV-org movies": "https://iptv-org.github.io/iptv/categories/movies.m3u",
    "IPTV-org family": "https://iptv-org.github.io/iptv/categories/family.m3u",
    "IPTV-org classic": "https://iptv-org.github.io/iptv/categories/classic.m3u",
    "IPTV-org documentary": "https://iptv-org.github.io/iptv/categories/documentary.m3u",
    "IPTV-org comedy": "https://iptv-org.github.io/iptv/categories/comedy.m3u",
    "IPTV-org travel": "https://iptv-org.github.io/iptv/categories/travel.m3u",
    "IPTV-org entertainment": "https://iptv-org.github.io/iptv/categories/entertainment.m3u",
    "IPTV-org animation": "https://iptv-org.github.io/iptv/categories/animation.m3u",
    "IPTV-org sports": "https://iptv-org.github.io/iptv/categories/sports.m3u",
    "IPTV-org Middle East": "https://iptv-org.github.io/iptv/regions/mideast.m3u",
}


TWO_COLUMN = DIRECTORIES["GEM Online two-column list"]

# Search terms only. The main GEM TV requires an explicit country-qualified ID.
MISSING = tuple("GEM" + name + ".tr" for name in (
    "24B AZ Academy Crypto DramaPlus Latino Mifa MifaPlus ModernEconomy "
    "Onyx Property RiverPlus RubixPlus SeriesPlus TVPlus Travel"
).split())
EXPLICIT_TV = "GEMTV.tr"
PERSIAN_TITLES = {
    "Academy": "آکادمی", "Crypto": "کریپتو", "Drama": "دراما",
    "Latino": "لاتینو", "Mifa": "میفا", "ModernEconomy": "مدرن اکونومی",
    "Onyx": "اونیکس", "Property": "پراپرتی", "River": "ریور",
    "Rubix": "روبیکس", "Series": "سریس", "Travel": "تراول",
}
PRIORITY = ("GEMFit.tr", "GEMFood.tr", "GEMFood2.tr")


def missing(station):
    return station in MISSING


def key(title):
    title = re.sub(r"^(?:\[(?:IR|TR|FA|IRAN|FARSI|PERSIAN)\]|🇮🇷|🇹🇷)\s*", "", title, flags=re.I)
    title = re.sub(r"^(?:IR|IRAN|TR|FA|FARSI|PERSIAN)\s*[:|\-]\s*", "", title, flags=re.I)
    for _ in range(3):
        title = re.sub(r"\s*\[(?:HD|FHD|SD|UHD|4K|\d{3,4}p)\]\s*$", "", title, flags=re.I)
        title = re.sub(r"\s*(?:\(\d{3,4}p\)|\b(?:HD|FHD|UHD|SD|TV|4K|1080p|720p))\s*$",
                       "", title, flags=re.I)
    return normalize(title)


def matches(body, reviewed):
    known = {urlsplit(r["url"]).hostname for r in reviewed}
    stations = {key(r["id"].split(".")[0]): r["id"] for r in reviewed if r["id"] != EXPLICIT_TV}
    for station in MISSING + tuple(stations.values()):
        title = station.split(".")[0]
        stations.setdefault(key(title), station)
        persian = PERSIAN_TITLES.get(title[3:].removesuffix("Plus"))
        if persian:
            endings = (" پلاس", " +") if title.endswith("Plus") else ("",)
            for ending in endings:
                stations.setdefault(key("جم " + persian + ending), station)
        if title.endswith("Plus"):
            stations.setdefault(key(title[:-4] + "+"), station)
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
            explicit_tv = any(field.lower() == "id" and re.fullmatch(
                r"GEMTV\.tr(?:@(?:Main|SD))?", value.strip(), re.I)
                for field, _, value in attrs)
            for field, _, value in attrs + [("title", "", line[boundary.end():])]:
                if field.lower() == "id":
                    value = re.sub(r"[.]tr(?:@(?:main|sd))?$", "", value.strip(), flags=re.I)
                alias = key(value.strip())
                if explicit_tv and alias in ("gem", "gemtv", "جمتیوی"):
                    station = EXPLICIT_TV
                else:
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
        if line.upper().startswith(("#EXTVLCOPT:", "#KODIPROP:", "#EXTHTTP:", "#EXT-X-KEY:",
                                    "#EXT-X-SESSION-KEY:", "#EXT-X-STREAM-INF:")):
            hint = None
        if not line or line.startswith("#"):
            continue
        station, hint = hint, None
        if station is None or len(line) > 512:
            continue
        if not re.fullmatch(r"https://[a-zA-Z0-9.-]+/(?:[a-zA-Z0-9_.:/-]|%20)+\.m3u8", line):
            continue
        parsed = urlsplit(line)
        # A relay embedding another URL cannot establish a distinct upstream.
        if "//" in parsed.path:
            continue
        # A directory may label Series Plus as Series. An unambiguous path
        # component can veto a mismatch, but never identify a station alone.
        if any(stations.get(key(part)) not in (None, station)
               for part in parsed.path.replace("%20", " ").split("/") if part):
            continue
        host = parsed.hostname
        if not accepted(dict(url=line)) or host.endswith(".workers.dev"):
            continue
        same_provider = (host in known or host.endswith(".adabmedia.com") or host == "abntv.live" or host.endswith(".abntv.live")
                         or any(host.endswith("."+name) for name in known))
        if (not missing(station) and same_provider) or (station, host) in seen:
            continue
        seen.add((station, host))
        yield station, host, line_no


def inspect_directory(url, reviewed):
    # domestic10.read refuses redirects and caps both transfer and decompression at 768 KiB.
    try:
        body = read(url)
        if url == TWO_COLUMN:
            body = "\n".join("#EXTINF:-1," + title + "\n" + path
                            for title, path in re.findall(r"^(GEM [^,\r\n]{1,80}),(https://[^\s,]+)\r?$", body, re.M))
        if not re.search(r"^[ \t]*#EXTINF:", body, re.I | re.M):
            return "no EXTINF records", []
        if re.search(r"^[ \t]*#EXT-X-(?:TARGETDURATION|STREAM-INF|KEY|SESSION-KEY):", body, re.I | re.M):
            return "HLS manifest", []
        return None, list(islice(matches(body, reviewed), 64))
    except Exception as error:
        return type(error).__name__, []


def audit():
    reviewed = inventory()
    observed = {}
    available = 0
    print("### GEM directory watch")
    print()
    print("Review only. Candidate hosts have not been contacted or added to playback.")
    print()
    # Keep the scheduled report deterministic even when some directories are slow.
    with ThreadPoolExecutor(max_workers=6) as pool:
        checks = [(label, url, pool.submit(inspect_directory, url, reviewed))
                  for label, url in DIRECTORIES.items()]
    for label, url, check in checks:
        error, entries = check.result()
        if error:
            print(f"- {label} unavailable ({error})")
            continue
        available += 1
        print(f"- [{label}]({url}) found {len(entries)} possible matches")
        for station, host, line in entries:
            observed.setdefault((station, host), []).append((label, line))
    print()
    print("Counts include up to 64 pairs per directory. Showing up to 64 distinct leads globally.")
    ordered = sorted(observed, key=lambda pair: (pair[0] not in PRIORITY, missing(pair[0]), pair))
    for station, host in ordered[:64]:
        sources = observed[station, host]
        label, line = sources[0]
        role = "missing channel" if missing(station) else "alternate"
        print(f"- {station} on {host} ({role}, {len(sources)} lists). First in {label} at line {line}.")
    kind = "Directories read" if TWO_COLUMN in DIRECTORIES.values() else "Directories with EXTINF records"
    print(f"{kind}: {available}/{len(DIRECTORIES)}.")
    print(f"Distinct station and host pairs across available lists: {len(observed)}.")
    print("Distinct candidate hosts:", len({host for _, host in observed}))
    print("Missing channel IDs with leads:", len({s for s, _ in observed if missing(s)}))
    print("A different hostname alone does not establish an independent upstream.")


if __name__ == "__main__":
    audit()
