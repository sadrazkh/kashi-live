"""Find public playlist leads. All reported matches need independent review."""
import argparse
from collections import defaultdict
from concurrent.futures import ThreadPoolExecutor
from contextlib import closing
import hashlib
import http.client
from html.parser import HTMLParser
import json
from pathlib import Path
import re
import sqlite3
from urllib.parse import urlsplit

from build_catalog import accepted, DATABASE, TOOLS, load, normalize
from domestic10 import read
import index26
import review31
import global32
from gemwatch14 import DIRECTORIES, TWO_COLUMN, key

INTEREST = re.compile(r"persi(an|a)|iran|farsi|^gem|^nat(ional)?geo|sport|football|soccer|"
                      r"futbol|racing|motorsport|boxing|fight|document|nature|wildlife|history|"
                      r"فارسی|ایران|ورزش|مستند|جم|نشنال|فوتبال|حیاتوحش")
GROUPS = {"sports", "documentary"}


def catalog():
    with closing(sqlite3.connect(DATABASE.as_uri()+"?mode=ro",uri=True)) as db:
        stations = [dict(id=i,name=n,fa=f,categories=c.split(","),languages=l.split(","))
                    for i,n,f,c,l in db.execute("SELECT id,name,fa,cats,langs FROM channel")]
        paths = dict(db.execute("SELECT url,id FROM stream"))
    for line in (DATABASE.parent/"backups.tsv").read_text(encoding="utf8").splitlines():
        i, _, _, _, _, url = line.split("\t")
        paths.setdefault(url,i)
    packs = json.loads((TOOLS/"packs23.json").read_bytes())
    for r in json.loads((TOOLS/"daily22.json").read_bytes()) + sum(packs.values(), []):
        stations.append(dict(r, categories=r["cats"].split(","), languages=[r["lang"]]))
        paths[r["url"]] = r["id"]
    return stations,paths


def playlist(body):
    if re.search(r"^#EXT-X-(?:STREAM-INF|TARGETDURATION|KEY|SESSION-KEY):", body, re.I|re.M):
        return
    hint = None
    for line_no, raw in enumerate(body.splitlines(), 1):
        s = raw.strip()
        if not s:
            continue
        if s.upper().startswith("#EXTINF:") and len(s) <= 2048:
            hint = None
            boundary = re.match(r"""(?:[^"',]|"[^"]*"|'[^']*')*,""", s)
            if boundary:
                attrs = {k.lower():v for k,_,v in re.findall(
                    r"""(?:^|\s)(tvg-id|group-title|tvg-language)\s*=\s*(["'])(.*?)\2""",
                    s[:boundary.end()],re.I)}
                hint = dict(channel=attrs.get("tvg-id","").split("@")[0],
                            title=s[boundary.end():].strip()[:120],
                            group=attrs.get("group-title","")+" "+attrs.get("tvg-language",""))
        elif s.upper().startswith("#EXTGRP:") and hint:
            hint["group"] += s[8:80]
        else:
            if hint and accepted({"url":s}) and "//" not in urlsplit(s).path:
                yield line_no, dict(hint,url=s)
            hint = None


IRANI = "https://www.irani.live/live-channels/"


class ChannelButtons(HTMLParser):
    """Read public TV buttons only. Never follow player links or execute HTML."""
    def __init__(self):
        super().__init__()
        self.rows = []

    def handle_starttag(self, tag, attrs):
        if tag != "button" or len(self.rows) >= 512:
            return
        data = dict(attrs)
        title = (data.get("data-title") or "").removeprefix("پخش زنده ").strip()
        url = data.get("data-stream") or ""
        group = data.get("data-group") or ""
        slug = data.get("data-channel") or ""
        if not title or len(title)>100 or not re.fullmatch("[a-zA-Z0-9_-]{1,64}",slug):
            return
        if "radio" in (slug+group+url).lower() or "رادیو" in title:
            return
        if url.endswith(".m3u8") and accepted(dict(url=url)):
            self.rows.append((self.getpos()[0],dict(channel="",title=title,group="Iran directory",url=url)))


def directories(source):
    try:
        body = read(source)
        if source == IRANI:
            parser = ChannelButtons()
            parser.feed(body)
            parser.close()
            return parser.rows, None if parser.rows else "no TV buttons"
        if source in index26.JSON_LISTS.values():
            rows = list(index26.structured(body))
            return rows, None if rows else "no eligible JSON rows"
        if source == index26.FATV:
            rows = list(index26.persian_directory(body))
            return rows, None if rows else "no matching directory rows"
        if source == TWO_COLUMN:
            body = "\n".join("#EXTINF:-1,"+n+"\n"+u for n,u in
                              re.findall(r"^(GEM [^,\r\n]{1,80}),(https://[^\s,]+)\r?$",body,re.M))
        rows = list(playlist(body))[:6000]
        return rows, None if rows else "no eligible EXTINF"
    except Exception as e:
        return [],type(e).__name__


def analyze(data, stations, paths, lists):
    blocked = {r["channel"] for r in data["blocklist"]}
    blocked.update(c["id"] for c in data["channels"] if c["closed"] or c["is_nsfw"])
    forbidden = {r["url"] for r in data["streams"] if r["channel"] in blocked}
    ids = {r["id"] for r in stations}
    focus = {r["channel"] for r in data["feeds"] if set(r["languages"]) & {"fas","far","pes","prs","prd"}}
    names = defaultdict(set)
    for r in data["channels"]+stations:
        if GROUPS.intersection(r["categories"]) or "fas" in r.get("languages",[]):
            focus.add(r["id"])
        for title in [r["name"],r.get("fa",""),*r.get("alt_names",[])]:
            if len(key(title)) >= 3:
                names[key(title)].add(r["id"])
    hosts = {(i,urlsplit(u).hostname) for u,i in paths.items()}
    seen,found,counts = {},[],{}
    unidentified = 0
    for label,entries in lists:
        distinct = set()
        for number,row in entries:
            u = row["url"]
            if not accepted(row) or u in paths or u in forbidden or "//" in urlsplit(u).path:
                continue
            if label=="directory" and not row["channel"]:
                unidentified += 1
            title = row.get("title") or ""
            if len(title)>120 or re.search(r"[\x00-\x1f\u202a-\u202e\u2066-\u2069]|https?://",title,re.I):
                continue
            matches = names.get(key(title),set())
            # Some bilingual lists omit the ID and use local digits for sports services.
            alias = re.fullmatch(r"تلوبیون(?:ورزشی?|اسپرت)([123۱۲۳])",normalize(title)) if "تلوبیون" in title else None
            if alias:
                number = int(alias[1])
                if ("TelewebionSport"+("" if number==1 else str(number))+".ir") in blocked:
                    continue
            code = row["channel"] or ""
            if code in blocked or matches & blocked or (code and not re.fullmatch(r"[\w+.-]{1,90}",code)):
                continue
            if not (code in focus or matches & focus or review31.language_signal(row) or INTEREST.search(normalize(title+row.get("group","")))):
                continue
            candidate = code or (next(iter(matches)) if len(matches)==1 else "")
            host = urlsplit(u).hostname
            kind = ("conflict" if (code and matches and code not in matches) or len(matches)>1 else
                    "unassigned" if not candidate else "new" if candidate not in ids else
                    "same-host" if (candidate,host) in hosts else "alternate")
            uid = hashlib.sha256(u.encode()).hexdigest()[:24]
            distinct.add(uid)
            if uid in seen:
                r = seen[uid]
                if kind == "conflict" or (candidate and r["id"] and candidate != r["id"]):
                    r["kind"]="conflict"
                elif not r["id"] and candidate and r["kind"] != "conflict":
                    r.update(id=candidate,kind=kind)
                if label not in r["locations"] and len(r["locations"])<8:
                    r["locations"][label]=number
                continue
            item = dict(id=candidate,title=title,host=host,kind=kind,ref=uid,locations={label:number})
            seen[uid] = item
            found.append(item)
        counts[label]=len(distinct)
    # Attribute a route once per directory, even when several quality labels agree.
    yields = {label:dict(unique=0,shared=0,new=0,alternate=0) for label in counts}
    for row in found:
        places = row["locations"]
        for label in places:
            summary = yields[label]
            summary["unique" if len(places)==1 else "shared"] += 1
            if row["kind"] in ("new","alternate"):
                summary[row["kind"]] += 1
    return dict(unassignedScanned=unidentified,bySource=counts,sourceYield=yields,review=found)


def linked(index):
    # Review links to lists only. Never follow links from untrusted repository content.
    links = re.findall(r"https://raw\.githubusercontent\.com/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+/"
                       r"[A-Za-z0-9_./%+-]{1,230}\.m3u8?(?=[\s)\]<>\"']|$)",index,re.I)
    return sorted({s for s in links if ".." not in s and s not in DIRECTORIES.values()})[:30]


FREE_INDEX = "https://api.github.com/repos/Free-TV/IPTV/contents/playlists"
FREE_ROOT = "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlists/"


def country_lists(entries):
    # Resolve only the reviewed repository's flat playlist directory.
    extra = {}
    for row in entries:
        name = row.get("name","")
        if not re.fullmatch(r"playlist_[a-z0-9_-]{1,65}\.m3u8",name):
            continue
        url = FREE_ROOT + name
        if (row.get("type") == "file" and row.get("download_url") == url
                and url not in DIRECTORIES.values()):
            extra["Free-TV / "+name[9:-5]]=url
    return dict(sorted(extra.items())[:120])


def priorities(data, result):
    fa = {f["channel"] for f in data["feeds"] if "fas" in f["languages"]}
    sport = {c["id"] for c in data["channels"] if "sports" in c["categories"]}
    groups = defaultdict(set)
    for r in result["review"]:
        if r["kind"] not in ("new","alternate") or not r["id"]:
            continue
        i = r["id"]
        for tag, relevant in (("Persian", i in fa), ("sport", i in sport),
                              ("GEM",i.startswith("GEM")), ("NatGeo",i.startswith(("NationalGeographic","NatGeo")))):
            if relevant:
                groups[tag+"-"+r["kind"]].add(i)
    return {k:sorted(v) for k,v in sorted(groups.items())}


def changes(result, previous):
    """Compare like runs. Missing lists do not prove a channel is gone."""
    refs = sorted(r["ref"] for r in result["review"] if r["kind"] != "conflict")
    if not isinstance(previous, list) or not all(isinstance(s, str) and re.fullmatch("[0-9a-f]{24}",s)
                                                 for s in previous):
        return dict(baseline=False, observed=len(refs)), refs
    old, latest = set(previous), set(refs)
    return dict(baseline=True, observed=len(refs), added=sorted(latest-old),
                notObserved=sorted(old-latest)), refs


def weekly():
    leads = {}
    for url in dict.fromkeys("/".join(u.split("/")[:5]) for u in DIRECTORIES.values()
                             if u.startswith("https://raw.githubusercontent.com/")):
        try:
            links = linked(read(url+"/HEAD/README.md"))
            if links:
                leads[url]=links
        except (OSError,ValueError, http.client.HTTPException):
            continue
    return leads


if __name__ == "__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder",type=Path)
    parser.add_argument("--online",action="store_true")
    parser.add_argument("--weekly",action="store_true")
    parser.add_argument("--sample-public",action="store_true")
    parser.add_argument("--previous",type=Path)
    parser.add_argument("--out",type=Path,required=True)
    args=parser.parse_args()
    data,hashes=load(args.folder,False)
    lists=[("directory",list(enumerate(data["streams"],1)))]
    unavailable={}
    sources = dict(DIRECTORIES)
    sources.update(review31.LISTS)
    sources.update(index26.JSON_LISTS)
    sources["FaTv / reviewed public paths"] = index26.FATV
    sources["Irani Live / public TV buttons"] = IRANI
    if args.online:
        if args.weekly:
            try:
                sources.update(country_lists(json.loads(read(FREE_INDEX))))
            except (ValueError, OSError, http.client.HTTPException, AttributeError, TypeError) as exc:
                unavailable["Free-TV index"]=type(exc).__name__
            extra, errors = index26.expand(sources.values())
            sources.update(extra)
            unavailable.update(errors)
        with ThreadPoolExecutor(max_workers=5) as pool:
            for label,(rows,error) in zip(sources,pool.map(directories,sources.values())):
                if error:
                    unavailable[label]=error
                else:
                    lists.append((label,rows))
    stations, paths = catalog()
    result=analyze(data,stations,paths,lists)
    result["unassignedTV"] = global32.candidates(data,stations,paths)
    result.update(exports=hashes,errors=unavailable,sources=sources,priorities=priorities(data,result))
    if args.sample_public:
        from datetime import datetime, timezone
        result["publicReview"] = review31.sample_leads(result,lists,datetime.now(timezone.utc).toordinal())
    if args.weekly and args.online:
        result["linkedLists"]=weekly()
        repos, errors = index26.repositories()
        known = {"/".join(url.split("/")[3:5]).lower() for url in sources.values()
                 if url.startswith("https://raw.githubusercontent.com/")}
        result["repositoryLeads"] = [name for name in repos if name.lower() not in known]
        unavailable.update(errors)
    if args.previous:
        previous = None
        if args.previous.is_file() and args.previous.stat().st_size <= 2000000:
            try:
                previous = json.loads(args.previous.read_bytes())
            except ValueError:
                pass
        result["changes"], state = changes(result, previous)
        if state and len(state) <= 60000:
            args.previous.write_text(json.dumps(state), encoding="utf8")
    args.out.write_text(json.dumps(result,ensure_ascii=False,indent=2),encoding="utf8")
    print("Unassigned routes examined",result["unassignedScanned"],"unique leads",len(result["review"]),
          "source failures",len(unavailable))
