# Sahifa Sanog'i 2.0 — holat

Belgilar: **VERIFIED** — kompilyatsiya qilinib testlar bilan tekshirilgan; **IMPLEMENTED-UNVERIFIED** — kod yozilgan, statik tekshiruvdan o'tgan, lekin Android build/qurilmada hali sinalmagan; **NOT-IMPLEMENTED** — qilinmagan.

## VERIFIED (kotlinc 2.1.0 + JUnit, 27 test)
- Haqiqiy juz taqsimoti (604 betlik Madina mushafi): 1-, 7-, 11-juz 21 bet; 6-, 10-juz 19 bet; 30-juz 23 bet; qolganlari 20 bet. Boshqa bet soni uchun nisbiy taqsimot.
- Sekundomer mantig'i: pauza vaqti hisobga olinmaydi, o'qishni bekor qilish vaqtni qaytaradi.
- Mashq rejasi: betlar oralig'i, takrorlar, mushaf oxiridan 1-betga o'tish, bekor qilish.
- Statistika: o'rtacha/mediana/eng tez, 5 soniyadan qisqa tasodifiy bosishlar hisobga olinmaydi, tezlik darajasi, foizdagi o'zgarish, kunlik va bet bo'yicha o'rtachalar.
- Seriya (streak): bugun bajarilmagan bo'lsa kechadan sanaladi, eng uzun seriya, oy chegarasi.
- Zaxira formati: eski ilova (Gson) fayllari o'qiladi, yangi v2 format to'liq qaytadi, buzuq fayllar rad etiladi.
- Statik tekshiruv (`tools/verify.py`): barcha R.string kalitlari, format argumentlari soni va turi, ichki importlar, opt-in'lar, BOM/NBSP, taqiqlangan konstruksiyalar, Room migration, yml ASCII — 0 xato.

## VERIFIED (GitHub Actions, build-3)
- `:app:assembleRelease` — APK yig'ildi va doimiy kalit bilan imzolandi (release `build-3`).
- `:core:engine:test` va `:app:testReleaseUnitTest` — o'tdi.
- `:app:lintRelease` — 0 xato (vidjetdagi RestrictedApi xatosi tuzatildi).

## IMPLEMENTED-UNVERIFIED (kompilyatsiya qilingan, qurilmada hali sinalmagan)
- Compose + Material 3 yangi dizayn (zumrad/oltin/qog'oz palitra, tungi rejim).
- Bugun ekrani: kunlik vaqt maqsadi halqasi (standart 60 daqiqa), seriya, davom etish, tezlik, umumiy holat, e'tibor talab betlar, zaxira ogohlantirishi.
- Mashq: reja tuzish, katta "O'qidim" tugmasi, har bir o'qish vaqti, bet o'rtachasiga nisbatan farq, pauza, bekor qilish, ekran o'chmaydi, yakuniy xulosa.
- Betlar: to'r, juz filtri, qidiruv, ko'p tanlash, +1/qiymat/oraliq, bet kartasi (sekundomer tarixi bilan).
- Statistika: daraja, 7 kunlik ustunlar, 30 kunlik tezlik grafigi, 12 haftalik kalendar, juzlar xaritasi, sekin/tez betlar.
- Sozlamalar: maqsadlar, kunlik eslatma (WorkManager, bildirishnoma ruxsati tekshiriladi), eksport/import, avto-zaxira fayli (har kuni), xavfsizlik nusxalari (oxirgi 5 ta), TOZALASH bilan nolga tushirish.
- Bosh ekran vidjeti (Glance): bugungi daqiqalar va seriya.
- Room 1 -> 2 migration (pages jadvali o'zgarmaydi, ikki yangi jadval).
- Android Auto Backup qoidalari (baza + sozlamalar Google hisobiga).

## NOT-IMPLEMENTED
- Google Drive API orqali to'g'ridan-to'g'ri sinxron (Google hisobiga kirish talab qiladi). O'rniga: tizim fayl oynasi orqali Drive'dagi faylga eksport va avto-zaxira. Drive provayderi faylni qayta yozishga ruxsat bermasa, ilova buni "avto-zaxira yozilmadi" deb ko'rsatadi.

## Muhim: eski ilovadan o'tish
Eski APK GitHub runner'ning tasodifiy debug kaliti bilan imzolangan. Yangi APK doimiy kalit bilan imzolanadi, shuning uchun ustidan o'rnatib bo'lmaydi:
1. Eski ilovada **Sozlamalar -> Faylga eksport** (Google Drive'ga).
2. Eski ilovani o'chiring, yangisini o'rnating.
3. **Sozlamalar -> Zaxiradan tiklash** — eski fayl to'liq qabul qilinadi, juzlar to'g'ri qayta hisoblanadi.
