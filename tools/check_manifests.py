"""Optional host smoke check. Request only the first playlist for a small reviewed sample."""
import concurrent.futures
import http.client
import sqlite3
from pathlib import Path
from urllib.parse import urlsplit, urlunsplit

SAMPLE = ["IranInternational.uk", "BBCPersian.uk", "MBCPersia.ae", "VarzeshTV.ir",
          "IRIB1.ir", "IRIB2.ir", "IRIB3.ir", "IRIB4.ir", "Nasim.ir", "IRINN.ir",
          "IRIBMostanad.ir", "iFilmPersian.ir"]
HOSTS = {"hlspackager.akamaized.net", "vs-hls-pushb-ww.live.cf.md.bbci.co.uk",
         "hls.mbcpersia.live", "ncdn.telewebion.ir"}


def check(item):
    name, url = item
    parts = urlsplit(url)
    if parts.scheme != 'https' or parts.netloc not in HOSTS or not parts.path.endswith('.m3u8'):
        return name, "out of sample", False
    client = http.client.HTTPSConnection(parts.hostname, timeout=8)
    try:
        client.request("GET", parts.path, headers={"User-Agent": "KashiLive/0.3"})
        response = client.getresponse()
        if response.status in (301, 302, 307, 308) and parts.hostname == 'ncdn.telewebion.ir':
            target = urlsplit(response.getheader("Location", ""))
            if (target.scheme == 'https' and target.netloc.endswith('.telewebion.ir')
                    and target.netloc == target.hostname and target.path.endswith(parts.path)):
                client.close()
                client = http.client.HTTPSConnection(target.hostname, timeout=8)
                client.request("GET", urlunsplit(("", "", target.path, target.query, "")),
                               headers={"User-Agent": "KashiLive/0.3"})
                response = client.getresponse()
        valid = response.status == 200 and response.read(1024).lstrip().startswith(b"#EXTM3U")
        return name, response.status, valid
    except (OSError, http.client.HTTPException) as error:
        return name, type(error).__name__, False
    finally:
        client.close()


if __name__ == "__main__":
    asset = Path(__file__).resolve().parents[1] / "app/src/main/assets/catalog.db"
    db = sqlite3.connect(asset.as_uri() + "?mode=ro", uri=True)
    try:
        tasks = [(name, db.execute("SELECT url FROM stream WHERE id=? ORDER BY rank LIMIT 1",
                                   (name,)).fetchone()[0]) for name in SAMPLE]
    finally:
        db.close()
    with concurrent.futures.ThreadPoolExecutor(max_workers=2) as pool:
        for row in pool.map(check, tasks):
            print(*row)
