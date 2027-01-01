#!/usr/bin/env python3
"""Qur'on ma'lumotlari: 604 betlik Madina mushafi, 1441-h. nashri (15 qator) -> app/src/main/assets/quran/quran.db

Manba va usul:
  - so'zlar va ularning tartibi: Quran.com API v4, 1421-h. nashri (mushaf=1, QCF V2 — betlar 1441 bilan bir xil);
  - qatorlar: 1441-h. nashri. Bosma nusxaning o'z bet shriftlari (King Fahd majmuasi, QCF V4) har bir so'zni
    bosma nusxadagi enida beradi; to'liq qatorlar bir xil enda bo'lgani uchun so'zlar aynan 15 qatorga
    yagona tarzda bo'linadi (tools/quran/qcf1441.py). Natija Quran for Android'ning 1441 mushafi bilan
    6224 oyat belgisi va 112 sura sarlavhasida solishtirilib, to'liq mos kelgan;
  - so'z matni: text_qpc_hafs (King Fahd majmuasining Hafs yozuvi) — shrift yuklanmaganda shu bilan chiziladi;
  - oyat: juz, hizb, rub, sajda, imloviy sodda matn (qidiruv uchun);
  - tarjima: Muhammad Sodiq Muhammad Yusuf (lotin, id 55);
  - shrift: KFGQPC Uthmanic Script HAFS Ver.18 (quran.com ochiq repozitoriyasidan).
Natija bir marta yasaladi va repoga qo'shiladi: ilova internetsiz ishlaydi.

Ishlatish (loyiha ildizidan):  python3 tools/quran/build_quran_db.py
Kesh: build/quran-cache (qayta ishga tushirilsa tarmoqqa chiqmaydi).
"""
import json
import os
import re
import sqlite3
import statistics
import sys
import time
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
CACHE = os.path.join(ROOT, "build", "quran-cache")
OUT_DB = os.path.join(ROOT, "app", "src", "main", "assets", "quran", "quran.db")
OUT_FONT = os.path.join(ROOT, "app", "src", "main", "res", "font", "quran_hafs.ttf")
API = "https://api.quran.com/api/v4"
FONT_URL = "https://raw.githubusercontent.com/quran/quran.com-frontend-next/production/public/fonts/quran/hafs/uthmanic_hafs/UthmanicHafs1Ver18.ttf"
TRANSLATION_ID = 55
PAGES = 604
DATA_VERSION = 3
V4_FONT_URL = "https://quran.com/fonts/quran/hafs/v4/colrv1/ttf/p{}.ttf"

# Juzlar boshlanadigan betlar (core/engine QuranLayout bilan bir xil bo'lishi shart)
JUZ_START = [1, 22, 42, 62, 82, 102, 121, 142, 162, 182, 201, 222, 242, 262, 282, 302, 322, 342, 362, 382,
             402, 422, 442, 462, 482, 502, 522, 542, 562, 582]

SURAH_UZ = [
    ("Fotiha", "Ochuvchi"), ("Baqara", "Sigir"), ("Oli Imron", "Imron oilasi"), ("Niso", "Ayollar"), ("Moida", "Dasturxon"),
    ("An'om", "Chorva"), ("A'rof", "Baland joylar"), ("Anfol", "O'ljalar"), ("Tavba", "Tavba"), ("Yunus", "Yunus"),
    ("Hud", "Hud"), ("Yusuf", "Yusuf"), ("Ra'd", "Momaqaldiroq"), ("Ibrohim", "Ibrohim"), ("Hijr", "Hijr"),
    ("Nahl", "Asalari"), ("Isro", "Tungi sayr"), ("Kahf", "G'or"), ("Maryam", "Maryam"), ("Toha", "Toha"),
    ("Anbiyo", "Payg'ambarlar"), ("Haj", "Haj"), ("Mu'minun", "Mo'minlar"), ("Nur", "Nur"), ("Furqon", "Ajratuvchi"),
    ("Shuaro", "Shoirlar"), ("Naml", "Chumoli"), ("Qasas", "Qissalar"), ("Ankabut", "O'rgimchak"), ("Rum", "Rum"),
    ("Luqmon", "Luqmon"), ("Sajda", "Sajda"), ("Ahzob", "Firqalar"), ("Saba'", "Saba'"), ("Fotir", "Yaratuvchi"),
    ("Yosin", "Yosin"), ("Soffot", "Saf tortganlar"), ("Sod", "Sod"), ("Zumar", "Guruhlar"), ("G'ofir", "Kechiruvchi"),
    ("Fussilat", "Batafsil bayon qilindi"), ("Sho'ro", "Maslahat"), ("Zuxruf", "Zeb-ziynat"), ("Duxon", "Tutun"), ("Josiya", "Tiz cho'kuvchi"),
    ("Ahqof", "Qum tepaliklari"), ("Muhammad", "Muhammad"), ("Fath", "G'alaba"), ("Hujurot", "Hujralar"), ("Qof", "Qof"),
    ("Zoriyot", "Sochuvchilar"), ("Tur", "Tur tog'i"), ("Najm", "Yulduz"), ("Qamar", "Oy"), ("Rahmon", "Mehribon"),
    ("Voqi'a", "Voqea"), ("Hadid", "Temir"), ("Mujodala", "Tortishuv"), ("Hashr", "Yig'ilish"), ("Mumtahana", "Imtihon qilinuvchi"),
    ("Sof", "Saf"), ("Juma", "Juma"), ("Munofiqun", "Munofiqlar"), ("Tag'obun", "Yutqazish"), ("Taloq", "Taloq"),
    ("Tahrim", "Harom qilish"), ("Mulk", "Podshohlik"), ("Qalam", "Qalam"), ("Hoqqa", "Haqiqat"), ("Ma'orij", "Yuksalish yo'llari"),
    ("Nuh", "Nuh"), ("Jin", "Jinlar"), ("Muzzammil", "O'ranib olgan"), ("Muddassir", "Burkanib olgan"), ("Qiyomat", "Qiyomat"),
    ("Inson", "Inson"), ("Mursalot", "Yuborilganlar"), ("Naba'", "Xabar"), ("Nozi'ot", "Sug'urib oluvchilar"), ("Abasa", "Qovog'ini soldi"),
    ("Takvir", "O'ralish"), ("Infitor", "Yorilish"), ("Mutaffifin", "Kam o'lchovchilar"), ("Inshiqoq", "Yorilish"), ("Buruj", "Burjlar"),
    ("Toriq", "Tunda keluvchi"), ("A'lo", "Eng oliy"), ("G'oshiya", "O'rab oluvchi"), ("Fajr", "Tong"), ("Balad", "Shahar"),
    ("Shams", "Quyosh"), ("Layl", "Kecha"), ("Zuho", "Choshgoh"), ("Sharh", "Ko'ksini ochish"), ("Tin", "Anjir"),
    ("Alaq", "Laxta qon"), ("Qadr", "Qadr"), ("Bayyina", "Ochiq hujjat"), ("Zalzala", "Zilzila"), ("Odiyot", "Chopuvchilar"),
    ("Qori'a", "Dahshatli hodisa"), ("Takosur", "Ko'paytirish"), ("Asr", "Asr"), ("Humaza", "G'iybatchi"), ("Fil", "Fil"),
    ("Quraysh", "Quraysh"), ("Mo'un", "Arzimas yordam"), ("Kavsar", "Kavsar"), ("Kofirun", "Kofirlar"), ("Nasr", "Yordam"),
    ("Masad", "Arqon"), ("Ixlos", "Ixlos"), ("Falaq", "Tong"), ("Nos", "Odamlar"),
]


def fetch(url, name, binary=False):
    path = os.path.join(CACHE, name)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    if not os.path.exists(path):
        for attempt in range(5):
            try:
                req = urllib.request.Request(url, headers={"User-Agent": "SahifaSanogi-data/1.0", "Accept": "application/json"})
                with urllib.request.urlopen(req, timeout=60) as r:
                    data = r.read()
                break
            except Exception as e:  # tarmoq uzilsa qayta urinadi
                if attempt == 4:
                    raise
                print("  qayta urinish:", name, e)
                time.sleep(2 + attempt * 3)
        with open(path, "wb") as f:
            f.write(data)
    with open(path, "rb") as f:
        raw = f.read()
    return raw if binary else json.loads(raw.decode("utf-8"))


def chapter_url(ch, page):
    # by_page oyatlarni 1405 betlari bo'yicha tanlaydi — betlar chegarasi farq qilgan joyda so'z tushib qoladi,
    # shuning uchun sura bo'yicha olinib, so'zlar v2_page bo'yicha betlarga taqsimlanadi.
    return (f"{API}/verses/by_chapter/{ch}?words=true&per_page=50&page={page}&mushaf=1"
            "&word_fields=text_qpc_hafs,code_v2,v2_page,line_v2,char_type_name,location"
            "&fields=text_qpc_hafs,text_imlaei_simple,juz_number,hizb_number,rub_el_hizb_number,page_number,sajdah_number,verse_key")


def v4_font(p):
    """1441 bet shrifti, rangli qatlamlarsiz (ilovadagi shrift to'plami bilan bir xil)."""
    import qcf1441
    out = os.path.join(CACHE, "v4mono", f"p{p}.ttf")
    if not os.path.exists(out):
        os.makedirs(os.path.dirname(out), exist_ok=True)
        raw = fetch(V4_FONT_URL.format(p), os.path.join("v4fonts", f"p{p}.ttf"), binary=True)
        with open(out, "wb") as f:
            f.write(qcf1441.mono(raw))
    with open(out, "rb") as f:
        return f.read()


def clean_translation(t):
    t = re.sub(r"<sup[^>]*>.*?</sup>", "", t)
    t = re.sub(r"<[^>]+>", "", t)
    t = t.replace("`", "'").replace("\u2018", "'").replace("\u2019", "'").replace("\u02bb", "'").replace("\u02bc", "'")
    t = t.replace("\u00a0", " ")
    return re.sub(r"\s+", " ", t).strip()


def _dropped(c):
    o = ord(c)
    return (0x0610 <= o <= 0x061A or 0x064B <= o <= 0x065F or o == 0x0670 or 0x06D6 <= o <= 0x06ED or o == 0x0640
            or 0x08D3 <= o <= 0x08FF or 0x0660 <= o <= 0x0669 or 0x06F0 <= o <= 0x06F9
            or o in (0x200C, 0x200D, 0x200E, 0x200F, 0x0621))


_MAP = {0x0623: 0x0627, 0x0625: 0x0627, 0x0622: 0x0627, 0x0671: 0x0627, 0x0672: 0x0627, 0x0673: 0x0627, 0x0675: 0x0627,
        0x0649: 0x064A, 0x0626: 0x064A, 0x06CC: 0x064A, 0x06D2: 0x064A, 0x0624: 0x0648, 0x0629: 0x0647, 0x06C0: 0x0647,
        0x06A9: 0x0643}


def _is_letter(c):
    o = ord(c)
    return 0x0621 <= o <= 0x064A or 0x0671 <= o <= 0x06D3 or o == 0x06D5


def normalize_ar(s):
    """ArabicText.normalize (Kotlin) bilan aynan bir xil — test bilan tekshiriladi."""
    out = []
    space = False
    for ch in s:
        if _dropped(ch):
            continue
        c = chr(_MAP.get(ord(ch), ord(ch)))
        if c.isspace() or c in "\u00a0\u060c\u061b.,":
            space = len(out) > 0
            continue
        if not _is_letter(c):
            continue
        if space:
            out.append(" ")
            space = False
        out.append(c)
    return "".join(out)


def normalize_lat(s):
    out = []
    space = False
    for raw in s.lower():
        c = "'" if raw in "`\u2018\u2019\u02bb\u02bc\u00b4" else raw
        if c.isspace():
            space = len(out) > 0
            continue
        if space:
            out.append(" ")
            space = False
        out.append(c)
    return "".join(out)


def main():
    errors = []
    chapters = fetch(f"{API}/chapters", "chapters.json")["chapters"]
    assert len(chapters) == 114
    offset = {}
    n = 0
    for c in chapters:
        offset[c["id"]] = n
        n += c["verses_count"]
    total_ayahs = n
    assert total_ayahs == 6236, total_ayahs

    def aid(key):
        s, a = map(int, key.split(":"))
        return offset[s] + a

    ayahs = {}
    page_toks = {p: [] for p in range(1, PAGES + 1)}  # bet so'zlari tartib bilan: (tok, line_v2)
    for c in chapters:
        for pg in range(1, (c["verses_count"] + 49) // 50 + 1):
            d = fetch(chapter_url(c["id"], pg), f"v2_ch_{c['id']:03d}_{pg}.json")
            for v in d["verses"]:
                i = aid(v["verse_key"])
                s, a = map(int, v["verse_key"].split(":"))
                vp = [int(w["v2_page"]) for w in v["words"]]
                rec = ayahs.setdefault(i, {
                    "id": i, "surah": s, "ayah": a, "page": min(vp), "page_end": max(vp), "juz": int(v["juz_number"]),
                    "hizb": int(v["hizb_number"]), "rub": int(v["rub_el_hizb_number"]),
                    "sajda": 0 if v.get("sajdah_number") in (None, "None", "") else 1,
                    "text": v["text_qpc_hafs"], "plain": v.get("text_imlaei_simple") or "", "words": [],
                })
                for w in v["words"]:
                    kind = w["char_type_name"]
                    if kind not in ("word", "end"):
                        errors.append(f"{v['verse_key']}: noma'lum so'z turi {kind}")
                        continue
                    t = w["text_qpc_hafs"]
                    tok = [i, 1 if kind == "end" else 0, t, w["code_v2"]]
                    page_toks[int(w["v2_page"])].append((tok, int(w["line_v2"])))
                    rec["words"].append(t)
                    rec.setdefault("toks", []).append(tok)
    for p in page_toks:
        page_toks[p].sort(key=lambda x: (x[0][0], 0))  # oyat tartibi (oyat ichida tartib saqlanadi — sort barqaror)
    # vaqtincha: 1421 qatorlari (tekshiruvlar uchun); 1441 qatorlari pastda
    pages = {p: {} for p in range(1, PAGES + 1)}
    for p, lst in page_toks.items():
        for tok, ln in lst:
            pages[p].setdefault(ln, []).append(tok)

    # --- tekshiruvlar: har bir oyat to'liq va bir marta
    if sorted(ayahs) != list(range(1, total_ayahs + 1)):
        errors.append(f"oyatlar soni {len(ayahs)}")
    # Mushafda qo'shib yozilgan so'zlar (masalan مَالِيَ, لَّوۡمَا, ۩ belgisi) so'z ro'yxatida bo'lingan bo'ladi:
    # oyat matnidagi bo'shliqlar bilan solishtirib, bo'lingan qismlarga "keyingisiga qo'shilsin" belgisi qo'yiladi.
    for i, r in ayahs.items():
        ref_tokens = [x for x in re.split(r"[ \u00a0]+", r["text"].strip()) if x]
        nospace = lambda x: x.replace(" ", "").replace("\u00a0", "")
        if "".join(ref_tokens) != nospace("".join(r["words"])):
            errors.append(f"oyat {r['surah']}:{r['ayah']}: so'zlar harflari oyat matniga teng emas")
            continue
        tb, pos = set(), 0
        for tkn in ref_tokens:
            pos += len(tkn)
            tb.add(pos)
        pos = 0
        for k, tok in enumerate(r["toks"]):
            pos += len(nospace(tok[2]))
            tok.append(1 if (k < len(r["toks"]) - 1 and pos not in tb) else 0)
        wb, pos = set(), 0
        for tok in r["toks"]:
            for part in re.split(r"[ \u00a0]+", tok[2].strip())[:-1]:  # so'z ichidagi bo'shliq (masalan "۞ لَّا")
                wb.add(pos + len(part))
            pos += len(nospace(tok[2]))
            wb.add(pos)
        if not tb <= wb:
            errors.append(f"oyat {r['surah']}:{r['ayah']}: matndagi so'z chegarasi so'z ichiga tushdi")
        ends = sum(1 for p in range(r["page"], r["page_end"] + 1) for ln in pages[p].values() for t in ln if t[0] == i and t[1] == 1)
        if ends != 1:
            errors.append(f"oyat {r['surah']}:{r['ayah']}: oyat belgisi {ends} ta")

    # --- 1441 qatorlari: bet shriftlari enlari bo'yicha (qcf1441.layout_pages)
    import qcf1441
    units = {}   # bet -> [(sura, boshimi, [(en, [tok, ...])])]
    base = {}
    for p in range(1, PAGES + 1):
        upem_v4, adv = qcf1441.advances(v4_font(p))
        groups = []
        for tok, ln in page_toks[p]:
            r = ayahs[tok[0]]
            starts = r["ayah"] == 1 and tok is r["toks"][0]
            if starts or not groups:
                groups.append([r["surah"], starts, [], set()])
            g = groups[-1]
            w = qcf1441.unit_width(tok[3], adv)
            prev_join = g[2] and len(g[2][-1][1][-1]) > 4 and g[2][-1][1][-1][4]
            if prev_join:
                g[2][-1][0] += w
                g[2][-1][1].append(tok)
            else:
                g[2].append([w, [tok]])
            g[3].add(ln)
        units[p] = groups
        base[p] = [len(g[3]) for g in groups]
    plan = qcf1441.layout_pages({p: [(g[0], g[1], [u[0] for u in g[2]]) for g in units[p]] for p in range(3, PAGES + 1)},
                                {p: base[p] for p in range(3, PAGES + 1)})
    for p in range(1, PAGES + 1):
        if p <= 2:
            continue  # 1-2 betlar: 1421 qatorlari 1441 bilan bir xil (tekshirilgan)
        info = plan[p]
        new_lines = {}
        line = 1
        gs = units[p]
        if gs[0][1]:
            line += info["top"]
        for gi, (g, cnt) in enumerate(zip(gs, info["plan"])):
            if gi > 0:
                line += 1 if g[0] == 9 else 2
            k = 0
            for c in cnt:
                for u in g[2][k:k + c]:
                    new_lines.setdefault(line, []).extend(u[1])
                k += c
                line += 1
        pages[p] = new_lines
    changed = sum(1 for p in range(3, PAGES + 1) for ln, ws in pages[p].items()
                  if [t[0] for t in ws] != [t[0] for t, l in page_toks[p] if l == ln])
    print("1441 qatorlari: 1421 dan farq qilgan qatorlar", changed)

    # --- qo'shib yozilgan bo'laklarni bitta ko'rinadigan so'zga birlashtirish (bir qatorda bo'lishi shart)
    for p in range(1, PAGES + 1):
        for ln in list(pages[p]):
            merged = []
            carry = None
            for tok in pages[p][ln]:
                a, e, t, c = tok[:4]
                join = tok[4] if len(tok) > 4 else 0
                if carry is None:
                    carry = [a, e, t, c]
                else:
                    carry[2] += t
                    carry[3] += c
                    carry[1] = max(carry[1], e)
                if join:
                    continue
                merged.append(tuple(carry))
                carry = None
            if carry is not None:
                errors.append(f"bet {p} qator {ln}: qo'shilgan so'z qatordan o'tib ketdi")
                merged.append(tuple(carry))
            pages[p][ln] = merged
    joined = sum(1 for r in ayahs.values() for t in r["toks"] if len(t) > 4 and t[4])
    print("qo'shib yozilgan bo'laklar:", joined)

    # --- juz boshlari
    for j, start in enumerate(JUZ_START, 1):
        first = min(r["page"] for r in ayahs.values() if r["juz"] == j)
        if first != start:
            errors.append(f"juz {j}: {first}-betdan (kutilgan {start})")

    # --- sura sarlavhasi va basmala qatorlari: so'z yo'q qatorlar
    surah_first = {r["surah"]: r for r in ayahs.values() if r["ayah"] == 1}
    layout = {}
    for p in range(1, PAGES + 1):
        rows = {ln: {"kind": 0, "surah": ws[0][0] and ayahs[ws[0][0]]["surah"], "words": ws} for ln, ws in pages[p].items()}
        for s, r in surah_first.items():
            if r["page"] != p:
                continue
            first_line = min(ln for ln, ws in pages[p].items() if any(t[0] == r["id"] for t in ws))
            need = [1] if s in (1, 9) else [1, 2]  # 1 = sarlavha, 2 = basmala
            for k, kind in enumerate(reversed(need)):
                ln = first_line - 1 - k
                target_p = p
                if ln < 1:  # sarlavha oldingi bet oxirida
                    target_p, ln = p - 1, 15 + ln
                tgt = layout.setdefault(target_p, {}) if target_p != p else rows
                if ln in (pages[target_p] if target_p != p else pages[p]):
                    errors.append(f"bet {target_p} qator {ln}: sura {s} sarlavhasi so'zli qatorga tushdi")
                tgt[ln] = {"kind": kind, "surah": s, "words": []}
        layout.setdefault(p, {}).update(rows)
    for p in range(1, PAGES + 1):
        got = sorted(layout[p])
        want = list(range(1, 9)) if p <= 2 else list(range(1, 16))
        if got != want:
            errors.append(f"bet {p}: qatorlar {got}")

    # --- sura boshlanish betlari (API 1405 betlarini beradi — farqi faqat ma'lumot uchun)
    diff = [(c["id"], surah_first[c["id"]]["page"], c["pages"][0]) for c in chapters if surah_first[c["id"]]["page"] != c["pages"][0]]
    print("1405 dan boshqa betda boshlanadigan suralar:", diff)

    # --- shrift va qator kengliklari (HarfBuzz — Android ham shu bilan shakllantiradi)
    font = fetch(FONT_URL, "UthmanicHafs1Ver18.ttf", binary=True)
    os.makedirs(os.path.dirname(OUT_FONT), exist_ok=True)
    with open(OUT_FONT, "wb") as f:
        f.write(font)
    import uharfbuzz as hb
    face = hb.Face(font)
    hfont = hb.Font(face)
    upem = face.upem

    def adv(text):
        buf = hb.Buffer()
        buf.add_str(text)
        buf.guess_segment_properties()
        hb.shape(hfont, buf, {})
        return sum(g.x_advance for g in buf.glyph_positions)

    missing = set()
    cmap = hfont.face.unicodes if hasattr(hfont.face, "unicodes") else None
    space = adv(" ")
    widths = []
    for p in range(1, PAGES + 1):
        for ln, row in layout[p].items():
            if row["kind"] == 0:
                w = sum(adv(t[2]) for t in row["words"]) + space * (len(row["words"]) - 1)
                row["width"] = w
                if p > 2:
                    widths.append(w / upem)
    widths.sort()
    q = lambda f: widths[min(len(widths) - 1, int(f * len(widths)))]
    print(f"qator kengligi (em): min {widths[0]:.2f} p05 {q(.05):.2f} p50 {q(.5):.2f} p95 {q(.95):.2f} p99 {q(.99):.2f} max {widths[-1]:.2f}")
    ref = q(0.99)
    # 1441 bet shriftlari bilan kengliklar: bosma mushafda to'liq qatorlar bir xil enda bo'ladi,
    # shuning uchun betdagi eng keng qatorning 90% idan qisqasi o'rtaga qo'yiladi (sura oxiri, 1-2-betlar).
    short = []
    v1_widths = {}
    for p in range(1, PAGES + 1):
        vface = hb.Face(v4_font(p))
        vfont = hb.Font(vface)
        def vadv(text):
            buf = hb.Buffer()
            buf.add_str(text)
            buf.guess_segment_properties()
            hb.shape(vfont, buf, {})
            return sum(g.x_advance for g in buf.glyph_positions), [g.codepoint for g in buf.glyph_infos]
        rows = [row for row in layout[p].values() if row["kind"] == 0]
        for row in rows:
            tot = 0
            for t in row["words"]:
                w, gids = vadv(t[3])
                if any(g == 0 for g in gids):
                    errors.append(f"bet {p}: 1441 shriftida belgi yo'q ({t[3]!r})")
                tot += w
            row["v1width"] = tot
        full = max((row["v1width"] for row in rows), default=1)
        v1_widths[p] = (vface.upem, full)
        for ln_no, row in layout[p].items():
            if row["kind"] != 0:
                continue
            # 604-betning oxirgi ikki qatori bosma nusxada o'rtada (Qur'on yakuni) — en bo'yicha ham 93%
            c = 1 if p <= 2 or row["v1width"] < 0.9 * full or (p == PAGES and ln_no >= 14) else 0
            row["centered"] = c
            if c and p > 2:
                short.append((p, round(row["v1width"] / full, 2)))
    for p in range(1, PAGES + 1):
        for row in layout[p].values():
            row.setdefault("centered", 1)
    print("qisqa (o'rtaga) qatorlar:", len(short), short[:16])

    # shriftda yo'q belgilar
    from fontTools.ttLib import TTFont
    import io
    tt = TTFont(io.BytesIO(font))
    cm = tt.getBestCmap()
    for r in ayahs.values():
        for ch in r["text"]:
            if ord(ch) not in cm and ch not in " \u00a0":
                missing.add(f"U+{ord(ch):04X}")
    if missing:
        errors.append("shriftda yo'q belgilar: " + ",".join(sorted(missing)))

    tr = fetch(f"{API}/quran/translations/{TRANSLATION_ID}?fields=verse_key", f"translation_{TRANSLATION_ID}.json")["translations"]
    uz = {}
    for t in tr:
        uz[aid(t["verse_key"])] = clean_translation(t["text"])
    if len(uz) != total_ayahs or any(not v for v in uz.values()):
        errors.append(f"tarjima: {len(uz)} oyat, bo'shlari {sum(1 for v in uz.values() if not v)}")

    if errors:
        print("XATOLAR:")
        for e in errors[:60]:
            print(" -", e)
        print(f"jami {len(errors)} xato — baza yozilmadi")
        sys.exit(1)

    # --- bazani yozish
    os.makedirs(os.path.dirname(OUT_DB), exist_ok=True)
    tmp = OUT_DB + ".tmp"
    if os.path.exists(tmp):
        os.remove(tmp)
    db = sqlite3.connect(tmp)
    db.executescript("""
        PRAGMA page_size=4096;
        CREATE TABLE meta(key TEXT PRIMARY KEY NOT NULL, value TEXT NOT NULL);
        CREATE TABLE surah(id INTEGER PRIMARY KEY NOT NULL, name_ar TEXT NOT NULL, name_uz TEXT NOT NULL, meaning_uz TEXT NOT NULL,
            ayah_count INTEGER NOT NULL, makki INTEGER NOT NULL, revelation_order INTEGER NOT NULL,
            page_start INTEGER NOT NULL, page_end INTEGER NOT NULL);
        CREATE TABLE ayah(id INTEGER PRIMARY KEY NOT NULL, surah INTEGER NOT NULL, ayah INTEGER NOT NULL, page INTEGER NOT NULL,
            page_end INTEGER NOT NULL, juz INTEGER NOT NULL, hizb INTEGER NOT NULL, rub INTEGER NOT NULL, sajda INTEGER NOT NULL,
            text TEXT NOT NULL, plain TEXT NOT NULL, uz TEXT NOT NULL,
            norm TEXT NOT NULL, norm_u TEXT NOT NULL, uz_norm TEXT NOT NULL);
        CREATE UNIQUE INDEX ayah_key ON ayah(surah, ayah);
        CREATE INDEX ayah_page ON ayah(page);
        CREATE TABLE line(page INTEGER NOT NULL, line INTEGER NOT NULL, kind INTEGER NOT NULL, surah INTEGER NOT NULL,
            centered INTEGER NOT NULL, width INTEGER NOT NULL, words TEXT NOT NULL, PRIMARY KEY(page, line));
    """)
    for c in chapters:
        s = c["id"]
        last = max(r["page_end"] for r in ayahs.values() if r["surah"] == s)
        db.execute("INSERT INTO surah VALUES(?,?,?,?,?,?,?,?,?)", (
            s, c["name_arabic"], SURAH_UZ[s - 1][0], SURAH_UZ[s - 1][1], c["verses_count"],
            1 if c["revelation_place"] == "makkah" else 0, c["revelation_order"], surah_first[s]["page"], last))
    fixture = []
    for i in range(1, total_ayahs + 1):
        r = ayahs[i]
        db.execute("INSERT INTO ayah VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)", (
            i, r["surah"], r["ayah"], r["page"], r["page_end"], r["juz"], r["hizb"], r["rub"], r["sajda"],
            r["text"], r["plain"], uz[i], normalize_ar(r["plain"]), normalize_ar(r["text"]), normalize_lat(uz[i])))
        if i % 10 == 1:
            fixture.append("\t".join([r["text"], normalize_ar(r["text"]), r["plain"], normalize_ar(r["plain"]), uz[i], normalize_lat(uz[i])]))
    for p in range(1, PAGES + 1):
        for ln in sorted(layout[p]):
            row = layout[p][ln]
            words = json.dumps([[t[0], t[1], t[2], t[3]] for t in row["words"]], ensure_ascii=False, separators=(",", ":"))
            db.execute("INSERT INTO line VALUES(?,?,?,?,?,?,?)", (p, ln, row["kind"], row["surah"] or 0, row["centered"], int(row.get("width", 0)), words))
    basmala = " ".join(t[2] for t in layout[1][2]["words"] if t[1] == 0) if layout[1].get(2) else ""
    meta = {
        "version": str(DATA_VERSION), "pages": str(PAGES), "ayahs": str(total_ayahs), "upem": str(upem),
        "ref_width": str(int(ref * upem)), "space": str(space), "basmala": basmala,
        "source": "1441-h. Madina mushafi (King Fahd majmuasi): so'zlar Quran.com API v4, qatorlar QCF V4 bet shriftlari enlari bo'yicha; KFGQPC Hafs matni; tarjima: Muhammad Sodiq Muhammad Yusuf",
        "font": "KFGQPC Uthmanic Script HAFS Ver.18",
    }
    db.executemany("INSERT INTO meta VALUES(?,?)", list(meta.items()))
    db.commit()
    db.execute("VACUUM")
    db.close()
    os.replace(tmp, OUT_DB)
    fx = os.path.join(ROOT, "core/engine/src/test/resources/normalize_fixture.tsv")
    os.makedirs(os.path.dirname(fx), exist_ok=True)
    with open(fx, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(fixture) + "\n")
    print("test namunasi:", fx, len(fixture), "qator")
    print("tayyor:", OUT_DB, os.path.getsize(OUT_DB) // 1024, "KB; shrift", len(font) // 1024, "KB")
    print("basmala:", basmala)


if __name__ == "__main__":
    main()
