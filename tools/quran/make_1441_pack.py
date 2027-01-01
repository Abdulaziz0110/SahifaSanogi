#!/usr/bin/env python3
"""1441-h. Madina mushafining 604 ta bet shrifti (King Fahd majmuasi, QCF V4) -> mushaf-1441.zip + mushaf-1441.json

Har bir shriftdan rangli tajvid qatlamlari (COLR/CPAL) va hinting olib tashlanadi: matn bosma nusxadagidek
bir rangda chiqadi, hajm deyarli ikki barobar kichrayadi. Zip deterministik (bir xil kirishdan bir xil bayt).
Workflow (android-build.yml, "mushaf-fonts" ishi) Release `mushaf-1441` yo'q bo'lsa shu skript bilan yasaydi.

Ishlatish:  python3 tools/quran/make_1441_pack.py CHIQISH_PAPKASI [KESH_PAPKASI]
"""
import hashlib
import json
import os
import sys
import time
import urllib.request
import zipfile

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import qcf1441  # noqa: E402

URL = "https://quran.com/fonts/quran/hafs/v4/colrv1/ttf/p{}.ttf"
PAGES = 604


def get(url):
    for attempt in range(6):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "SahifaSanogi-fonts/1.0"})
            with urllib.request.urlopen(req, timeout=90) as r:
                return r.read()
        except Exception as e:  # tarmoq uzilsa qayta urinadi
            if attempt == 5:
                raise
            print("  qayta urinish:", url, e)
            time.sleep(2 + attempt * 3)


def main():
    out_dir = sys.argv[1]
    cache = sys.argv[2] if len(sys.argv) > 2 else None
    os.makedirs(out_dir, exist_ok=True)
    zpath = os.path.join(out_dir, "mushaf-1441.zip")
    files = 0
    with zipfile.ZipFile(zpath, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as z:
        for p in range(1, PAGES + 1):
            mono_cached = os.path.join(cache, "v4mono", f"p{p}.ttf") if cache else None
            if mono_cached and os.path.exists(mono_cached):
                data = open(mono_cached, "rb").read()
            else:
                data = qcf1441.mono(get(URL.format(p)))
            qcf1441.advances(data)  # o'qiladigan shrift ekanini tekshiradi
            info = zipfile.ZipInfo(f"p{p}.ttf", date_time=(2025, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o644 << 16
            z.writestr(info, data, compresslevel=9)
            files += 1
            if p % 100 == 0:
                print("  bet", p)
    digest = hashlib.sha256(open(zpath, "rb").read()).hexdigest()
    size = os.path.getsize(zpath)
    manifest = {"sha256": digest, "size": size, "files": files, "edition": "1441",
                "source": "King Fahd Complex QCF V4 (quran.com), COLR/CPAL va hinting olib tashlangan"}
    with open(os.path.join(out_dir, "mushaf-1441.json"), "w") as f:
        json.dump(manifest, f)
    print("tayyor:", zpath, size, digest)


if __name__ == "__main__":
    main()
