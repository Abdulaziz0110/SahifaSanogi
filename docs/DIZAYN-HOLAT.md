# Sahifa Sanog'i 3.0 — dizayn va ish holati

Ish uzilib qolsa, shu fayldan davom etiladi. Branch: `mushaf-v3`.

## Qiyofa kartasi

| | |
|---|---|
| Haqiqiy narsa | Madina mushafi: to'q yashil charm muqova, oltin naqsh, fil suyagi rang varaqlar, qizil ipak xatcho'p (lenta) |
| Ranglar (yorug') | varaq `#FBF7EC`, karta `#FFFEFA`, muqova `#0F4A3A`, oltin `#7A5B12` / yorqin oltin `#E4C477`, lenta `#A3222E`, asosiy `#0F6B52` |
| Ranglar (qorong'i) | varaq `#0E1412`, karta `#18211E`, muqova `#123B30`, asosiy `#7FCBAF`, lenta `#E86A73` |
| Matn shrifti | Manrope (520/640/780), lotin, tabular raqam |
| Sarlavha va raqam | Literata (560/700), tabular raqam |
| Qur'on shrifti | KFGQPC Uthmanic Hafs v18 (ichida) + 1441-h. Madina nashri 604 bet shrifti (QCF V4, rangli qatlamlarsiz; Wi-Fi'da o'zi yuklanadi) |
| Duo shrifti | Amiri (Hafs shrifti «،» belgisini bezak qilib chizadi) |
| Burchak | kartalar 20 dp, tugmalar kapsula 56 dp |
| Menyu | pastda yashil muqova paneli, 4 bo'lim: Bugun · Qur'on · Hifz · Duolar |
| Ikonka | Phosphor regular, tanlanganda fill |
| Ilova belgisi | yashil muqova, oltin 8 qirrali yulduz (۞), qizil lenta |
| Esda qoladigan element | **qizil lenta**: menyuda tanlangan bo'lim, betdagi xatcho'p, "Davom etish" kartasi |

Kontrast: `tools/gen_theme.py` 30 juftni tekshiradi, hammasi ≥ 4.5:1.

## Eski ekranlar tahlili (build-7 rasmlari)

| Ekran | Nima uchun kiriladi | Noqulay | Olib tashlanadi |
|---|---|---|---|
| Bugun | bugungi daqiqa, mashq | ko'p izoh matni, zaxira ogohlantirishi doim turadi, Qur'on yo'q | izoh gaplari, doimiy ogohlantirish |
| Betlar | bet sanog'i | faqat raqamlar, matn yo'q | "bosib turing" yozuvi |
| Statistika | tezlik | har grafikda tushuntirish gapi; menyuda joy egallaydi | tushuntirishlar, menyudagi tugma |
| Sozlamalar | maqsad | "Mushafdagi jami betlar" texnik maydoni; menyuda | betlar soni maydoni, menyudagi tugma |
| Mashq rejasi | reja | uzun tushuntirish paragrafi | paragraf |
| Mashq | sekundomer | bet matni ko'rinmaydi | — |

## Ekranlar ro'yxati va holati

- [x] Engine: qidiruv, mushaf joylashuvi, hifz rejasi, sinov, audio reja, yangilanish, duolar, zaxira v3 (42 test)
- [x] Ma'lumot: quran.db (604 bet, 6236 oyat, tarjima), duas.json (183 duo)
- [x] Dizayn to'plami: `ui/kit/Kit.kt` (tugma, karta, qator, varaq, lenta, halqa, chip, qidiruv maydoni, bo'sh holat, dialog), `ui/kit/Nav.kt` (muqova menyusi)
- [x] Bugun
- [x] Qur'on: suralar / juzlar / saqlanganlar / qidiruv
- [x] O'quvchi: mushaf beti (Canvas), oyat varag'i, yashirish rejimi, audio paneli, ko'rinish varag'i, tarjima
- [x] Hifz: reja, xarita, sinov (3 xil savol)
- [x] Duolar: bo'limlar, duo (varaqlash, sanagich), sevimlilar, qidiruv
- [x] Sanoq (eski Betlar), Mashq (haqiqiy bet bilan), Statistika, Sozlamalar
- [x] Dialoglar (SahifaDialog), vidjet, ilova belgisi (gen_launcher.py)
- [x] Yangilovchi, Nima yangi, Muammoni nusxalash
- [x] Rasmlar: yorug', qorong'i, klaviatura, katta yozuv + 320 dp, bo'sh — Robolectric (`Shots.kt`, har klass alohida JVM)
- [x] Mushaf beti 1441 (Quran for Android'dagidek): to'liq enda 15 qator, yashil oyat belgisi, bezakli sarlavha, ixcham bismilla, 1–2-betlar ramkada — rasm bilan solishtirildi
- [x] Shrift banneri: taklif / foiz / xato turi, 320 dp + 130% yozuvda sinmaydi
- [ ] Haqiqiy telefonda sinash (eski 2.0 ustiga o'rnatish, audio, shrift yuklash, o'zi yangilanish)

## Ishni davom ettirish

1. `python3 tools/verify.py` — 0 xato bo'lishi kerak.
2. `gradle :core:engine:test :app:assembleRelease :app:lintRelease`
3. Rasmlar: `gradle -Probo=1 -ProboRepo=<google mirror> -Pshots=/papka :app:testDebugUnitTest --tests '*Shots*'`

## Mushaf beti (1441) — o'lchovlar

Quran for Android (`com.quran.labs.androidquran`, standart nashr `madani_1441_lines`) rasmi va `ayahinfo_1440.db` bilan solishtirib olingan:

- Oddiy bet: to'liq qator ≈16.08 em (haqiqiy oraliq 15.85–16.65), shrift o'lchami shu qator ekran eniga teng bo'ladigan qilib tanlanadi; chetlar eni 2.2%.
- 1–2-betlar: qator ≈14.88 em (≈8% yirik), o'rtada, bezakli ramka ichida; sarlavha 3-qatorda, matn 5–11-qatorlarda.
- Harf siyohining o'rtasi tayanch chizig'idan 0.36 em yuqorida — qator o'rtasiga shu bo'yicha qo'yiladi.
- Oyat belgisi: radius bet enining 2.5% i, raqam 3.75% (3 xonali 3%), halqa va to'q yashil raqam.
- Bismilla: 1-bet shriftidagi so'zlar o'z oralig'ida (bet enining ≈40% i), o'rtada.
- Sura sarlavhasi: o'zimiz chizgan ramka (ikki chiziq, qayrilgan yozuv maydoni, 12 bargli gullar), nom `sura_names.ttf` bilan.

