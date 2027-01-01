#!/usr/bin/env python3
"""Loyiha uchun statik tekshiruv: build'dan oldin tez topiladigan xatolarni ushlaydi.

Ishlatish:  python3 tools/verify.py   (loyiha ildizidan)
Chiqish kodi 0 — xato yo'q, 1 — xatolar bor.
"""
import os
import re
import sys
import xml.etree.ElementTree as ET

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
APP_SRC = os.path.join(ROOT, "app", "src", "main")
PKG = "uz.abdulaziz.quronsanoq"
errors = []
warnings = []


def err(msg):
    errors.append(msg)


def kotlin_files():
    for base in [os.path.join(ROOT, "app", "src"), os.path.join(ROOT, "core")]:
        for dp, _, fns in os.walk(base):
            if "/build/" in dp + "/":
                continue
            for fn in fns:
                if fn.endswith(".kt") or fn.endswith(".kts"):
                    yield os.path.join(dp, fn)
    for fn in ["build.gradle.kts", "settings.gradle.kts"]:
        yield os.path.join(ROOT, fn)


def text_files():
    for dp, _, fns in os.walk(ROOT):
        if "/.git" in dp or "/build" in dp or "/.gradle" in dp or "/signing" in dp:
            continue
        for fn in fns:
            if fn.endswith((".kt", ".kts", ".xml", ".yml", ".md", ".properties", ".pro", ".py")):
                yield os.path.join(dp, fn)


def rel(p):
    return os.path.relpath(p, ROOT)


# 1) BOM va ko'rinmas belgilar
INVISIBLE = {0xFEFF: "BOM", 0x00A0: "NBSP", 0x200B: "ZWSP", 0x200C: "ZWNJ", 0x200D: "ZWJ", 0x2060: "WJ", 0x202F: "NNBSP"}
for f in text_files():
    data = open(f, "rb").read()
    if data.startswith(b"\xef\xbb\xbf"):
        err(f"{rel(f)}: fayl boshida BOM")
    try:
        txt = data.decode("utf-8")
    except UnicodeDecodeError:
        err(f"{rel(f)}: UTF-8 emas")
        continue
    for i, line in enumerate(txt.splitlines(), 1):
        for ch in line:
            if ord(ch) in INVISIBLE:
                err(f"{rel(f)}:{i}: ko'rinmas belgi {INVISIBLE[ord(ch)]}")

# 2) Workflow faqat ASCII
for dp, _, fns in os.walk(ROOT):
    if "/.git" in dp:
        continue
    for fn in fns:
        if fn.endswith((".yml", ".yaml")):
            p = os.path.join(dp, fn)
            for i, line in enumerate(open(p, encoding="utf-8", errors="replace").read().splitlines(), 1):
                if any(ord(c) > 127 for c in line):
                    err(f"{rel(p)}:{i}: ASCII bo'lmagan belgi")

# 3) Resurslar
strings = {}
arrays = set()
res_dir = os.path.join(APP_SRC, "res")
for dp, _, fns in os.walk(res_dir):
    for fn in fns:
        if not fn.endswith(".xml"):
            continue
        p = os.path.join(dp, fn)
        try:
            tree = ET.parse(p)
        except ET.ParseError as e:
            err(f"{rel(p)}: XML xato: {e}")
            continue
        if os.path.basename(dp).startswith("values"):
            for el in tree.getroot():
                name = el.get("name")
                if el.tag == "string":
                    raw = "".join(el.itertext())
                    if name in strings and os.path.basename(dp) == "values":
                        err(f"strings: takroriy kalit {name}")
                    if os.path.basename(dp) == "values":
                        strings[name] = raw
                elif el.tag == "string-array":
                    arrays.add(name)

PLACEHOLDER = re.compile(r"%(\d+)\$([-#+ 0,(]*\d*(?:\.\d+)?)([sdfxXc])")
string_specs = {}
for name, raw in strings.items():
    # apostrof qochirilganmi
    if re.search(r"(?<!\\)'", raw):
        err(f"strings/{name}: qochirilmagan apostrof")
    if re.search(r'(?<!\\)"', raw):
        err(f"strings/{name}: qochirilmagan qo'shtirnoq")
    specs = {int(m.group(1)): m.group(3) for m in PLACEHOLDER.finditer(raw)}
    stripped = PLACEHOLDER.sub("", raw)
    if specs:
        leftover = stripped.replace("%%", "")
        if "%" in leftover:
            err(f"strings/{name}: argumentli matnda yolg'iz % (%% bo'lishi kerak)")
        if sorted(specs) != list(range(1, len(specs) + 1)):
            err(f"strings/{name}: argument raqamlari ketma-ket emas: {sorted(specs)}")
    else:
        if "%" in raw:
            err(f"strings/{name}: argumentsiz matnda % belgisi")
    string_specs[name] = specs

# 4) Kotlin manbalarini yig'ish
sources = {f: open(f, encoding="utf-8").read() for f in kotlin_files() if os.path.exists(f)}

# 4a) R.string / R.array kalitlari
used_strings = set()
for f, src in sources.items():
    for m in re.finditer(r"R\.string\.([a-zA-Z0-9_]+)", src):
        used_strings.add(m.group(1))
        if m.group(1) not in strings:
            err(f"{rel(f)}: R.string.{m.group(1)} topilmadi")
    for m in re.finditer(r"R\.array\.([a-zA-Z0-9_]+)", src):
        if m.group(1) not in arrays:
            err(f"{rel(f)}: R.array.{m.group(1)} topilmadi")
for xmlf in [os.path.join(APP_SRC, "AndroidManifest.xml")] + [
    os.path.join(dp, fn) for dp, _, fns in os.walk(res_dir) for fn in fns if fn.endswith(".xml")
]:
    for m in re.finditer(r"@string/([a-zA-Z0-9_]+)", open(xmlf, encoding="utf-8").read()):
        used_strings.add(m.group(1))
        if m.group(1) not in strings:
            err(f"{rel(xmlf)}: @string/{m.group(1)} topilmadi")
for name in strings:
    if name not in used_strings:
        warnings.append(f"strings/{name}: ishlatilmagan")


def split_args(s, start):
    """s[start] '(' dan keyingi pozitsiya. Yuqori darajadagi argumentlar ro'yxatini qaytaradi."""
    depth = 0
    args, cur = [], []
    i = start
    in_str = False
    while i < len(s):
        c = s[i]
        if in_str:
            cur.append(c)
            if c == "\\":
                cur.append(s[i + 1])
                i += 2
                continue
            if c == '"':
                in_str = False
        elif c == '"':
            in_str = True
            cur.append(c)
        elif c in "([{":
            depth += 1
            cur.append(c)
        elif c in ")]}":
            if depth == 0:
                args.append("".join(cur).strip())
                return args
            depth -= 1
            cur.append(c)
        elif c == "," and depth == 0:
            args.append("".join(cur).strip())
            cur = []
        else:
            cur.append(c)
        i += 1
    return args


STRINGY = re.compile(r'(^".*"$)|formatTime\(|DurationFormat\.clock\(|months\[|weekdays\[|\bword\b|VERSION_NAME|stringResource\(')
INTY = re.compile(r"(\.size$|Count$|count$|\.toInt\(\)$|^\d+$|minutes\(|\.current$|\.longest$|Readings$|\.page$|\.rep$|juz$|\.juz$|first$|last$|^page$|pending$|^lo$|^hi$|Hour$|Minute$|^v$|^it$|\.dayOfMonth$|Pages$|Minutes$|^total$|^goal$|^streak$|^minutes$|change$|\.readCount$|\.pageNumber$|^start$|^count$|^reps$|percent$|^juz$|^g$|^p$|^k$|^t$|/ 3_600_000L$|% 60L$|repsPerPage$|totalReadings$|currentRep$|completedReadings$|nextPage$|target$|\.target$|monthSamples$|goalMinutes$|-change$|toInt\(\)$|^5$)")

# 4b) Format argumentlari soni va turlari
for f, src in sources.items():
    for m in re.finditer(r"\b(stringResource|getString)\(\s*R\.string\.([a-zA-Z0-9_]+)", src):
        name = m.group(2)
        if name not in string_specs:
            continue
        open_idx = src.index("(", m.start()) + 1
        args = split_args(src, open_idx)
        fmt_args = args[1:]
        specs = string_specs[name]
        line = src.count("\n", 0, m.start()) + 1
        if len(fmt_args) != len(specs):
            err(f"{rel(f)}:{line}: {name} — {len(specs)} ta argument kerak, {len(fmt_args)} ta berilgan")
            continue
        for idx, a in enumerate(fmt_args, 1):
            t = specs[idx]
            if t == "d" and STRINGY.search(a):
                err(f"{rel(f)}:{line}: {name} %{idx}$d ga matn berilgan: {a}")
            if t == "s" and INTY.search(a) and not STRINGY.search(a):
                err(f"{rel(f)}:{line}: {name} %{idx}$s ga son berilgan: {a}")
            if t == "f" and not re.search(r"(Float|averageCount|toFloat\(\))", a):
                warnings.append(f"{rel(f)}:{line}: {name} %f argumenti tekshirilsin: {a}")

# 4c) Ichki importlar mavjudligi
declared = {}
for f, src in sources.items():
    if not f.endswith(".kt"):
        continue
    pm = re.search(r"^package\s+([\w.]+)", src, re.M)
    if not pm:
        continue
    pkg = pm.group(1)
    names = set()
    for dm in re.finditer(
        r"^(?:@\w+(?:\([^)]*\))?\s+)*(?:(?:private|internal|public|data|sealed|enum|abstract|open|inline|"
        r"suspend|const|lateinit|value|annotation|operator|infix|tailrec|override)\s+)*"
        r"(?:class|object|interface|fun|val|var|typealias)\s+(?:<[^>]+>\s+)?(?:[\w.]+\.)?(\w+)",
        src,
        re.M,
    ):
        names.add(dm.group(1))
    declared.setdefault(pkg, set()).update(names)
for f, src in sources.items():
    for im in re.finditer(r"^import\s+(" + re.escape(PKG) + r"[\w.]*)\.(\w+)\s*$", src, re.M):
        pkg, name = im.group(1), im.group(2)
        if name in ("R", "BuildConfig") and pkg == PKG:
            continue
        if name not in declared.get(pkg, set()):
            err(f"{rel(f)}: import {pkg}.{name} topilmadi")

# 4d) Opt-in talab qiladigan API'lar
OPTIN = {
    r"\bTopAppBar\(": "ExperimentalMaterial3Api",
    r"\bModalBottomSheet\(": "ExperimentalMaterial3Api",
    r"\brememberModalBottomSheetState\(": "ExperimentalMaterial3Api",
    r"\bTimePicker\(": "ExperimentalMaterial3Api",
    r"\brememberTimePickerState\(": "ExperimentalMaterial3Api",
    r"\bDatePicker\(": "ExperimentalMaterial3Api",
    r"\bFlowRow\(": "ExperimentalLayoutApi",
    r"\.combinedClickable\(": "ExperimentalFoundationApi",
    r"\.debounce\(": "FlowPreview",
}
for f, src in sources.items():
    for pat, marker in OPTIN.items():
        if re.search(pat, src) and not re.search(r"@OptIn\([^)]*" + marker, src):
            err(f"{rel(f)}: {pat} uchun @OptIn({marker}::class) yo'q")

# 4e) Taqiqlangan konstruksiyalar
FORBIDDEN = {
    r"!!": "!! operatori",
    r"\brunBlocking\b": "runBlocking",
    r"fallbackToDestructiveMigration": "fallbackToDestructiveMigration",
    r"\.reversed\(\)": "reversed() (asReversed() ishlating)",
    r"\.removeFirst\(\)": "removeFirst()",
    r"\.removeLast\(\)": "removeLast()",
}
for f, src in sources.items():
    if f.endswith("verify.py"):
        continue
    is_test = "/src/robo/" in f or "/src/test/" in f
    code = re.sub(r"//.*", "", src)
    code = re.sub(r'"(?:\\.|[^"\\])*"', '""', code)
    for pat, what in FORBIDDEN.items():
        if is_test and what == "runBlocking":
            continue  # testlarda ruxsat etilgan
        for m in re.finditer(pat, code):
            line = code.count("\n", 0, m.start()) + 1
            err(f"{rel(f)}:{line}: taqiqlangan {what}")
    for i, line in enumerate(code.splitlines(), 1):
        if re.search(r"\bmutableStateOf\(|\bmutableIntStateOf\(", line) and "remember" not in line:
            err(f"{rel(f)}:{i}: mutableStateOf remember'siz")
        if re.search(r"\btry\s*\{", line) and "@Composable" in src:
            pass

# 4f) Composable chaqiruvlar onClick/launch ichida emasligi (oddiy tekshiruv)
for f, src in sources.items():
    for m in re.finditer(r"(\bon[A-Z]\w*\s*=\s*\{|\.launch\s*\{|LaunchedEffect\([^)]*\)\s*\{|\.clickable\s*\{|\.clickable\([^)]*\)\s*\{)", src):
        start = src.index("{", m.start())
        depth, i = 0, start
        while i < len(src):
            if src[i] == "{":
                depth += 1
            elif src[i] == "}":
                depth -= 1
                if depth == 0:
                    break
            i += 1
        body = src[start:i]
        for bad in ["stringResource(", "MaterialTheme.", "LocalContext.current", "LocalView.current", "stringArrayResource("]:
            if bad in body:
                line = src.count("\n", 0, start) + 1
                err(f"{rel(f)}:{line}: {bad} lambda ichida chaqirilgan")

# 4g) PendingIntent FLAG_IMMUTABLE
for f, src in sources.items():
    for m in re.finditer(r"PendingIntent\.get\w+\(", src):
        args = split_args(src, m.end())
        if any("FLAG_IMMUTABLE" in a for a in args):
            continue
        # Hujjatlashtirilgan istisno: PackageInstaller natijasi uchun MUTABLE shart (docs/STATUS.md).
        before = src[max(0, m.start() - 600):m.start()]
        if "Istisno" in before and "FLAG_MUTABLE" in before:
            continue
        err(f"{rel(f)}: PendingIntent FLAG_IMMUTABLE'siz")

# 4j) Repoga sir kirmasin: ochiq kalit, parol, token
SECRET_PATTERNS = [
    (r"-----BEGIN (?:RSA |EC |OPENSSH |)PRIVATE KEY-----", "yopiq kalit"),
    (r"ghp_[A-Za-z0-9]{30,}", "GitHub tokeni"),
    (r"(?i)storePassword\s*=\s*\"[^\"]+\"", "kod ichida kalit paroli"),
    (r"(?i)keyPassword\s*=\s*\"[^\"]+\"", "kod ichida kalit paroli"),
]
for f in text_files():
    txt = open(f, encoding="utf-8", errors="replace").read()
    for pat, what in SECRET_PATTERNS:
        if re.search(pat, txt) and not f.endswith("verify.py"):
            err(f"{rel(f)}: {what}")
for dp, _, fns in os.walk(ROOT):
    if "/.git" in dp or "/build" in dp:
        continue
    for fn in fns:
        if fn.endswith((".jks", ".keystore")) or (fn.endswith(".p12") and not fn.endswith(".gpg")):
            err(f"{rel(os.path.join(dp, fn))}: ochiq imzo kaliti repoda")

# 4h) Glance faylida faqat androidx.glance importlari
for f, src in sources.items():
    if "androidx.glance" in src:
        for im in re.finditer(r"^import\s+(androidx\.[\w.]+)", src, re.M):
            if not im.group(1).startswith("androidx.glance."):
                err(f"{rel(f)}: Glance faylida androidx.glance bo'lmagan import: {im.group(1)}")

# 4i) Room versiyasi o'zgarganda migration
for f, src in sources.items():
    vm = re.search(r"@Database\([^)]*version\s*=\s*(\d+)", src, re.S)
    if vm:
        version = int(vm.group(1))
        for v in range(1, version):
            if f"Migration({v}, {v + 1})" not in src:
                err(f"{rel(f)}: Migration({v}, {v + 1}) yo'q")

for w in warnings:
    print("OGOHLANTIRISH:", w)
for e in errors:
    print("XATO:", e)
print(f"\nNatija: {len(errors)} xato, {len(warnings)} ogohlantirish")
sys.exit(1 if errors else 0)
