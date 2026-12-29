"""Review static broadcaster pages. Never open discovered playback links."""
import argparse
import concurrent.futures
import html
import http.client
import ipaddress
import json
import re
import socket
from pathlib import Path
from urllib.parse import urljoin, urlsplit

from build_catalog import accepted

# Reviewed page URLs from the pinned directory. Multiple editions may share a site.
PAGES = {
    "https://www.1tvmedia.com/": ["1TV.af"],
    "https://1tvpersian.com/": ["1TVPersian.ir"],
    "https://persianagroup.tv/": ["4Sports.fr", "Persiana1.fr", "PersianaBillboard.fr", "PersianaHD.fr", "PersianaMusic.fr", "PersianaSonnati.fr", "PersianaSports.fr"],
    "https://4turk.persiana.live/": ["4Turk.fr"],
    "https://amc.wns.live/": ["AMCTV.tr"],
    "https://amgtv.ca/": ["AMGTV.ca"],
    "https://www.arianatelevision.com/": ["ATNInternational.af", "ATNNational.af"],
    "https://ariananews.af/": ["ATNNews.af"],
    "https://abalfadhl.tv/": ["AbalfadhlTV.ir"],
    "https://www.afghannobel.com/": ["AfghanNobelMovies.ca", "AfghanNobelTV.ca"],
    "https://www.aionet.ir/": ["AioSport1.ir", "AioSport2.ir"],
    "https://www.arianaafgtv.com/": ["ArianaAfghanistanInternationalTV.us"],
    "https://asrtv.media/": ["AsrTV.af"],
    "https://www.avatelevision.ca/home": ["AvaTV.ca"],
    "https://ayenehmedia.org/": ["AyenehTV.ir"],
    "https://urmia.irib.ir/tv": ["AzerbaijanTV.ir"],
    "https://bahartv-af.com/": ["BaharTV.af"],
    "https://begum.ngo/": ["BegumTV.af"],
    "https://www.caltexmusic.com/tv/": ["CaltexTV.ir"],
    "https://chekad.tv/": ["ChekadTV.af"],
    "https://damactv.tv/": ["DamacPersian.ae"],
    "https://diaspora-tv.ch/": ["DiasporaTVSwitzerland.ch"],
    "https://didarglobal.tv/": ["DidarGlobalTV.us"],
    "https://www.didgah.tv/": ["DidgahTV.us"],
    "https://farsitv.us/": ["FarsiTV.us"],
    "https://www.gemgroup.tv/": ["GEM24B.tr", "GEMAZ.tr", "GEMAcademy.tr", "GEMCrypto.tr", "GEMDrama.tr", "GEMDramaPlus.tr", "GEMLatino.tr", "GEMMifa.tr", "GEMMifaPlus.tr", "GEMModernEconomy.tr", "GEMOnyx.tr", "GEMProperty.tr", "GEMRiver.tr", "GEMRiverPlus.tr", "GEMRubix.tr", "GEMRubixPlus.tr", "GEMSeries.tr", "GEMSeriesPlus.tr", "GEMTV.tr", "GEMTVPlus.tr", "GEMTravel.tr"],
    "https://www.glvtv.com/": ["GlobalLinkVision.us"],
    "https://guilan.irib.ir/tv": ["GuilanTV.ir"],
    "https://draliakbari.com/": ["HPTVPersian.ca"],
    "https://fa.haditv.co.uk/": ["HadiTV4.iq"],
    "https://en.haditv.co.uk/": ["HadiTV6.iq"],
    "https://hastitv.com/": ["HastiTV.uk"],
    "https://hausatv.com/": ["HausaTV.ir"],
    "https://healthmedia.tv/": ["HealthMediaTV.us"],
    "https://itctv.ca/": ["ITCTV.ca"],
    "https://www.iradios.ca/itv": ["ITVLife.ir", "ITVPersianMusic.ir", "iTVAfrobeatsMusic.ca", "iTVLatinMusic.ca", "iTVTurkishMusic.ca", "iTVUrbanMusic.ca"],
    "https://imamhusseintv.com/": ["ImamHusseinTV1Farsi.ir"],
    "https://iran620.com/": ["IranJewishTV.ir"],
    "https://tvitn.com/": ["IranTVNetwork.us"],
    "https://www.ieatv.com/": ["IraneAryaeeTV.ir"],
    "https://telewebion.com/live/jam": ["JamTV.ir"],
    "https://www.jjtvn.ir/": ["JameJamTV1.ir"],
    "https://javanan.com/": ["JavananTV.ir"],
    "https://www.khurshid.tv/": ["KhurshidTV.af"],
    "https://www.sakena.org/supporting-afghan-private-enterprises/tv-meraj.php": ["MerajTV.us"],
    "https://mihantv.com/iran-news/": ["MihanTV.us"],
    "https://www.nahaltv.ir/": ["NahalTV.ir"],
    "https://negahtv.com/": ["NegahTV.ir"],
    "https://pwoc.church/": ["OmidJavedan.us"],
    "https://www.parsilandtv.com/": ["PLTV.ir"],
    "https://parnian.tv/": ["ParnianTV.ca"],
    "https://www.persianbazaartv.com/": ["PersianBazaarTV.us"],
    "https://pfilm.wns.live/": ["PersianFilm.ir"],
    "https://persiantv1.com/": ["PersianTV1.ir"],
    "https://www.persianagroup.tv/": ["PersianaEmirates.fr", "PersianaSports2.fr", "PersianaSports3.fr", "PersianaSports4.fr"],
    "https://www.persianagroup.tv/live/persiana-two": ["PersianaTwo.fr"],
    "https://ecran-tv.com/": ["PrimaTV.ir"],
    "https://www.radioran.co.il/": ["RanTVIsrael.il"],
    "https://www.royaltimetv.com/": ["RoyalTimeTelevision.us"],
    "https://sadaehaqtv.com/": ["SadaEHaqTV.us"],
    "https://www.salaamtv.org/": ["SalaamTV.us", "SalamTV.ir"],
    "https://sepanj.wns.live/": ["SepanjTV.ir"],
    "https://shomatv.ir/": ["ShomaTV.ir"],
    "https://www.toosheh.org/": ["TooshehTV.us"],
    "https://www.toheed.live/": ["TowheedTV.ae"],
    "https://ir.voanews.com/": ["VoAPersian.us"],
    "https://www.watanemaatv.com/": ["WataneMaaTV.ca"],
    "https://www.zantvnetwork.com/": ["ZanTV.af"],
    "https://zanjan.irib.ir/tv": ["ZanjanTV.ir"],
}
MAX_PAGE = 768 * 1024
MAX_SITES = 90
PATH = re.compile(r"""(?:https?://|//|/)[a-zA-Z0-9./%_~:+-]{1,500}\.m3u8(?=['"\s<>]|$)""")
LINK = re.compile(r"""href\s*=\s*["']([^"']{1,256})["']""", re.I)
LIVE = re.compile(r"(?:^|/)(?:live(?:-tv|stream)?|watch(?:-live)?|online|پخش-زنده)/?$", re.I)


def allowed(host):
    addresses = socket.getaddrinfo(host, 443, type=socket.SOCK_STREAM)
    return bool(addresses) and all(ipaddress.ip_address(row[4][0]).is_global for row in addresses)


def read_page(url):
    target = urlsplit(url)
    if (target.scheme != "https" or target.hostname != target.netloc or target.query or target.fragment
            or not allowed(target.hostname)):
        raise ValueError("Unexpected page address")
    conn = http.client.HTTPSConnection(target.hostname, timeout=6)
    try:
        conn.request("GET", target.path or "/", headers={"Accept": "text/html", "User-Agent": "KashiLive/0.23 broadcaster page review"})
        r = conn.getresponse()
        if r.status != 200 or r.headers.get_content_type() != "text/html":
            raise ValueError("No static HTML")
        raw = r.read(MAX_PAGE + 1)
        if len(raw) > MAX_PAGE:
            raise ValueError("Oversize page")
        return raw.decode("utf8", "replace")
    finally:
        conn.close()


def inspect(url, body):
    urls = set()
    plain = html.unescape(body).replace("\\/", "/")
    for match in PATH.finditer(plain):
        # Avoid accepting just a suffix of a non-HTTPS or authenticated URL.
        if match.start() and plain[match.start()-1] not in "\"' \t\n=>":
            continue
        address = urljoin(url, match.group())
        if accepted(dict(url=address)) and len(urls) < 16:
            urls.add(address)
    page = None
    for link in LINK.findall(plain):
        child = urlsplit(urljoin(url, link))
        if (child.scheme == "https" and child.netloc == urlsplit(url).netloc and not child.query
                and not child.fragment and child.path.isascii() and LIVE.fullmatch(child.path)
                and child.geturl() != url):
            page = child.geturl()
            break
    return urls, page


def visit(url):
    row = dict(site=url, ids=PAGES[url], pages=0, manifests=[])
    try:
        urls, page = inspect(url, read_page(url))
        row.update(pages=1, manifests=sorted(urls))
        if page:
            more, _ = inspect(page, read_page(page))
            row.update(pages=2, manifests=sorted(urls | more))
    except (OSError, ValueError, http.client.HTTPException):
        row["incomplete"] = True
    return row


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("--output", type=Path, required=True)
    opt = cli.parse_args()
    if len(PAGES) > MAX_SITES:
        raise ValueError("Site limit exceeded")
    with concurrent.futures.ThreadPoolExecutor(max_workers=5) as pool:
        rows = list(pool.map(visit, PAGES))
    opt.output.write_text(json.dumps(rows, indent=2), encoding="utf8")
    print("Sites with static HTML", sum(r["pages"] > 0 for r in rows), "of", len(rows))
    print("Sites with candidate playlists", sum(bool(r["manifests"]) for r in rows))


if __name__ == "__main__":
    main()
