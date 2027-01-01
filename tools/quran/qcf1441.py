"""1441-h. Madina mushafi (King Fahd majmuasi) bet shriftlari bilan ishlash.

- mono(): QCF V4 bet shriftidan rangli tajvid qatlamlarini (COLR/CPAL) olib tashlab, faqat so'z shakllarini
  qoldiradi — matn bosma nusxadagidek bir rangda chiqadi; hinting ham olib tashlanadi (fayl kichrayadi).
- advances(): har bir belgining eni (so'z shakli = bosma nusxadagi so'z, oraliq bilan birga).
- reflow(): quran.com'dagi so'zlar ketma-ketligini 1441 nashrining qatorlariga bo'ladi. Bosma nusxada har bir
  to'liq qator bir xil enda bo'ladi, so'z shakllarining eni esa aynan bosma nusxadagidek — shuning uchun
  qatorlar soni ma'lum bo'lsa, eng tekis bo'linish yagona va aniq topiladi.
"""
import io

from fontTools import subset
from fontTools.ttLib import TTFont


def mono(data: bytes) -> bytes:
    src = TTFont(io.BytesIO(data))
    unicodes = list(src.getBestCmap().keys())
    opts = subset.Options()
    opts.drop_tables += ["COLR", "CPAL"]
    opts.hinting = False
    opts.layout_features = ["*"]
    opts.notdef_outline = True
    opts.glyph_names = False
    opts.name_IDs = ["*"]
    opts.name_languages = ["*"]
    font = TTFont(io.BytesIO(data))
    s = subset.Subsetter(opts)
    s.populate(unicodes=unicodes)
    s.subset(font)
    out = io.BytesIO()
    font.save(out)
    return out.getvalue()


def advances(data: bytes):
    """(upem, {kod: en}) — so'z kodlari bo'yicha."""
    f = TTFont(io.BytesIO(data))
    cmap = f.getBestCmap()
    hmtx = f["hmtx"]
    return f["head"].unitsPerEm, {cp: hmtx[g][0] for cp, g in cmap.items()}


def unit_width(code: str, adv: dict) -> int:
    total = 0
    for ch in code:
        w = adv.get(ord(ch))
        if w is None:
            raise KeyError(f"shriftda yo'q: U+{ord(ch):04X}")
        total += w
    return total


def reflow(widths, lines, target, last_short_ok=False, max_units=48, short_penalty=0.02):
    """[widths] ketma-ketligini aynan [lines] ta qatorga bo'ladi: har qator eni [target]ga eng yaqin.

    last_short_ok: segmentning oxirgi qatori qisqa bo'lishi mumkin (sura oxiri) — unda faqat sig'ishi shart.
    Natija: har qatordagi birliklar soni.
    """
    n = len(widths)
    if lines <= 0 or n < lines:
        raise ValueError(f"{n} so'zni {lines} qatorga bo'lib bo'lmaydi")
    pre = [0]
    for w in widths:
        pre.append(pre[-1] + w)
    inf = float("inf")
    # best[k][i] — birinchi i ta birlik k ta qatorga
    best = [[inf] * (n + 1) for _ in range(lines + 1)]
    back = [[-1] * (n + 1) for _ in range(lines + 1)]
    best[0][0] = 0.0
    for k in range(1, lines + 1):
        last = k == lines
        lo = k  # har qatorda kamida bitta birlik
        for i in range(lo, n - (lines - k) + 1):
            for j in range(max(k - 1, i - max_units), i):
                if best[k - 1][j] == inf:
                    continue
                w = pre[i] - pre[j]
                if last and last_short_ok and w < target:
                    # sura oxiri qisqa bo'lishi mumkin, lekin bosma nusxada deyarli hamma qator to'liq —
                    # qisqa qatorga kichik jarima: to'liq bo'linish bo'lsa, o'shani tanlaydi
                    c = short_penalty * (1 - w / target)
                else:
                    c = ((w - target) / target) ** 2
                v = best[k - 1][j] + c
                if v < best[k][i]:
                    best[k][i] = v
                    back[k][i] = j
    if best[lines][n] == inf:
        raise ValueError("bo'linish topilmadi")
    counts = []
    i = n
    for k in range(lines, 0, -1):
        j = back[k][i]
        counts.append(i - j)
        i = j
    counts.reverse()
    return counts, best[lines][n]


T_GLOBAL = 16.08  # em: 1441 bet shriftlarida to'liq qator eni (median)
T_RANGE = (15.85, 16.65)  # em: betlar orasidagi haqiqiy oraliq


def layout_pages(pages, base, upem=2500):
    """1441 nashri betlari tuzilishi (3-604 betlar; 1-2 betlar alohida bezakli).

    pages: {bet: [(sura, sura_boshimi, [birlik enlari])]} — bet so'zlari sura boshlanishida guruhlarga bo'lingan.
           Birlik — bo'linmaydigan so'z (qo'shib yozilgan bo'laklar bitta birlik).
    base:  {bet: [guruh qatorlari soni 1421 nashrida]} — qidiruv boshlanadigan nuqta (±1 qator).
    Qaytaradi: {bet: dict(top=ust blok qatorlari, counts=[guruh qatorlari], plan=[[qatordagi birliklar]],
               carry_in=oldingi betda qolgan blok qatorlari, carry_out=bet oxiriga qo'yilgan keyingi blok qatorlari)}

    Bosma nusxada betda 15 qator, to'liq qatorlar bir xil enda; sura sarlavhasi (9-suradan boshqasida basmala
    bilan) oldingi bet oxirida ham turishi mumkin. Har bet uchun eng tekis qatorli tuzilish tanlanadi
    (Viterbi, holat — oldingi bet oxirida qolgan sarlavha qatorlari).
    """
    import itertools

    def block_len(s):
        return 1 if s == 9 else 2

    tg = T_GLOBAL * upem
    lo, hi = T_RANGE[0] * upem, T_RANGE[1] * upem
    nums = sorted(pages)
    last = nums[-1]
    memo = {}

    def seg(p, gi, n, T, short_ok):
        key = (p, gi, n, round(T), short_ok)
        if key not in memo:
            widths = pages[p][gi][2]
            if n < 1 or len(widths) < n:
                memo[key] = (float("inf"), None, [])
            else:
                counts, cost = reflow(widths, n, T, last_short_ok=short_ok)
                lw, i = [], 0
                for li, c in enumerate(counts):
                    w = sum(widths[i:i + c])
                    i += c
                    lw.append((w, short_ok and li == n - 1 and w < T))
                memo[key] = (cost, counts, lw)
        return memo[key]

    def options(p, carry_in):
        gs = pages[p]
        nxt = pages.get(p + 1)
        next_start = bool(nxt) and nxt[0][1]
        s_next = nxt[0][0] if next_start else None
        total_w = sum(sum(g[2]) for g in gs)
        res = {}
        for counts in itertools.product(*[range(max(1, b - 1), b + 2) for b in base[p]]):
            top = 0
            if gs[0][1]:
                need = block_len(gs[0][0])
                if carry_in > need:
                    continue
                top = need - carry_in
            elif carry_in:
                continue
            used = top + sum(block_len(g[0]) for g in gs[1:]) + sum(counts)
            for carry_out in (0, 1, 2):
                if carry_out and (not next_start or carry_out > block_len(s_next)):
                    continue
                if used + carry_out != 15:
                    continue
                ends = [i < len(gs) - 1 or next_start or p == last for i in range(len(gs))]
                T = min(hi, max(lo, total_w / sum(counts)))
                best = None
                for _ in range(3):
                    cost = 0.05 * ((T - tg) / tg) ** 2 * 15
                    plan, full, ok = [], [], True
                    for gi, (c, e) in enumerate(zip(counts, ends)):
                        cst, cnt, lw = seg(p, gi, c, T, e)
                        if cnt is None:
                            ok = False
                            break
                        cost += cst
                        plan.append(cnt)
                        full += [w for w, short in lw if not short]
                    if not ok:
                        break
                    if best is None or cost < best[0]:
                        best = (cost, plan)
                    if not full:
                        break
                    T2 = min(hi, max(lo, sum(full) / len(full)))
                    if abs(T2 - T) < 1:
                        break
                    T = T2
                if best is None:
                    continue
                if carry_out not in res or best[0] < res[carry_out][0]:
                    res[carry_out] = (best[0], dict(top=top, counts=list(counts), plan=best[1],
                                                    carry_in=carry_in, carry_out=carry_out))
        return res

    state = {0: (0.0, [])}
    for p in nums:
        new = {}
        for cin, (c0, path) in state.items():
            for cout, (c1, info) in options(p, cin).items():
                v = c0 + c1
                if cout not in new or v < new[cout][0]:
                    new[cout] = (v, path + [(p, info)])
        if not new:
            raise ValueError(f"{p}-bet uchun tuzilish topilmadi")
        state = new
    if 0 not in state:
        raise ValueError("oxirgi bet ochiq qoldi")
    return dict(state[0][1])
