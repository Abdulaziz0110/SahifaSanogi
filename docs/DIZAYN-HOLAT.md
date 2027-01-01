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
| Qur'on shrifti | KFGQPC Uthmanic Hafs v18 (ichida) + QCF V1 604 bet shrifti (ixtiyoriy yuklab olinadi, bosma mushaf bilan piksel-piksel bir xil) |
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
- [ ] Haqiqiy telefonda sinash (eski 2.0 ustiga o'rnatish, audio, shrift yuklash, o'zi yangilanish)

## Ishni davom ettirish

1. `python3 tools/verify.py` — 0 xato bo'lishi kerak.
2. `gradle :core:engine:test :app:assembleRelease :app:lintRelease`
3. Rasmlar: `gradle -Probo=1 -ProboRepo=<google mirror> -Pshots=/papka :app:testDebugUnitTest --tests '*Shots*'`
