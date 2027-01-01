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
- `quran.db`: 604 bet, 6236 oyat, 114 sura; har betning 15 qatori quran.com V1 (1405-h. Madina mushafi) joylashuvidan, matn KFGQPC Hafs; o'zbekcha tarjima — Muhammad Sodiq Muhammad Yusuf.
- Duolar matni `tools/duas/build_duas.py` bilan ochiq bazadan olingan va tozalangan (NFC, tatvilsiz); qunut, saharlik, iftorlik va Qadr kechasi duolari qo'shimcha manbalar bilan solishtirilgan.

### Android
- Room 2 → 3 migratsiyasi: Robolectric testida eski v2 baza (aynan eski sxema) ochilib, betlar, o'qishlar va sessiyalar saqlangani tekshirildi.
- `:app:assembleRelease`, `:app:lintRelease` (0 xato), `:app:testReleaseUnitTest` — shu yerda o'tdi.
- GitHub Actions (run 8): build → test → lint → imzolash → `test-8` pre-release (`SahifaSanogi.apk` + `version.json`) — hammasi o'tdi. Aniq mushaf shrifti release'i `mushaf-v1` yaratildi: `mushaf-v1.zip` 53 107 226 bayt, 604 fayl, SHA-256 `mushaf-v1.json`da.
- Emulyatorsiz rasmlar (Robolectric, `Shots.kt`, 9 ta sinov klassi): yorug', qorong'i, 320 dp + 130% yozuv, klaviatura ochiq (qidiruvda 7 natija ko'rinadi), bo'sh holat — hamma asosiy ekran; oyat raqamlari bezak ichida to'g'ri tartibda (`ShotsAyahMark`).
- `tools/verify.py`: R.string kalitlari, format argumentlari, importlar, opt-in'lar, taqiqlangan konstruksiyalar, PendingIntent, yml ASCII, repoda sir yo'qligi — 0 xato.

## IMPLEMENTED-UNVERIFIED (telefonda sinalmagan)
- Mushaf o'quvchi: 604 bet varaqlash (o'ngdan chapga), oyatni bosib turish varag'i (saqlash, nusxalash, tinglash, tarjima), tarjima sahifasi, kunduzgi/sepiya/tungi bet, ekran o'chmasligi.
- Aniq bosma mushaf: 604 bet shrifti (QCF V1) yuklab olish — foizli, uzilsa davom etadi, SHA-256 tekshiriladi. Shrift to'plami GitHub Release `mushaf-v1`'da.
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
- `INTERNET` yangi qo'shildi: tilovat audiosi, aniq mushaf shrifti va yangilanish uchun. Qur'on matni, tarjima va duolar ilova ichida, internetsiz ishlaydi.

## 2.0 dan o'tish
- 3.0 xuddi shu kalit bilan imzolanadi, shuning uchun 2.0 ustidan o'rnatiladi va ma'lumot saqlanadi (Room 2 → 3 migratsiyasi). 2.0 da yangilovchi yo'q, shuning uchun birinchi marta qo'lda o'rnatiladi, keyingilari o'zi keladi.
