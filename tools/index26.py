"""Weekly metadata only. Read playlist files only from reviewed public trees."""
import http.client
import json
import re
from urllib.parse import urlencode

from domestic10 import LIMIT, read

FATV = "https://raw.githubusercontent.com/DarkNamaTv/FaTv/HEAD/data/channels.json"


def persian_directory(text):
    """Extract public-list positions for review. Ignore opaque relays and VIP rows."""
    data = json.loads(text)
    for number, row in enumerate(data["channels"][:1000], 1):
        if not isinstance(row, dict) or row.get("isvip") != 0:
            continue
        name = row.get("channel_name_en") or row.get("channel_name")
        if not isinstance(name, str) or not name.strip():
            continue
        sources = row.get("sources")
        seen = set()
        for item in [row] + (sources[:16] if isinstance(sources,list) else []):
            if not isinstance(item, dict) or item.get("isvip") != 0:
                continue
            url = item.get("channel_url")
            if (isinstance(url,str) and re.fullmatch(
                    r"https://cp1[23]\.adabmedia\.com/hls/[a-zA-Z0-9_-]{1,36}/stream\.m3u8",url)
                    and url not in seen):
                yield number, dict(channel="", title=name, group="Persian directory", url=url)
                seen.add(url)


JSON_LISTS = {
    "FaTv bundled list": "https://raw.githubusercontent.com/DarkNamaTv/Tv/HEAD/app/src/main/assets/channels.json",
    "Iran TV metadata": "https://raw.githubusercontent.com/Momo1530/iptv-iran/HEAD/data/channels.json",
    "Iran free playlist": "https://raw.githubusercontent.com/Thehosseinzarei/iran-free-iptv-playlist/HEAD/playlist.json",
    "Iran curated": "https://raw.githubusercontent.com/shayanline/iptv-iran/HEAD/data/curated.json",
}


def structured(text):
    """Use array positions as citations. Do not follow URLs, headers or nested lists."""
    from build_catalog import accepted
    data = json.loads(text)
    if isinstance(data,dict):
        data = data.get("streams")
    if not isinstance(data,list):
        raise ValueError("unsupported JSON directory")
    for number, row in enumerate(data[:4000],1):
        if not isinstance(row,dict) or any(row.get(k) for k in (
                "isvip","vip","headers","referrer","referer","user_agent","drm","license")):
            continue
        title = row.get("name") or row.get("label") or ""
        channel = row.get("tvg-id") or row.get("channel") or row.get("id") or ""
        if not isinstance(title,str) or not isinstance(channel,str) or not (title or channel):
            continue
        urls = row.get("urls", [row.get("url")])
        if not isinstance(urls,list):
            continue
        seen = set()
        for url in urls[:12]:
            if (not accepted(dict(url=url)) or url in seen or "//" in url[8:]):
                continue
            seen.add(url)
            yield number, dict(title=title,channel=channel.split("@")[0],group="Persian list",url=url)


API = "https://api.github.com/"
TREES = {
    "Shovo127/IPTV-By-Shovo": r"streams/(?:ir|af|tr|us|ae|gb|fr|az|tj|de|ca|nl|es|pk|br|mx|in|it|au|se|no|dk|be|qa|kw|sa|pt|ar|ch|at)(?:_[a-z0-9-]+)?\.m3u",
    "iptv-org/iptv": r"streams/[a-z]{2}(?:_[a-z0-9-]+)?\.m3u",
    "THEROCKSSS/sorted-iptv": r"playlists/(?:(?:languages|entertainment-by-language)/(?:persian|dari-parsi|tajik)|categories/(?:sports|documentary))\.m3u",
    "AdeelWajid/iptv_validated_list": r"playlists/(?:languages/(?:fas|prd|prs|tgk)|countries/(?:af|tj)|categories/(?:sports|documentary))\.m3u",
}
FIRST = ("ir", "af", "tj", "tr", "fr", "ae", "gb", "de", "us", "ca", "nl", "au", "es", "mx", "az")
MAX_LISTS = 385


def selected(repo, entries):
    """Only small regular files matching a reviewed path. Never trust a tree URL."""
    pattern = TREES[repo]
    names = set()
    for row in entries:
        if not isinstance(row, dict):
            continue
        path = row.get("path")
        size = row.get("size")
        if (row.get("type") == "blob" and row.get("mode") == "100644"
                and type(size) is int and 0 < size <= LIMIT
                and isinstance(path, str) and len(path) <= 100 and re.fullmatch(pattern, path)):
            names.add(path)
    return sorted(names, key=lambda name: (name[8:10] not in FIRST, "_" in name, name))


def repositories(fetch=read):
    """Search results are names for human review. They cannot expand the allowlist."""
    found = set()
    failures = {}
    for term in ("persian iptv", "iran iptv", "sports m3u"):
        query = urlencode(dict(q=term+" fork:false archived:false", sort="updated", per_page=30))
        try:
            entries = json.loads(fetch(API+"search/repositories?"+query))["items"]
            for item in entries:
                name = item.get("full_name")
                if (isinstance(name, str) and re.fullmatch(r"[\w-]{1,39}/[\w-][\w.-]{0,99}", name, re.ASCII)
                        and ".." not in name and not item.get("fork") and not item.get("archived")):
                    found.add(name)
        except (OSError, http.client.HTTPException, ValueError, KeyError, TypeError, AttributeError) as exc:
            failures["Search / "+term] = type(exc).__name__
    return sorted(found-set(TREES))[:90], failures


def expand(known, fetch=read):
    remaining = {}
    failures = {}
    for repo in TREES:
        try:
            result = json.loads(fetch(API+"repos/"+repo+"/git/trees/HEAD?recursive=1"))
            if result.get("truncated"):
                failures[repo] = "partial tree"
            remaining[repo] = selected(repo, result["tree"])
        except (OSError, http.client.HTTPException, ValueError, KeyError, TypeError, AttributeError) as exc:
            failures[repo] = type(exc).__name__
    seen = {re.sub(r"/(?:main|master)/", "/HEAD/", u) for u in known}
    sources = {}
    # Keep the specialist lists even when one country's directory is large.
    for repo, files in reversed(remaining.items()):
        for path in files:
            address = "https://raw.githubusercontent.com/"+repo+"/HEAD/"+path
            if address not in seen and len(sources) < MAX_LISTS:
                sources[repo+" / "+path] = address
                seen.add(address)
    return sources, failures
