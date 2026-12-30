"""Bounded review of public Persian TV leads. Nothing here publishes unreviewed streams."""
import hashlib
import re
from urllib.parse import urlsplit

from build_catalog import accepted
from manifest24 import audit

LISTS = {
    "Iran bilingual shortlist": "https://raw.githubusercontent.com/shayanline/iptv-iran/main/playlists/fa/iran.m3u",
    "IPTV-org Dari": "https://iptv-org.github.io/iptv/languages/prd.m3u",
    "IPTV-org Tajik": "https://iptv-org.github.io/iptv/languages/tgk.m3u",
    "IPTV-org Tajikistan": "https://iptv-org.github.io/iptv/countries/tj.m3u",
}
LANG = re.compile(r"persian|farsi|iran|afghan|dari|tajik|فارسی|پارسی|دری|تاجیک|افغان|ایران",re.I)
# Only fixed, plain playlist layouts. No paths with opaque relays or arbitrary hosts.
PUBLIC = re.compile(
    r"https://(?:(?:cp1[123]\.adabmedia\.com/hls/[a-zA-Z0-9_-]{1,36}|"
    r"[a-z0-9-]{1,40}\.(?:wns|persiana)\.live/hls)/stream|"
    r"ib\.abntv\.live/hls/[a-z0-9_-]{1,48}|northtelecom\.b-cdn\.net/[A-Za-z0-9_-]{1,40})\.m3u8")


def language_signal(row):
    hint = (row.get("title") or "") + " " + (row.get("group") or "")
    return bool(LANG.search(hint) or re.search(r"\b(?:fas|far|prs|prd|pes|tgk)\b",hint,re.I))


def sample_leads(result, lists, day, probe=audit):
    """Resolve report fingerprints from input in memory and rotate at most 12 daily."""
    eligible = {}
    for _, entries in lists:
        for _, row in entries:
            url = row.get("url")
            if accepted(row) and PUBLIC.fullmatch(url):
                eligible[hashlib.sha256(url.encode()).hexdigest()[:24]] = url
    queue = []
    for row in result["review"]:
        ref = row["ref"]
        if row["kind"] in ("conflict","same-host") or ref not in eligible:
            continue
        if row["id"].startswith(("GEMFood2.","GEMKids.","NatGeo","NationalGeographic")):
            priority = 0
        elif row["kind"] in ("new","unassigned"):
            priority = 1
        else:
            priority = 2
        queue.append((priority,ref,row["id"]))
    queue.sort()
    pinned = queue[:min(4,sum(priority==0 for priority,_,_ in queue))]
    rest = queue[len(pinned):]
    width = 12-len(pinned)
    chosen = pinned+[rest[(day*width+i)%len(rest)] for i in range(min(width,len(rest)))]
    return dict(eligible=len(queue), samples=probe([dict(id=code,url=eligible[ref]) for _,ref,code in chosen]))
