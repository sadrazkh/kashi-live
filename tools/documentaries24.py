"""Reduce public XMLTV schedules to exact documentary IDs on the Actions runner."""
from contextlib import closing
from concurrent.futures import ThreadPoolExecutor
import gzip
import sqlite3
import xml.etree.ElementTree as ET

from build_catalog import DATABASE
from persian_feed import MAX_BYTES, encode
from static_feed import combine, fetch, packed, stamp

SOURCE = "https://dearbulut.github.io/iptv/epg/us.xml.gz"
EXPANDED = 96 * 1024 * 1024


# Archive codes and feed countries can differ, e.g. UK instead of GB.
COUNTRIES = ("us","ca","uk","de","in","fr","nl","es","br","ru","sg","ch","za")


def stations(country="us"):
    with closing(sqlite3.connect(DATABASE.as_uri()+"?mode=ro", uri=True)) as db:
        return {i:{name.casefold(), fa.casefold()} for i,name,fa in db.execute(
            """SELECT id,name,fa FROM channel WHERE country=?
            AND instr(','||cats||',', ',documentary,')
            """,(country.upper(),))}


def listings(stream, allowed, now, region="us"):
    parser = ET.XMLPullParser(("start","end"))
    root = None
    size = 0
    previous = b""
    while True:
        chunk = stream.read(65536)
        if not chunk:
            break
        if size == 0:
            chunk = chunk.replace(b'<!DOCTYPE tv SYSTEM "xmltv.dtd">', b'', 1)
        size += len(chunk)
        if size > EXPANDED or b"<!" in previous + chunk or b"\0" in chunk:
            raise ValueError("Unsupported XMLTV input")
        previous = chunk[-1:]
        parser.feed(chunk)
        for event, item in parser.read_events():
            if root is None:
                root = item
                if root.tag != "tv":
                    raise ValueError("Missing XMLTV root")
            if event != "end" or item.tag not in ("programme","channel"):
                continue
            channel = item.get("channel")
            if item.tag == "programme" and channel in allowed:
                a,b = (stamp(item.get(k,"")) for k in ("start","stop"))
                titles = [n for n in item.findall("title") if n.text]
                title = next((n.text for n in titles if n.get("lang","en").lower().split("-")[0] in ("en","eng")), "")
                if not title and titles and region != "us":
                    title = titles[0].text
                if a and b and b>now and a<now+48*3600 and title:
                    yield channel,a,b,title
            root.clear()
    parser.close()



def uk_events(page, slug, day):
    import html
    import re
    target = "https://www.natgeotv.com/uk/schedule/"+slug+"/"+day
    if slug not in UK or 'property="og:url" content="'+target+'"' not in page:
        raise ValueError("Unknown schedule edition")
    for block in page.split('class="acilia-schedule-event ')[1:]:
        head = block[:1500]
        timing = re.search(r'data-datetime-timestamp="(\d{10})"\s+data-end-timestamp="(\d{10})"',head)
        title = re.search(r"<h3\s*>([^<>]{1,256})</h3>",head)
        if timing and title:
            yield UK[slug], int(timing[1]), int(timing[2]), html.unescape(title[1])


UK = {"natgeo":"NationalGeographic.uk","natgeowild":"NationalGeographicWild.uk"}


def uk_feed(slug, now, download):
    from datetime import datetime, timezone
    day = datetime.fromtimestamp(now, timezone.utc).strftime("%Y%m%d")
    data = download("https://www.natgeotv.com/uk/schedule/"+slug+"/"+day, 1024*1024)
    return encode(uk_events(data.decode("utf8"),slug,day), {UK[slug]:set()}, now)

def extend(base, previous, now, download=fetch):
    import io
    groups = {code:stations(code) for code in COUNTRIES}
    allowed = {key:names for group in groups.values() for key,names in group.items()}
    inputs = []

    def regional(code):
        url = SOURCE.rsplit("/",1)[0]+"/"+code+".xml.gz"
        try:
            data = download(url, (16 if code=="us" else 4)*1024*1024)
            with gzip.GzipFile(fileobj=io.BytesIO(data)) as xml:
                return encode(listings(xml, groups[code], now, code), groups[code], now)
        except (ValueError, OSError, EOFError, ET.ParseError) as ex:
            print("Documentary update unavailable", code, type(ex).__name__)
            return b"<tv/>"

    with ThreadPoolExecutor(max_workers=3) as pool:
        inputs.extend(pool.map(regional, COUNTRIES))
    for slug, edition in UK.items():
        allowed[edition] = set()
        try:
            inputs.append(uk_feed(slug, now, download))
        except (ValueError, OSError, EOFError) as ex:
            print("UK schedule unavailable", edition, type(ex).__name__)
    if previous and len(previous) <= MAX_BYTES:
        inputs.append(previous)
    try:
        shows = ET.fromstring(combine(inputs, allowed, now, hours=48))
    except ValueError:
        return base
    root = ET.fromstring(gzip.decompress(base))
    root.extend(shows)
    out = packed(ET.tostring(root, encoding="utf-8", xml_declaration=True))
    print("Documentaries", len(shows), "programmes on", len({s.get("channel") for s in shows}),
          "services, extra compressed bytes", len(out)-len(base))
    return out if len(out) <= MAX_BYTES else base
