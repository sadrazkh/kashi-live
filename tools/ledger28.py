"""Compact history of reviewed manifest checks. Runs only on the development host or CI."""
import argparse
import json
from datetime import datetime
from pathlib import Path
import re
import sqlite3
from contextlib import closing
from build_catalog import DATABASE

MAX_ROWS = 2048
MAX_BYTES = 2_000_000


def provider(host):
    if host in ("cp12.adabmedia.com", "cp13.adabmedia.com"):
        return "adabmedia.com"
    if host.endswith(".telewebion.ir"):
        return "telewebion.ir"
    return host


def update(state, report):
    when = datetime.fromisoformat(report["utc"])
    if when.tzinfo is None:
        raise ValueError("Timezone required")
    stamp = int(when.timestamp())
    for group in ["samples","reviewOnly"]:
        for row in report.get(group, []):
            key = row["ref"]
            if not re.fullmatch(r"[a-f0-9]{24}",key):
                raise ValueError("Expected a route fingerprint")
            record = state.setdefault(key,dict(firstSeen=stamp,passed=0,failed=0))
            if record.get("lastSeen",0) >= stamp:
                continue
            ok = row["advanced"] is True
            record["passed" if ok else "failed"] += 1
            record.update(id=row["id"],host=row["host"],provider=provider(row["host"]),
                          reviewOnly=group=="reviewOnly",lastSeen=stamp,
                          advertised=row.get("advertised",{}))
            windows = {}
            for hours in (24,168,720):
                sample = row.get(f"window{hours}h",{})
                passed, total = sample.get("advancing"),sample.get("observed")
                if type(passed) is int and type(total) is int and 0<=passed<=total<=hours//12:
                    windows[str(hours)] = [passed,total]
            if windows:
                record["advancementWindows"] = windows
            if ok:
                record["lastAdvance"] = stamp
                record.pop("failure",None)
            else:
                errors = [row[k] for k in ("first","second") if isinstance(row.get(k),str)]
                reason = errors[-1] if errors else "sequence did not advance"
                record["failure"] = reason if re.fullmatch(r"[a-zA-Z0-9 ]{1,60}",reason) else "check failed"
    return dict(sorted(state.items(),key=lambda item:item[1]["lastSeen"],reverse=True)[:MAX_ROWS])


def describe(state):
    with closing(sqlite3.connect(DATABASE.as_uri()+"?mode=ro",uri=True)) as db:
        labels = {i:dict(name=n,fa=f,languages=l.split(",") if l else [],country=c)
                  for i,n,f,l,c in db.execute("SELECT id,name,fa,langs,country FROM channel")}
    for row in state.values():
        row["station"] = labels.get(row["id"],{})


def device_sample(result):
    """Keep a bounded diagnostic record without device IDs, paths or exception messages."""
    info = {}
    for key in ("api","firstFrameMs","maxFrameGapMs","renderedAfterFirst","stalls","seconds"):
        value = result.get(key)
        if type(value) is int and -1<=value<=10_000_000:
            info[key] = value
    for key,pattern in (("codec",r"video/[a-zA-Z0-9.-]{1,35}"),("decoder",r"[a-zA-Z0-9._-]{1,90}")):
        value = result.get(key)
        if isinstance(value,str) and re.fullmatch(pattern,value):
            info[key] = value
    if type(result.get("frameOnly")) is bool:
        info["frameOnly"] = result["frameOnly"]
    for key,pattern in (("audio",r"[a-zA-Z]{2,3}(-[a-zA-Z0-9]{2,8})?"),
                        ("subtitles",r"[a-zA-Z]{2,3}(-[a-zA-Z0-9]{2,8})?"),
                        ("errors",r"ERROR_CODE_[A-Z_0-9]{1,64}")):
        values = result.get(key)
        if isinstance(values,list):
            info[key] = [v for v in values if isinstance(v,str) and re.fullmatch(pattern,v)][:8]
    return info


def merge_probe(state,probe,stamp):
    """Require a unique route. Never guess which variant a device tested."""
    if not probe.get("complete") or probe.get("mode") not in {"primary","backup","all"}:
        return
    for result in probe["results"]:
        if not result.get("host") or result.get("recovery"):
            continue
        matches = [row for row in state.values() if row["id"] == result["id"]
                   and row["host"] == result["host"] and not row["reviewOnly"]]
        if len(matches) != 1:
            continue
        row = matches[0]
        if stamp <= row.get("lastProbe",0):
            continue
        if result.get("result") not in {"verified","timeout","unconfirmed","stalled","error","audio only"}:
            continue
        row["device"] = device_sample(result)
        row["lastProbe"] = stamp
        row["probeResult"] = result["result"]
        if result["result"]=="verified":
            row["lastPlayback"] = stamp
            row["decodedSize"] = [result["width"],result["height"]]


def main():
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("report",type=Path)
    cli.add_argument("ledger",type=Path)
    cli.add_argument("--probe",type=Path,action="append",default=[])
    args = cli.parse_args()
    state = {}
    if args.ledger.exists() and args.ledger.stat().st_size <= MAX_BYTES:
        try:
            old = json.loads(args.ledger.read_bytes())
            if isinstance(old,dict) and all(isinstance(v,dict) and type(v.get("lastSeen")) is int
                                           for v in old.values()):
                state = old
        except ValueError:
            pass
    state = update(state,json.loads(args.report.read_bytes()))
    describe(state)
    for probe in args.probe:
        merge_probe(state,json.loads(probe.read_bytes()),int(probe.stat().st_mtime))
    raw = json.dumps(state,separators=(",",":")).encode()
    if len(raw)>MAX_BYTES:
        raise ValueError("Ledger exceeds size limit")
    tmp = args.ledger.with_suffix(".tmp")
    tmp.write_bytes(raw)
    tmp.replace(args.ledger)
    print(len(state),"reviewed route fingerprints")


if __name__=="__main__":
    main()
