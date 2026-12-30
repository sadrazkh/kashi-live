"""Drive an opt-in debug probe on a dedicated Android emulator. No device media is copied."""
import argparse
import json
from pathlib import Path
import re
import subprocess
import time
import uuid

PACKAGE = "ir.kashi.live.probe"
GEM = "Food2 Fit Food Bollywood Classic Comedy Entertainment Junior Kids".split()


def read_report(text, run):
    lines = text.splitlines()
    if not lines or json.loads(lines[0]) != {"run": run}:
        return [], False
    rows = [json.loads(s) for s in lines[1:]]
    return (rows[:-1], True) if rows and rows[-1] == {"complete": True} else (rows, False)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", default="adb")
    parser.add_argument("--serial", required=True)
    parser.add_argument("--seconds", type=int, choices=(10,30,120,300,600), default=10)
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--mode", choices=("all", "primary", "backup", "recovery", "mirror", "quality", "software", "return"), default="backup")
    parser.add_argument("ids", nargs="*")
    args = parser.parse_args()
    ids = list(dict.fromkeys(args.ids or ["GEM"+part+".tr" for part in GEM]))
    if not re.fullmatch(r"emulator-\d{4,5}", args.serial):
        parser.error("Use a dedicated Android emulator")
    if len(ids) > 32 or any(not re.fullmatch(r"[A-Za-z0-9_.+-]{1,90}", i) for i in ids):
        parser.error("Expected at most 32 catalog IDs")

    def shell(*command, strict=True):
        return subprocess.run([args.adb, "-s", args.serial, "shell", *command], capture_output=True,
                              encoding="utf8", check=strict, timeout=30).stdout

    run = uuid.uuid4().hex
    shell("am", "force-stop", PACKAGE)
    try:
        start = shell("am", "start", "-W", "-n", PACKAGE+"/ir.kashi.live.ProbeActivity",
                      "--ei", "seconds", str(args.seconds), "--es", "stations", ",".join(ids), "--es", "run", run, "--es", "mode", args.mode)
        if "Status: ok" not in start:
            raise RuntimeError("Install the opt-in debug APK before testing")
        end = time.monotonic()+45+len(ids)*(args.seconds+25)*(5 if args.mode in ("all","backup","software") else 1)
        count = 0
        while time.monotonic()<end:
            time.sleep(3)
            raw = shell("run-as", PACKAGE, "cat", "files/probe.jsonl", strict=False)
            try:
                rows, done = read_report(raw, run)
            except json.JSONDecodeError:
                continue  # The last line may still be in flight.
            if len(rows) > count or done:
                args.out.write_text(json.dumps(dict(run=run, mode=args.mode, seconds=args.seconds, complete=done,
                                                    results=rows),indent=2),encoding="utf8")
                for row in rows[count:]:
                    print(row["id"], row["result"], row.get("errors",[]), flush=True)
                count = len(rows)
            if done:
                return int({r["id"] for r in rows} != set(ids) or
                           any(r["result"]!="verified" for r in rows))
            if not shell("pidof", PACKAGE, strict=False).strip():
                raise RuntimeError("Probe stopped before the report completed")
        raise TimeoutError("Probe deadline expired")
    finally:
        shell("am", "force-stop", PACKAGE, strict=False)


if __name__ == "__main__":
    raise SystemExit(main())
