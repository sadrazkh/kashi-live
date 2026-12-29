"""Prepare the pinned Robolectric images before starting offline JVM tests."""
import hashlib
from http.client import HTTPException
import os
from pathlib import Path
import re
import time
from urllib.request import urlopen

ROOTS = ("https://repo.maven.apache.org/maven2",
         "https://maven-central.storage-download.googleapis.com/maven2")
ARTIFACT = "android-all-instrumented"


def valid(file, digest):
    if not file.is_file():
        return False
    with file.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest() == digest


def ensure(target, digest, fetch=urlopen, pause=time.sleep):
    if valid(target, digest):
        print("Verified cached", target.name)
        return
    version = target.name.removeprefix(ARTIFACT + "-").removesuffix(".jar")
    temp = target.with_suffix(".part")
    for attempt in range(6):
        if attempt:
            pause(2**attempt)
        root = ROOTS[attempt % len(ROOTS)]
        url = f"{root}/org/robolectric/{ARTIFACT}/{version}/{target.name}"
        try:
            print(f"Fetching {target.name}, attempt {attempt + 1}", flush=True)
            with fetch(url, timeout=50) as response, temp.open("wb") as sink:
                while block := response.read(1024 * 1024):
                    if sink.tell() + len(block) > 250_000_000:
                        raise ValueError("Unexpected Android image size")
                    sink.write(block)
            if not valid(temp, digest):
                raise ValueError("Robolectric image checksum mismatch")
            temp.replace(target)
            return
        except (OSError, ValueError, EOFError, HTTPException) as error:
            print(error, flush=True)
            if attempt == 5:
                raise
        finally:
            temp.unlink(missing_ok=True)


if __name__ == "__main__":
    directory = Path(os.environ["ROBOLECTRIC_JARS"])
    directory.mkdir(parents=True, exist_ok=True)
    manifest = Path(__file__).with_suffix(".sha256").read_text().splitlines()
    if len(manifest) != 4:
        raise ValueError("Expected four Android images")
    for line in manifest:
        sha, name = line.split()
        if not re.fullmatch(r"android-all-instrumented-[0-9a-z.-]+[.]jar", name):
            raise ValueError("Bad artifact name")
        ensure(directory / name, sha)
