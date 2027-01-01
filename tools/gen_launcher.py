#!/usr/bin/env python3
"""
Ilova belgisi: yashil muqova, oltin 8 qirrali yulduz (۞) va qizil xatcho'p lenta.
  python3 tools/gen_launcher.py
Yasaydi: drawable/ic_launcher_background.xml, ic_launcher_foreground.xml, ic_launcher_monochrome.xml,
ic_notification.xml va mipmap-anydpi-v26/ic_launcher(_round).xml. Ko'rish uchun build/launcher.png.
"""
import math
import os

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
COVER = "#0F4A3A"
COVER_DEEP = "#0A3629"
GOLD = "#E4C477"
GOLD_DARK = "#B58A2E"
RIBBON = "#A3222E"


def star(cx, cy, R, ratio=0.765, rot=0.0):
    pts = []
    for i in range(16):
        r = R if i % 2 == 0 else R * ratio
        a = -math.pi / 2 + rot + i * math.pi / 8
        pts.append((cx + r * math.cos(a), cy + r * math.sin(a)))
    return "M" + " L".join(f"{x:.2f},{y:.2f}" for x, y in pts) + " Z"


def circle(cx, cy, r):
    return f"M{cx - r:.2f},{cy:.2f} A{r:.2f},{r:.2f} 0 1,0 {cx + r:.2f},{cy:.2f} A{r:.2f},{r:.2f} 0 1,0 {cx - r:.2f},{cy:.2f} Z"


def ribbon(cx, top, w, h, notch):
    x0, x1 = cx - w / 2, cx + w / 2
    return f"M{x0:.2f},{top:.2f} L{x1:.2f},{top:.2f} L{x1:.2f},{top + h:.2f} L{cx:.2f},{top + h - notch:.2f} L{x0:.2f},{top + h:.2f} Z"


def vector(w, paths, tint=None):
    t = f'\n    android:tint="{tint}"' if tint else ""
    body = "\n".join(f'    <path android:fillColor="{c}" android:pathData="{d}" />' for c, d in paths)
    return (f'<?xml version="1.0" encoding="utf-8"?>\n<!-- tools/gen_launcher.py yasaydi -->\n'
            f'<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
            f'    android:width="{w}dp"\n    android:height="{w}dp"\n    android:viewportWidth="{w}"\n    android:viewportHeight="{w}"{t}>\n'
            f"{body}\n</vector>\n")


def main():
    cx = cy = 54.0
    R = 25.0
    fg = [
        (RIBBON, ribbon(cx + 9, 56, 11, 30, 5)),
        (GOLD, star(cx, cy - 2, R)),
        (COVER, circle(cx, cy - 2, R * 0.56)),
        (GOLD, star(cx, cy - 2, R * 0.38, 0.62, math.pi / 8)),
        (COVER, circle(cx, cy - 2, R * 0.14)),
    ]
    bg = [(COVER, "M0,0 L108,0 L108,108 L0,108 Z"), (COVER_DEEP, circle(cx, cy, 48) + " " + circle(cx, cy, 46.5))]
    mono = [("#FFFFFF", star(cx, cy - 2, R) + " " + circle(cx, cy - 2, R * 0.56)), ("#FFFFFF", star(cx, cy - 2, R * 0.38, 0.62, math.pi / 8))]
    notif = [("#FFFFFF", star(12, 12, 10.5) + " " + circle(12, 12, 5.6)), ("#FFFFFF", circle(12, 12, 2.6))]
    d = os.path.join(RES, "drawable")
    with open(os.path.join(d, "ic_launcher_foreground.xml"), "w") as f:
        f.write(vector(108, fg))
    with open(os.path.join(d, "ic_launcher_background.xml"), "w") as f:
        f.write(vector(108, bg))
    with open(os.path.join(d, "ic_launcher_monochrome.xml"), "w") as f:
        f.write(vector(108, mono))
    with open(os.path.join(d, "ic_notification.xml"), "w") as f:
        f.write(vector(24, notif, tint="#FFFFFF").replace('android:fillColor="#FFFFFF" android:pathData="M', 'android:fillColor="#FFFFFF" android:fillType="evenOdd" android:pathData="M'))
    # ichki doira teshik bo'lishi uchun evenOdd
    for name in ("ic_launcher_monochrome.xml",):
        p = os.path.join(d, name)
        s = open(p).read().replace('android:fillColor="#FFFFFF" android:pathData', 'android:fillColor="#FFFFFF" android:fillType="evenOdd" android:pathData')
        open(p, "w").write(s)
    bgp = os.path.join(d, "ic_launcher_background.xml")
    s = open(bgp).read().replace(f'android:fillColor="{COVER_DEEP}" android:pathData', f'android:fillColor="{COVER_DEEP}" android:fillType="evenOdd" android:pathData')
    open(bgp, "w").write(s)
    m = os.path.join(RES, "mipmap-anydpi-v26")
    for name in ("ic_launcher.xml", "ic_launcher_round.xml"):
        with open(os.path.join(m, name), "w") as f:
            f.write('<?xml version="1.0" encoding="utf-8"?>\n<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
                    '    <background android:drawable="@drawable/ic_launcher_background" />\n'
                    '    <foreground android:drawable="@drawable/ic_launcher_foreground" />\n'
                    '    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />\n</adaptive-icon>\n')
    # ko'rish uchun PNG (Pillow bo'lsa)
    try:
        from PIL import Image, ImageDraw
        s = 8
        img = Image.new("RGBA", (108 * s, 108 * s), COVER)
        dr = ImageDraw.Draw(img)

        def poly(path, color):
            pts = []
            for tok in path.replace("M", "").replace("Z", "").split("L"):
                x, y = tok.strip().split(",")
                pts.append((float(x) * s, float(y) * s))
            dr.polygon(pts, fill=color)

        poly(ribbon(cx + 9, 56, 11, 30, 5), RIBBON)
        poly(star(cx, cy - 2, R), GOLD)
        r = R * 0.56 * s
        dr.ellipse([cx * s - r, (cy - 2) * s - r, cx * s + r, (cy - 2) * s + r], fill=COVER)
        poly(star(cx, cy - 2, R * 0.38, 0.62, math.pi / 8), GOLD)
        r = R * 0.14 * s
        dr.ellipse([cx * s - r, (cy - 2) * s - r, cx * s + r, (cy - 2) * s + r], fill=COVER)
        mask = Image.new("L", img.size, 0)
        ImageDraw.Draw(mask).ellipse([9 * s, 9 * s, 99 * s, 99 * s], fill=255)
        out = Image.new("RGBA", img.size, (0, 0, 0, 0))
        out.paste(img, (0, 0), mask)
        os.makedirs(os.path.join(ROOT, "build"), exist_ok=True)
        out.resize((216, 216)).save(os.path.join(ROOT, "build", "launcher.png"))
    except ImportError:
        pass
    print("tayyor")


if __name__ == "__main__":
    main()
