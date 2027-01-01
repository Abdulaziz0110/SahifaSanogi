#!/usr/bin/env python3
"""Ikonkalar: Phosphor Icons (MIT, https://phosphoricons.com) -> res/drawable/ic_*.xml (Android vektor).

Uslub: "regular" (oddiy chiziq), pastki menyuda tanlangani "fill" (to'ldirilgan).
Ishlatish:
  npm pack @phosphor-icons/core && tar xzf phosphor-icons-core-*.tgz
  PHOSPHOR=package/assets python3 tools/gen_icons.py
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.environ.get("PHOSPHOR", "/home/claude/work/icons/package/assets")
OUT = os.path.join(ROOT, "app", "src", "main", "res", "drawable")

# ilovadagi nom -> (phosphor nomi, uslub)
ICONS = {
    "ic_home": ("house", "regular"), "ic_home_on": ("house", "fill"),
    "ic_quran": ("book-open-text", "regular"), "ic_quran_on": ("book-open-text", "fill"),
    "ic_hifz": ("brain", "regular"), "ic_hifz_on": ("brain", "fill"),
    "ic_dua": ("hands-praying", "regular"), "ic_dua_on": ("hands-praying", "fill"),
    "ic_settings": ("gear-six", "regular"), "ic_stats": ("chart-bar", "regular"), "ic_search": ("magnifying-glass", "regular"),
    "ic_bookmark": ("bookmark-simple", "regular"), "ic_bookmark_on": ("bookmark-simple", "fill"), "ic_bookmarks": ("bookmarks-simple", "regular"),
    "ic_play": ("play", "fill"), "ic_pause": ("pause", "fill"), "ic_stop": ("stop", "fill"),
    "ic_next": ("skip-forward", "fill"), "ic_prev": ("skip-back", "fill"), "ic_repeat": ("repeat", "regular"),
    "ic_headphones": ("headphones", "regular"), "ic_share": ("share-network", "regular"), "ic_copy": ("copy", "regular"),
    "ic_note": ("note-pencil", "regular"), "ic_eye": ("eye", "regular"), "ic_eye_off": ("eye-slash", "regular"),
    "ic_back": ("arrow-left", "regular"), "ic_forward": ("arrow-right", "regular"), "ic_chevron": ("caret-right", "regular"),
    "ic_chevron_left": ("caret-left", "regular"), "ic_chevron_down": ("caret-down", "regular"), "ic_close": ("x", "regular"),
    "ic_check": ("check", "regular"), "ic_check_circle": ("check-circle", "fill"), "ic_plus": ("plus", "regular"), "ic_minus": ("minus", "regular"),
    "ic_timer": ("timer", "regular"), "ic_flame": ("flame", "fill"), "ic_clock": ("clock", "regular"), "ic_calendar": ("calendar-blank", "regular"),
    "ic_bell": ("bell", "regular"), "ic_download": ("download-simple", "regular"), "ic_backup": ("cloud-arrow-up", "regular"),
    "ic_update": ("arrows-clockwise", "regular"), "ic_info": ("info", "regular"), "ic_warning": ("warning", "regular"),
    "ic_trash": ("trash", "regular"), "ic_edit": ("pencil-simple", "regular"), "ic_list": ("list-bullets", "regular"),
    "ic_grid": ("squares-four", "regular"), "ic_page": ("book", "regular"), "ic_sliders": ("sliders-horizontal", "regular"),
    "ic_moon": ("moon", "regular"), "ic_sun": ("sun", "regular"), "ic_text_size": ("text-aa", "regular"), "ic_shuffle": ("shuffle", "regular"),
    "ic_question": ("question", "regular"), "ic_hint": ("lightbulb", "regular"), "ic_translate": ("translate", "regular"),
    "ic_undo": ("arrow-counter-clockwise", "regular"), "ic_medal": ("medal", "regular"), "ic_target": ("target", "regular"),
    "ic_list_checks": ("list-checks", "regular"), "ic_bug": ("bug", "regular"), "ic_heart": ("heart", "regular"), "ic_heart_on": ("heart", "fill"),
    "ic_hourglass": ("hourglass", "regular"), "ic_speaker": ("speaker-high", "regular"), "ic_tap": ("hand-tap", "regular"),
    "ic_sparkle": ("sparkle", "regular"), "ic_star": ("star", "fill"), "ic_wifi_off": ("wifi-slash", "regular"), "ic_sun_horizon": ("sun-horizon", "regular"),
    "ic_moon_stars": ("moon-stars", "regular"), "ic_sort": ("sort-ascending", "regular"), "ic_dots": ("dots-three-vertical", "regular"),
    "ic_stack": ("stack", "regular"), "ic_seal": ("seal-check", "regular"), "ic_mosque": ("mosque", "regular"), "ic_book_bookmark": ("book-bookmark", "regular"),
}


def main():
    os.makedirs(OUT, exist_ok=True)
    made = 0
    for name, (src, style) in ICONS.items():
        fn = f"{src}.svg" if style == "regular" else f"{src}-{style}.svg"
        path = os.path.join(SRC, style, fn)
        if not os.path.exists(path):
            print("YO'Q:", path)
            sys.exit(1)
        svg = open(path).read()
        paths = re.findall(r'<path[^>]*\sd="([^"]+)"', svg)
        if not paths:
            print("bo'sh:", path)
            sys.exit(1)
        body = "\n".join(f'    <path android:fillColor="#FFFFFFFF" android:pathData="{d}" />' for d in paths)
        xml = ('<?xml version="1.0" encoding="utf-8"?>\n'
               f"<!-- Phosphor Icons (MIT): {src} ({style}). tools/gen_icons.py yasaydi -->\n"
               '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
               '    android:width="24dp" android:height="24dp"\n'
               '    android:viewportWidth="256" android:viewportHeight="256">\n'
               f"{body}\n</vector>\n")
        with open(os.path.join(OUT, name + ".xml"), "w") as f:
            f.write(xml)
        made += 1
    print(made, "ikonka yozildi")


if __name__ == "__main__":
    main()
