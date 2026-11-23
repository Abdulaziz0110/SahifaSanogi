# Sahifa Sanog'i

Qur'on betlarini o'qish sanog'i, kunlik vaqt maqsadi va bet-bet sekundomer statistikasi.

- Modullar: `:app` (Compose UI, Room, WorkManager, Glance), `:core:engine` (sof Kotlin mantiq + testlar).
- Build: `.github/workflows/android-build.yml` — push'da APK yig'iladi (`SahifaSanogi-apk` artifact), keyin testlar va lint (`reports` artifact).
- Imzo kaliti birinchi build'da `signing/release.jks` sifatida yaratilib commit qilinadi. Uni o'chirmang: aks holda keyingi APK eski ustidan o'rnatilmaydi.
- Tekshiruv: `python3 tools/verify.py`.
- Holat: `docs/STATUS.md`.
