#!/usr/bin/env python3
"""Ilova shriftlari (SIL Open Font License, https://fonts.google.com) -> app/src/main/res/font

- Matn: Manrope (oddiy, yirik sarlavhalarda ham aniq).
- Sarlavha va sonlar: Literata (kitob shrifti — mushaf betlarining raqamlari kabi).
Raqamlar bir xil enli (tabular) qilinadi: ustunlardagi sonlar tekis turadi.
Faqat lotin harflari va kerakli belgilar qoldiriladi (o'zbek lotin yozuvi uchun ' oddiy apostrof).

Ishlatish: FONTS=/papka python3 tools/gen_fonts.py   (papkada Manrope[wght].ttf va Literata[opsz,wght].ttf)
"""
import os
import sys
from fontTools.ttLib import TTFont
from fontTools.varLib import instancer
from fontTools.subset import Options, Subsetter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.environ.get("FONTS", "/home/claude/work/fonts")
OUT = os.path.join(ROOT, "app", "src", "main", "res", "font")

FONTS = {
    "sahifa_text": ("manrope_Manrope[wght].ttf", {"wght": 520}),
    "sahifa_text_medium": ("manrope_Manrope[wght].ttf", {"wght": 640}),
    "sahifa_text_bold": ("manrope_Manrope[wght].ttf", {"wght": 780}),
    "sahifa_serif": ("literata_Literata[opsz,wght].ttf", {"wght": 560, "opsz": 24}),
    "sahifa_serif_bold": ("literata_Literata[opsz,wght].ttf", {"wght": 700, "opsz": 36}),
}

TEXT = (
    "".join(chr(c) for c in range(0x20, 0x7F))
    + "«»–—‘’“”…·•№×÷±°²³½¼¾€‹›‰"
    + "ÀÁÂÄÇÈÉÊËÌÍÎÏÑÒÓÔÖÙÚÛÜàáâäçèéêëìíîïñòóôöùúûüŞşĞğİıÇçÖöÜü"
    + "\u00a0\u2009\u202f"
)


def tabular(font, features=("tnum", "lnum")):
    """Raqamlarni tnum/lnum o'rnini bosuvchi glifga to'g'ridan-to'g'ri bog'laydi (xususiyat yoqilmasa ham)."""
    if "GSUB" not in font:
        return
    gsub = font["GSUB"].table
    mapping = {}
    for tag in features:
        for fr in gsub.FeatureList.FeatureRecord:
            if fr.FeatureTag != tag:
                continue
            for li in fr.Feature.LookupListIndex:
                lk = gsub.LookupList.Lookup[li]
                for st in lk.SubTable:
                    if lk.LookupType == 7:
                        st = st.ExtSubTable
                    if hasattr(st, "mapping"):
                        for a, b in st.mapping.items():
                            mapping[a] = mapping.get(b, b) if a not in mapping else mapping[a]
                            # zanjir: oldingi almashtirish ham qo'llanadi
        # keyingi xususiyat oldingisining natijasiga qo'llanadi
    cmap = font.getBestCmap()
    for d in "0123456789":
        g = cmap.get(ord(d))
        if g is None:
            continue
        tgt = g
        for _ in range(3):
            if tgt in mapping and mapping[tgt] != tgt:
                tgt = mapping[tgt]
            else:
                break
        if tgt != g:
            for sub in font["cmap"].tables:
                if sub.isUnicode() and ord(d) in sub.cmap:
                    sub.cmap[ord(d)] = tgt


def main():
    os.makedirs(OUT, exist_ok=True)
    for name, (src, axes) in FONTS.items():
        f = TTFont(os.path.join(SRC, src))
        f = instancer.instantiateVariableFont(f, axes, inplace=False, updateFontNames=False)
        tabular(f)
        opts = Options()
        opts.layout_features = ["kern", "liga", "calt", "ccmp", "locl", "mark", "mkmk"]
        opts.name_IDs = ["*"]
        opts.notdef_outline = True
        opts.hinting = False
        sub = Subsetter(opts)
        sub.populate(text=TEXT)
        sub.subset(f)
        path = os.path.join(OUT, name + ".ttf")
        f.save(path)
        # tekshiruv: hamma kerakli belgi bor, raqamlar bir xil enli
        t = TTFont(path)
        cm = t.getBestCmap()
        miss = [c for c in TEXT if ord(c) not in cm and c not in "\u2009\u202f"]
        widths = {t["hmtx"][cm[ord(d)]][0] for d in "0123456789"}
        status = "OK" if not miss and len(widths) == 1 else f"XATO yo'q={miss} raqam_enlari={sorted(widths)}"
        print(f"{name}.ttf {os.path.getsize(path)//1024} KB {status}")
        if status != "OK":
            sys.exit(1)


if __name__ == "__main__":
    main()
