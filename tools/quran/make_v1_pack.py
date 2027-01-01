#!/usr/bin/env python3
"""
QCF V1 bet shriftlari to'plamini yasaydi (CI'da, mushaf-v1 Release hali yo'q bo'lsa).

  python3 tools/quran/make_v1_pack.py OUT_DIR

Natija: OUT_DIR/mushaf-v1.zip va OUT_DIR/mushaf-v1.json ({"sha256","size","files"}).
Shriftlar quran.com'dan olinadi (King Fahd Complex, QCF V1, 1405-h. Madina mushafi).
"""
import hashlib
import json
import os
import sys
import time
import urllib.request
import zipfile

URL = "https://quran.com/fonts/quran/hafs/v1/ttf/p{}.ttf"
PAGES = 604


def fetch(url, tries=5):
    last = None
    for i in range(tries):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "SahifaSanogi-CI"})
            with urllib.request.urlopen(req, timeout=60) as r:
                data = r.read()
            if len(data) < 10_000 or data[:4] not in (b"\x00\x01\x00\x00", b"OTTO", b"true"):
                raise ValueError("shrift emas: %s (%d bayt)" % (url, len(data)))
            return data
        except Exception as e:  # noqa: BLE001 - tarmoq xatosida qayta urinamiz
            last = e
            time.sleep(2 + i * 3)
    raise SystemExit("yuklab bo'lmadi: %s — %s" % (url, last))


def main():
    out = sys.argv[1] if len(sys.argv) > 1 else "build/v1pack"
    os.makedirs(out, exist_ok=True)
    zpath = os.path.join(out, "mushaf-v1.zip")
    with zipfile.ZipFile(zpath, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for p in range(1, PAGES + 1):
            data = fetch(URL.format(p))
            info = zipfile.ZipInfo("p%d.ttf" % p, date_time=(2027, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            z.writestr(info, data)
            if p % 50 == 0:
                print("bet", p, flush=True)
    h = hashlib.sha256()
    with open(zpath, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    manifest = {"sha256": h.hexdigest(), "size": os.path.getsize(zpath), "files": PAGES}
    with open(os.path.join(out, "mushaf-v1.json"), "w") as f:
        json.dump(manifest, f)
    print(json.dumps(manifest))


if __name__ == "__main__":
    main()
