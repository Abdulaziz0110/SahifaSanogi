#!/usr/bin/env python3
"""Ilova qiyofasi: ranglar bitta manbadan -> res/values*/colors.xml va ui/theme/Palette.kt

Qiyofa: Madina mushafi — to'q yashil charm muqova, oltin naqsh, fil suyagi rangidagi varaq, qizil ipak xatcho'p (lenta).
Matn va fon farqi kamida 4.5:1 ekanini hisoblab tekshiradi (kam bo'lsa xato beradi).

Ishlatish: python3 tools/gen_theme.py
"""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

LIGHT = {
    "paper": "#FBF7EC",        # varaq (asosiy fon)
    "card": "#FFFEFA",         # karta (fondan oqroq)
    "cardAlt": "#F3ECDB",      # ikkinchi darajali yuza
    "line": "#E2D8C4",         # chegara va ajratgich
    "ink": "#1F1B15",          # asosiy matn
    "inkSoft": "#5E5648",      # ikkinchi darajali matn
    "cover": "#0F4A3A",        # muqova yashili: sarlavha paneli, menyu
    "coverDeep": "#0A3629",    # muqova soyasi
    "onCover": "#F7F0DC",      # muqova ustidagi matn
    "onCoverSoft": "#C9D8CF",  # muqova ustidagi ikkinchi matn
    "gold": "#7A5B12",         # oltin (varaq ustidagi matn/son)
    "goldBright": "#E4C477",   # oltin (muqova ustida)
    "goldTint": "#F4E6C2",     # oltin fon
    "accent": "#0F6B52",       # tugma va tanlangan narsa
    "onAccent": "#FFFFFF",
    "accentTint": "#DCEDE4",
    "ribbon": "#A3222E",       # qizil lenta — xatcho'p (esda qoladigan element)
    "onRibbon": "#FFFFFF",
    "ribbonTint": "#F6DCDC",
    "learning": "#245F93",     # holat: yodlanmoqda
    "learningTint": "#DCE8F4",
    "weak": "#9A4716",         # holat: zaif, takrorlash kerak
    "weakTint": "#F7E2D3",
    "done": "#7A5B12",         # holat: yodlangan (oltin)
    "doneTint": "#F4E6C2",
    "error": "#B3261E",
    "pagePaper": "#FFFCF3",    # mushaf varag'i
    "pageInk": "#141210",
    "pageFrame": "#B58A2E",
    "pageHighlight": "#F2DF9E",
    "pageTest": "#E8DFC9",
}

DARK = {
    "paper": "#0E1412",
    "card": "#18211E",
    "cardAlt": "#212C28",
    "line": "#2E3B36",
    "ink": "#EDE7D9",
    "inkSoft": "#B4AD9E",
    "cover": "#123B30",
    "coverDeep": "#0B2A22",
    "onCover": "#F2EBD7",
    "onCoverSoft": "#B8CCC2",
    "gold": "#E4C477",
    "goldBright": "#E9CB84",
    "goldTint": "#3A3120",
    "accent": "#7FCBAF",
    "onAccent": "#0A2A21",
    "accentTint": "#1E3A31",
    "ribbon": "#E86A73",
    "onRibbon": "#2A0A0D",
    "ribbonTint": "#3F2326",
    "learning": "#8DB9E6",
    "learningTint": "#1E2E3E",
    "weak": "#F0A069",
    "weakTint": "#3B2A1F",
    "done": "#E4C477",
    "doneTint": "#3A3120",
    "error": "#F2B8B5",
    "pagePaper": "#101513",
    "pageInk": "#E9E3D3",
    "pageFrame": "#B8974E",
    "pageHighlight": "#3E3A22",
    "pageTest": "#26302C",
}

# (matn, fon) juftlari — kamida 4.5:1
TEXT_PAIRS = [
    ("ink", "paper"), ("ink", "card"), ("ink", "cardAlt"), ("inkSoft", "paper"), ("inkSoft", "card"),
    ("onCover", "cover"), ("onCoverSoft", "cover"), ("goldBright", "cover"), ("gold", "paper"), ("gold", "card"),
    ("onAccent", "accent"), ("accent", "paper"), ("accent", "card"), ("onRibbon", "ribbon"), ("ribbon", "paper"),
    ("learning", "card"), ("learning", "learningTint"), ("weak", "card"), ("weak", "weakTint"), ("done", "card"), ("done", "doneTint"),
    ("gold", "goldTint"), ("accent", "accentTint"), ("ribbon", "ribbonTint"), ("error", "card"), ("pageInk", "pagePaper"),
    ("pageInk", "pageHighlight"), ("pageInk", "pageTest"), ("ink", "accentTint"), ("ink", "goldTint"),
]


def lum(h):
    h = h.lstrip("#")
    r, g, b = (int(h[i:i + 2], 16) / 255 for i in (0, 2, 4))
    f = lambda c: c / 12.92 if c <= 0.03928 else ((c + 0.055) / 1.055) ** 2.4
    return 0.2126 * f(r) + 0.7152 * f(g) + 0.0722 * f(b)


def contrast(a, b):
    la, lb = sorted((lum(a), lum(b)), reverse=True)
    return (la + 0.05) / (lb + 0.05)


def main():
    assert LIGHT.keys() == DARK.keys()
    bad = []
    for mode, pal in (("yorug'", LIGHT), ("qorong'i", DARK)):
        for fg, bg in TEXT_PAIRS:
            c = contrast(pal[fg], pal[bg])
            if c < 4.5:
                bad.append(f"{mode}: {fg} / {bg} = {c:.2f}")
        if lum(pal["card"]) < lum(pal["paper"]) and mode == "qorong'i":
            bad.append("qorong'i: karta fondan yorug' emas")
    for b in bad:
        print("KONTRAST KAM:", b)
    if bad:
        sys.exit(1)

    # XML (tizim oynasi mavzusi, vidjet): faqat XML'da ishlatiladigan ranglar
    XML_KEYS = {"paper", "accent", "cover", "coverDeep", "onCover", "onCoverSoft", "goldBright"}
    for folder, pal in (("values", LIGHT), ("values-night", DARK)):
        d = os.path.join(ROOT, "app", "src", "main", "res", folder)
        os.makedirs(d, exist_ok=True)
        lines = ['<?xml version="1.0" encoding="utf-8"?>', "<!-- tools/gen_theme.py yasaydi: qo'lda o'zgartirmang -->", "<resources>"]
        for k, v in pal.items():
            if k not in XML_KEYS:
                continue  # Compose o'zi Palette.kt'dan oladi; XML'ga faqat ishlatiladiganlari
            snake = "".join("_" + c.lower() if c.isupper() else c for c in k)
            lines.append(f'    <color name="s_{snake}">{v}</color>')
        lines.append("</resources>")
        with open(os.path.join(d, "colors.xml"), "w") as f:
            f.write("\n".join(lines) + "\n")

    kt = ["package uz.abdulaziz.quronsanoq.ui.theme", "", "import androidx.compose.runtime.Immutable",
          "import androidx.compose.ui.graphics.Color", "",
          "// tools/gen_theme.py yasaydi: qo'lda o'zgartirmang. Qiyofa: Madina mushafi (muqova, oltin, varaq, lenta).",
          "@Immutable", "data class Palette("]
    kt += [f"    val {k}: Color," for k in LIGHT]
    kt += ["    val isDark: Boolean,", ")", ""]
    for name, pal, dark in (("LightPalette", LIGHT, "false"), ("DarkPalette", DARK, "true")):
        kt.append(f"val {name} = Palette(")
        kt += [f"    {k} = Color(0xFF{v.lstrip('#').upper()})," for k, v in pal.items()]
        kt += [f"    isDark = {dark},", ")", ""]
    out = os.path.join(ROOT, "app", "src", "main", "java", "uz", "abdulaziz", "quronsanoq", "ui", "theme", "Palette.kt")
    with open(out, "w") as f:
        f.write("\n".join(kt))
    print("ranglar yozildi; hamma matn juftlari 4.5:1 dan yuqori")


if __name__ == "__main__":
    main()
