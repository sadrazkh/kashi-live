"""Build the bundled read-only SQLite catalog. No network access unless --fetch is used."""
import argparse
import collections
import contextlib
import hashlib
import json
import pathlib
import re
import sqlite3
import tempfile
import unicodedata
import urllib.parse
import urllib.request

TOOLS = pathlib.Path(__file__).resolve().parent
DATABASE = TOOLS.parent / "app/src/main/assets/catalog.db"
BASE = "https://iptv-org.github.io/api/"
FILES = ("channels", "feeds", "streams", "blocklist")
# Scope local IDs to the directory we checked for conflicts and exclusions.
SNAPSHOT = {
    BASE + "channels.json": "00fbfe63e6df330dbf46e70e789da68e782ac74af296fc56a86edd2b56a44940",
    BASE + "feeds.json": "088292e8a9bdc3b6e5f64333bc844496f12348da7b9e5ec5b312f6227db704bb",
    BASE + "blocklist.json": "0dba94fdd0bea6ab7035c753718dbe3622d4b4b64710c0885b60df9e1f03a9e7",
    BASE + "streams.json": "915853fb6bc9ecb01a07dc3a4af0831e9f485bc8ed8e9f66f9d2e04d5765d579",
}
FOLD = str.maketrans("يىكآأإ٠١٢٣٤٥٦٧٨٩۰۱۲۳۴۵۶۷۸۹", "ییکااا01234567890123456789")
DDL = """
PRAGMA page_size=4096;
PRAGMA user_version=1;
CREATE TABLE channel(
    id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, fa TEXT NOT NULL, country TEXT NOT NULL,
    langs TEXT NOT NULL, cats TEXT NOT NULL, priority INTEGER NOT NULL
) WITHOUT ROWID;
CREATE INDEX priority_index ON channel(priority DESC,id);
CREATE TABLE term(
    k TEXT NOT NULL, id TEXT NOT NULL, kind INTEGER NOT NULL, PRIMARY KEY(k,id)
) WITHOUT ROWID;
CREATE TABLE stream(
    id TEXT NOT NULL, url TEXT NOT NULL, feed TEXT NOT NULL, lang TEXT NOT NULL,
    quality TEXT NOT NULL, rank INTEGER NOT NULL
);
CREATE INDEX stream_index ON stream(id,rank);
CREATE TABLE provenance(source TEXT PRIMARY KEY, sha256 TEXT NOT NULL) WITHOUT ROWID;
"""


def normalize(text):
    text = unicodedata.normalize("NFKC", text).lower().translate(FOLD)
    return "".join(c for c in text if (c.isalnum() or c == "+") and c != "ـ")


def labels():
    result = {}
    for line in (TOOLS / "aliases.txt").read_text(encoding="utf-8-sig").splitlines():
        if line.strip():
            key, *names = line.split("|")
            if key in result or not names:
                raise ValueError(f"Bad alias entry {key}")
            result[key] = names
    return result


def keys(names):
    out = {}
    for name in names:
        words = name.split()
        for start in range(min(len(words), 8)):
            key = normalize("".join(words[start:]))
            if start == 0 and key:
                out[key] = 0
            elif len(key) > 1:
                out.setdefault(key, 1)
    return out


def accepted(s):
    """Keep simple direct manifest URLs and no client-specific playback requirements."""
    if s.get("referrer") or s.get("user_agent"):
        return False
    url = s.get("url")
    if not isinstance(url, str) or not url.startswith("https://") or len(url) > 1024:
        return False
    if any(c.isspace() or ord(c) < 32 or ord(c) == 127 for c in url):
        return False
    try:
        u = urllib.parse.urlsplit(url)
        host = u.hostname or ""
        if u.port not in (443, None) or u.username is not None or u.query or u.fragment:
            return False
    except ValueError:
        return False
    if len(host) > 253 or not re.fullmatch(
        r"(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}", host
    ):
        return False
    if any(host == x or host.endswith("." + x) for x in (
        "local", "internal", "localhost", "jmp2.uk", "freem3u.xyz", "raw.githubusercontent.com",
        "playstop.me", "dev-live.livetvstream.co.uk", "youtube.com", "youtu.be",
    )):
        return False
    path = urllib.parse.unquote(u.path).lower()
    if any(c in path for c in "\r\n\x00") or any(part in (".", "..") for part in path.split("/")):
        return False
    if re.search(r"(?:token|auth|secret|signature|password|hdnts|hdnea|key)=|[a-z0-9]{64,}|[\\?#]", path):
        return False
    return u.path.lower().endswith((".m3u8", ".mpd"))


def preference(s, website):
    host = urllib.parse.urlsplit(s["url"]).hostname
    domain = (urllib.parse.urlsplit(website or "").hostname or "").removeprefix("www.")
    preferred = (domain and (host == domain or host.endswith("." + domain))) or host.endswith(
        (".trt.com.tr", ".bbci.co.uk", ".getaj.net", ".france24.com", ".telewebion.ir"))
    return (not preferred, "Geo-blocked" in s["labels"], "Not 24/7" in s["labels"],
            s["url"].lower().endswith(".mpd"), s["url"])


def load(folder, fetch):
    data, hashes = {}, {}
    for name in FILES:
        path = folder / (name + ".json")
        if fetch:
            folder.mkdir(parents=True, exist_ok=True)
            with urllib.request.urlopen(BASE + path.name, timeout=60) as res:
                if urllib.parse.urlsplit(res.url).scheme != "https":
                    raise ValueError(f"Refusing insecure redirect for {path.name}")
                size_limit = 64 * 1024 * 1024
                raw = res.read(size_limit + 1)
                if len(raw) > size_limit:
                    raise ValueError(f"Export exceeds 64 MiB: {path.name}")
        else:
            raw = path.read_bytes()
        data[name] = json.loads(raw)
        if not isinstance(data[name], list) or not data[name]:
            raise ValueError(f"Empty or invalid data in {path.name}")
        hashes[BASE + path.name] = hashlib.sha256(raw).hexdigest()
        if fetch:
            path.write_bytes(raw)
    return data, hashes


def add_satellites(data, hashes, approved):
    """Add the reviewed Persian supplement to the pinned directory before filtering."""
    raw = (TOOLS / "reviewed9.json").read_bytes()
    entries = json.loads(raw)
    extra = (TOOLS / "persian10.json").read_bytes()
    additions = json.loads(extra)
    excluded = {row["channel"] for row in data["blocklist"]}
    excluded.update(c["id"] for c in data["channels"] if c["closed"] or c["is_nsfw"])
    if all(row["id"] not in excluded and (approved is None or (row["id"], row["url"]) in approved)
           for row in entries):
        hashes["supplement"] = hashlib.sha256(raw).hexdigest()
    stations = {c["id"]: c for c in data["channels"]}
    main = {f["channel"]: f for f in data["feeds"] if f["is_main"]}
    if all(r["id"] not in excluded and (approved is None or (r["id"], r["url"]) in approved)
           for r in additions):
        hashes["persian10"] = hashlib.sha256(extra).hexdigest()
    latest = (TOOLS / "persian11.json").read_bytes()
    current = json.loads(latest)
    if all(r["id"] not in excluded and (approved is None or (r["id"], r["url"]) in approved)
           for r in current):
        hashes["persian11"] = hashlib.sha256(latest).hexdigest()
    candidates = (TOOLS / "candidates14.json").read_bytes()
    reviewed = json.loads(candidates)
    if all(r["id"] not in excluded and (approved is None or (r["id"], r["url"]) in approved)
           for r in reviewed):
        hashes["persian14"] = hashlib.sha256(candidates).hexdigest()
    sport_data = (TOOLS / "sports16.json").read_bytes()
    sports = json.loads(sport_data)
    if all(r["id"] not in excluded and (approved is None or (r["id"], r["url"]) in approved)
           for r in sports):
        hashes["sports16"] = hashlib.sha256(sport_data).hexdigest()
    free_data = (TOOLS / "free17.json").read_bytes()
    free = json.loads(free_data)
    if all(r["id"] not in excluded and (approved is None or (r["id"], r["url"]) in approved)
           for r in free):
        hashes["free17"] = hashlib.sha256(free_data).hexdigest()
    extra_data = (TOOLS / "free18.json").read_bytes()
    extra = json.loads(extra_data)
    if all(r["id"] not in excluded and (approved is None or (r["id"], r["url"]) in approved)
           for r in extra):
        hashes["free18"] = hashlib.sha256(extra_data).hexdigest()
    updates = []
    for source in ("farsi21", "sports21", "free21", "farsi22", "sports22", "free22", "supplement23", "dari23b", "farsi23", "sports23", "sports24", "farsi24", "routes25", "sport25", "gem26", "farsi26", "sport26", "gem27", "farsi27", "sport27", "farsi28", "sport28", "farsi29", "sport29", "farsi30", "gem30", "sport30", "nature31", "farsi32", "sports32", "global32"):
        payload = (TOOLS / (source + ".json")).read_bytes()
        rows = json.loads(payload)
        if all(r["id"] not in excluded and (approved is None or (r["id"], r["url"]) in approved)
               for r in rows):
            hashes[source] = hashlib.sha256(payload).hexdigest()
        updates.extend(rows)
    primaries = [r for r in updates if not r.get("alternate")]
    if len({r["id"] for r in primaries}) != len(primaries) or len({r["url"] for r in updates}) != len(updates):
        raise ValueError("Duplicate station or URL in catalog supplements")
    data["local_labels"] = {r["id"]: [r["fa"]] for r in updates if not r.get("alternate")}
    # Add the Persian search label without changing the English audio metadata.
    for row in updates:
        if row["id"] in {"Stadium.us","beINSPORTSXTRAenEspanol.us","LacrosseTV.us",
                         "PFLMMA.us","WildEarth.za","WildTV.ca","TheExplorers.ru","TopGear.uk","RallyTV.us","AmuTV.us"}:
            data["local_labels"][row["id"]] = [row["fa"]]
    for row in entries + additions + current + reviewed + sports + free + extra + updates:
        i = row["id"]
        if i in excluded:
            continue
        if not accepted(row):
            raise ValueError(f"Invalid satellite manifest for {i}")
        if i not in stations:
            stations[i] = dict(id=i, name=row["name"], country=row["country"],
                               categories=row["cats"].split(","), alt_names=[], is_nsfw=False, closed=None)
            main[i] = dict(channel=i, id="Main", is_main=True, languages=[row.get("lang", "fas")] + row.get("also",[]))
            data["channels"].append(stations[i])
            data["feeds"].append(main[i])
        else:
            # The directory uses the legacy Persian code for Persiana China.
            feed = main[i]
            feed["languages"] = ["fas" if lang == "far" else lang for lang in feed["languages"]]
            # The broadcaster identifies its news feed as Persian (docs/FARSI21.md).
            if i == "ImanTV.us":
                feed["languages"] = ["prd", "pus"]
            if i == "IsraelParsTV.il":
                feed["languages"] = ["fas"]
            if not stations[i]["categories"]:
                stations[i]["categories"] = row["cats"].split(",")
        data["streams"].append(dict(channel=i, feed=None, labels=[], url=row["url"],
                                    alternate=row.get("alternate", False)))


def populate(db, data, hashes, approved=None):
    db.executescript(DDL)
    db.executemany("INSERT INTO provenance VALUES(?,?)", sorted(hashes.items()))
    blocked = {r["channel"] for r in data["blocklist"]}
    stations = {c["id"]: c for c in data["channels"] if not c["is_nsfw"] and not c["closed"]
                and c["id"] not in blocked}
    feeds, main = {}, {}
    for f in data["feeds"]:
        feeds[f["channel"], f["id"]] = f
        if f["is_main"]:
            main[f["channel"]] = f
    grouped = collections.defaultdict(dict)
    for s in data["streams"]:
        i = s["channel"]
        if i not in stations or not accepted(s):
            continue
        if approved is not None and (i, s["url"]) not in approved:
            continue
        grouped[i].setdefault(s["url"], s)
    aliases = labels()
    priority = {key: 10000 - j for j, key in enumerate(aliases)}
    for key, names in data.get("local_labels", {}).items():
        aliases.setdefault(key, names)
    for i, sources in sorted(grouped.items()):
        c = stations[i]
        languages = set()
        variants = []
        for s in sources.values():
            f = feeds.get((i, s["feed"])) if s["feed"] else main.get(i)
            langs = f["languages"] if f else []
            languages.update(langs)
            lang = langs[0] if langs else ""
            feed = f["id"] if f else s["feed"] or ""
            order = (s.get("alternate", False), lang != "fas", not (f and f["is_main"]), lang != "eng",
                     *preference(s, c.get("website")))
            variants.append((order, s["url"], feed, lang, s.get("quality") or ""))
        for rank, (_, url, feed, lang, quality) in enumerate(sorted(variants)):
            db.execute("INSERT INTO stream VALUES(?,?,?,?,?,?)", (i, url, feed, lang, quality, rank))
        extra = aliases.get(i, [])
        fa = extra[0] if extra else ""
        score = priority.get(i, 1000 if "fas" in languages else 0)
        if i in {"NRTSport.iq", "WomensSportsNetwork.us", "eSportsMaxTV.ve", "etvNewsSport.za"}:
            c["categories"] = sorted(set(c["categories"]) | {"sports"})
        if i == "IRIBMostanad.ir":
            c["categories"] = sorted(set(c["categories"]) | {"documentary"})
        db.execute("INSERT INTO channel VALUES(?,?,?,?,?,?,?)", (
            i, c["name"], fa, c["country"], ",".join(sorted(languages)), ",".join(sorted(c["categories"])), score))
        names = [c["name"]] + c["alt_names"] + extra
        db.executemany("INSERT INTO term VALUES(?,?,?)",
                       [(k, i, v) for k, v in sorted(keys(names).items())])
    if not grouped:
        raise ValueError("No compatible streams found")
    db.commit()
    db.execute("VACUUM")
    if db.execute("PRAGMA integrity_check").fetchone()[0] != "ok":
        raise ValueError("SQLite integrity check failed")
    for tbl in ("channel", "stream", "term"):
        print(tbl, db.execute(f"SELECT count(*) FROM {tbl}").fetchone()[0])
    print("Persian language", db.execute("SELECT count(*) FROM channel WHERE langs LIKE '%fas%'").fetchone()[0])
    print("Persian display name", db.execute("SELECT count(*) FROM channel WHERE fa <> ''").fetchone()[0])


def verify_inputs(path, hashes):
    """Refuse a pinned rebuild if upstream input bytes changed."""
    with contextlib.closing(sqlite3.connect(path.resolve().as_uri() + "?mode=ro", uri=True)) as db:
        expected = dict(db.execute("SELECT source,sha256 FROM provenance"))
    if expected != hashes:
        changed = sorted(x for x in set(expected) | set(hashes) if expected.get(x) != hashes.get(x))
        raise ValueError("Source digest mismatch: " + ", ".join(changed))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("folder", type=pathlib.Path, help="Local directory of the four upstream JSON exports")
    parser.add_argument("--out", type=pathlib.Path, default=DATABASE)
    parser.add_argument("--fetch", action="store_true", help="Download fresh public metadata to folder")
    parser.add_argument("--approved", type=pathlib.Path, help="Optional reviewed channel ID and exact URL pairs, TSV")
    parser.add_argument("--verify-inputs", type=pathlib.Path, help="Require the same metadata digests as an existing catalog")
    args = parser.parse_args()
    approved = None
    if args.approved:
        approved = set()
        for number, row in enumerate(args.approved.read_text(encoding="utf-8-sig").splitlines(), start=1):
            if not row.strip():
                continue
            fields = row.split("\t")
            if len(fields) != 2 or not fields[0] or not accepted({"url": fields[1]}):
                parser.error(f"Invalid reviewed pair at line {number}")
            approved.add(tuple(fields))
    data, hashes = load(args.folder, args.fetch)
    # Two reviewed additions from the next directory export. Never apply to a fresh directory.
    # Supplement SHA-256 98007b924203059fa1802a6eca8d1138d0f27f25734e6cec3f0fff091e63c1ae
    if hashes[BASE + "streams.json"] == SNAPSHOT[BASE + "streams.json"]:
        data["streams"].extend(json.loads((TOOLS / "reviewed8.json").read_text(encoding="utf8")))
    if hashes == SNAPSHOT:
        add_satellites(data, hashes, approved)
    if args.verify_inputs:
        verify_inputs(args.verify_inputs, hashes)
    args.out.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(dir=args.out.parent) as tmp:
        path = pathlib.Path(tmp) / "new.db"
        db = sqlite3.connect(path)
        try:
            populate(db, data, hashes, approved)
        finally:
            db.close()
        path.replace(args.out)


if __name__ == "__main__":
    main()
