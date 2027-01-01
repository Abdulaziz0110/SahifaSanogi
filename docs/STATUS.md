# Sahifa Sanog'i 3.0 — holat

Belgilar: **VERIFIED** — shu yerda yoki GitHub Actions'da test/yig'ish bilan tekshirilgan; **IMPLEMENTED-UNVERIFIED** — kod yozilgan, kompilyatsiya va emulyatorsiz rasmlardan o'tgan, lekin haqiqiy telefonda sinalmagan; **NOT-IMPLEMENTED** — qilinmagan.

## VERIFIED

### Mantiq (`:core:engine`, 43 ta JUnit test)
- Haqiqiy juz taqsimoti (604 betlik Madina mushafi), sekundomer, mashq rejasi, statistika, seriya.
- Zaxira formati: eski ilova (Gson) fayllari, v2 va yangi v3 (xatcho'plar, hifz holati, sevimli duolar) to'liq qaytadi, buzuq fayl rad etiladi.
- Arabcha matnni normallashtirish (harakatlarsiz, alif/ya/ta-marbuta shakllari) — Python'dagi baza yasovchi bilan 624 qatorli moslik testi.
- Qidiruv so'rovlari: `2:255`, `45-bet`, `30-juz`, sura nomi (lotin/arab), o'zbekcha va arabcha so'z.
- Mushaf qatorini kenglik bo'yicha tekislash (geometriya).
- Hifz rejasi: yangi dars (sabaq), yaqin takror (7 kun), eski takror (oraliqlar 1-2-4-7-12-20-30 kun), baholash, zaif betlar.
- Sinov: savol tanlash, "qaysi sura?" variantlari, javobda keyingi oyatlar soni.
- Qori tilovati rejasi (oyat va oraliqni takrorlash, basmala qo'shish; Fotiha va Tavbada yo'q).
- Yangilanish: `version.json` tahlili (SHA-256, versiya), 6 soatlik tekshiruv oralig'i.
- `duas.json`: 183 duo, 14 bo'lim, takror id yo'q, Qur'on oyatlari havolasi to'g'ri.

### Ma'lumot
- `quran.db` (ma'lumot versiyasi 3): 604 bet, 6236 oyat, 114 sura; har betning 15 qatori **1441-h. Madina mushafi** tartibida (Quran for Android'dagi nashr). Qatorlar quran.com so'zlari (sura bo'yicha olingan, `by_page` so'z tashlab ketgani uchun) va QCF V4 shrift enlari bo'yicha qayta tiklangan (`tools/quran/qcf1441.py`). Quran for Android `ayahinfo_1440.db` bilan solishtirildi (faqat tekshiruv uchun, ilovaga kirmaydi): **6236/6236** oyat belgisi, **112/112** sura sarlavhasi, **17/17** o'rtalangan qator bir xil. Matn KFGQPC Hafs; o'zbekcha tarjima — Muhammad Sodiq Muhammad Yusuf.
- Duolar matni `tools/duas/build_duas.py` bilan ochiq bazadan olingan va tozalangan (NFC, tatvilsiz); qunut, saharlik, iftorlik va Qadr kechasi duolari qo'shimcha manbalar bilan solishtirilgan.

### Android
- Room 2 → 3 migratsiyasi: Robolectric testida eski v2 baza (aynan eski sxema) ochilib, betlar, o'qishlar va sessiyalar saqlangani tekshirildi.
- `:app:assembleRelease`, `:app:lintRelease` (0 xato), `:app:testReleaseUnitTest` — shu yerda o'tdi.
- GitHub Actions (run 10): build → test → lint → imzolash → `test-10` pre-release (`SahifaSanogi.apk` 3.0.10 + `version.json`) — hammasi o'tdi; APK SHA-256 `version.json` bilan mos, imzo sertifikati test-9 bilan bir xil (`43d77e8d…5257`). 1441 shrift to'plami `mushaf-1441` Release'i CI'da yasaldi (`tools/quran/make_1441_pack.py`, fontTools 4.67.0): `mushaf-1441.zip` 52 847 809 bayt, 604 fayl, SHA-256 `mushaf-1441.json` bilan mos; 604 shriftning hammasida glif enlari baza hisobidagi bilan bir xil, COLR/CPAL yo'q. Eski `mushaf-v1` Release'i GitHub'da qoldi, ilova uni endi ishlatmaydi.
- Emulyatorsiz rasmlar (Robolectric, `Shots.kt`, 11 ta rasm klassi + `MigrationTest`): yorug', qorong'i, 320 dp + 130% yozuv, klaviatura ochiq (qidiruvda 7 natija ko'rinadi), bo'sh holat — hamma asosiy ekran; oyat raqamlari bezak ichida to'g'ri tartibda (`ShotsAyahMark`). Asl 1441 shrift bilan: 385-bet (Quran for Android rasmi bilan yonma-yon solishtirildi — qatorlar so'zma-so'z bir xil), 1–2-betlar, 42-bet tungi 320 dp (`ShotsPrint`, `ShotsPrintSmall`, `-PshotFonts=<v4mono papka>`); shrift bannerining 3 holati 320 dp + 130% yozuvda (`ShotsFontBanner`).
- `tools/verify.py`: R.string kalitlari, format argumentlari, importlar, opt-in'lar, taqiqlangan konstruksiyalar, PendingIntent, yml ASCII, repoda sir yo'qligi — 0 xato.

## IMPLEMENTED-UNVERIFIED (telefonda sinalmagan)
- Mushaf o'quvchi: 604 bet varaqlash (o'ngdan chapga), oyatni bosib turish varag'i (saqlash, nusxalash, tinglash, tarjima), tarjima sahifasi, kunduzgi/sepiya/tungi bet, ekran o'chmasligi.
- Asl mushaf ko'rinishi (1441-h. nashr): 604 bet shrifti (≈53 MB) Wi-Fi'da o'zi yuklanadi, mobil internetda mushaf tepasidagi bannerdan; foizli, uzilsa qolgan joyidan davom etadi, SHA-256 va hajm tekshiriladi. Bet to'liq enda 15 qator, yashil oyat belgilari, bezakli sura sarlavhasi, bismilla bosma nusxadagidek. Shrift yuklanmaguncha ichki Hafs shrifti bilan ko'rsatiladi.
- Yodlash sinovi (yashirish rejimi): so'zma-so'z yoki oyatma-oyat ochish, baholash.
- Qori tilovati: 10 qori, oyat/oraliq takrori, oyatni kuzatib belgilash, bildirishnomada boshqaruv, internetsiz eshitish uchun kesh.
- Hifz: kunlik reja, xarita (604 bet), sinov, reja sozlamalari.
- Duolar: bo'limlar, varaqlash, sanagich (tebranish bilan), sevimlilar, qidiruv, nusxalash/ulashish.
- O'zi yangilanish: ochilganda (6 soatda bir) tekshiradi, fonda yuklaydi, Android 12+ da so'ramasdan o'rnatadi (`USER_ACTION_NOT_REQUIRED`), ilova ishlatilayotganda o'rnatmaydi, o'rnatishdan oldin avtomatik zaxira oladi. "Nima yangi" oynasi, "Muammoni nusxalash" tugmasi.
- Vidjet, kunlik eslatma, faylga zaxira va avto-zaxira (eski funksiyalar, yangi ko'rinishda).

## NOT-IMPLEMENTED
- Tajvid ranglari va so'zma-so'z tilovat belgisi (faqat oyat darajasida belgilanadi).
- Google Drive API orqali to'g'ridan-to'g'ri sinxron (o'rniga tizim fayl oynasi orqali Drive'ga zaxira).
- Boshqa tillardagi tarjimalar (faqat o'zbekcha).

## Hujjatlashtirilgan istisno
- `update/Updater.kt`: PackageInstaller natijasi uchun PendingIntent Android 12+ da `FLAG_MUTABLE` — tizim o'rnatish holatini shu intentga yozadi, IMMUTABLE bo'lsa natija kelmaydi. Intent ilovaning o'z qabul qiluvchisiga aniq (explicit) yo'naltirilgan.

## Ruxsatlar
- `INTERNET`: tilovat audiosi, asl mushaf shrifti va yangilanish uchun. Qur'on matni, tarjima va duolar ilova ichida, internetsiz ishlaydi.
- `ACCESS_NETWORK_STATE` (yangi): shrift to'plamini faqat Wi-Fi'da (pulsiz tarmoqda) o'zi yuklash uchun.

## Shriftlar litsenziyasi
- Bet shriftlari: King Fahd majmuasi (KFGQPC) QCF V4, quran.com orqali. Shrift ichida: "All rights reserved", "NOT FOR SALE" — faqat bepul, notijorat ilovada ishlatiladi. Repoga qo'shilmaydi, faqat `mushaf-1441` Release'idan yuklanadi.
- Sura nomlari shrifti `res/font/sura_names.ttf`: quran.com-frontend-next (MIT, IcoMoon).
- Ichki matn shrifti: KFGQPC Uthmanic Hafs.

## 2.0 dan o'tish
- 3.0 xuddi shu kalit bilan imzolanadi, shuning uchun 2.0 ustidan o'rnatiladi va ma'lumot saqlanadi (Room 2 → 3 migratsiyasi). 2.0 da yangilovchi yo'q, shuning uchun birinchi marta qo'lda o'rnatiladi, keyingilari o'zi keladi.
