"""Reduce the public US schedule to exact documentary IDs on the Actions runner."""
from contextlib import closing
import gzip
import sqlite3
import xml.etree.ElementTree as ET

from build_catalog import DATABASE
from persian_feed import MAX_BYTES, encode
from static_feed import combine, fetch, packed, stamp

SOURCE = "https://dearbulut.github.io/iptv/epg/us.xml.gz"
EXPANDED = 96 * 1024 * 1024


def stations():
    with closing(sqlite3.connect(DATABASE.as_uri()+"?mode=ro", uri=True)) as db:
        return {i:{name.casefold(), fa.casefold()} for i,name,fa in db.execute(
            """SELECT id,name,fa FROM channel WHERE country='US'
            AND instr(','||cats||',', ',documentary,')
            AND instr(','||langs||',', ',eng,')""")}


def listings(stream, allowed, now):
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
                title = next((n.text for n in item.findall("title")
                              if n.get("lang","en").lower() in ("en","eng","en-us") and n.text), "")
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
    allowed = stations()
    inputs = []
    try:
        data = download(SOURCE, 16*1024*1024)
        with gzip.GzipFile(fileobj=io.BytesIO(data)) as xml:
            inputs.append(encode(listings(xml, allowed, now), allowed, now))
    except (ValueError, OSError, EOFError, ET.ParseError) as ex:
        print("Documentary update unavailable", type(ex).__name__)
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
