package uz.abdulaziz.quronsanoq.robo

import android.app.Activity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode
import uz.abdulaziz.quronsanoq.MainActivity
import uz.abdulaziz.quronsanoq.QuronApp
import uz.abdulaziz.quronsanoq.engine.HifzRating
import uz.abdulaziz.quronsanoq.engine.HifzStatus

class ShotApp : QuronApp() {
    override fun onCreate() {
        WorkManagerTestInitHelper.initializeTestWorkManager(this, Configuration.Builder().setExecutor(SynchronousExecutor()).build())
        super.onCreate()
    }
}

/**
 * Yangi ekranlarni rasmga olish (namuna ma'lumot bilan).
 * gradle -Probo=1 -Pshots=/papka :app:testDebugUnitTest --tests '*Shots*'
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w393dp-h852dp-notnight-xhdpi", application = ShotApp::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
abstract class ShotBase : Kit() {

    /** Asl mushaf shriftlari (tools/quran/make_1441_pack.py keshi) bo'lsa, shu betlar uchun qo'yiladi. */
    protected fun installPrintFonts(pages: List<Int>): Boolean {
        val src = System.getProperty("shotFonts")?.takeIf { it.isNotBlank() }?.let { java.io.File(it) } ?: return false
        if (!src.isDirectory) return false
        val app = ApplicationProvider.getApplicationContext<QuronApp>()
        val dir = java.io.File(app.filesDir, "mushaf_1441").apply { mkdirs() }
        for (p in pages) java.io.File(src, "p$p.ttf").takeIf { it.exists() }?.copyTo(java.io.File(dir, "p$p.ttf"), overwrite = true)
        java.io.File(dir, "ok-1").writeText("test")
        app.container.mushafFonts.refresh()
        return true
    }

    protected fun seed(dark: Boolean = false, empty: Boolean = false, lastPage: Int = 42) {
        val app = ApplicationProvider.getApplicationContext<QuronApp>()
        val c = app.container
        c.settings.setThemeMode(if (dark) 2 else 1)
        c.settings.lastSeenVersion = uz.abdulaziz.quronsanoq.BuildConfig.VERSION_CODE
        if (empty) return
        runBlocking {
            c.repository.ensureInitialized()
            c.settings.setLastPage(lastPage, System.currentTimeMillis())
            c.settings.setHifz(1, 10, true)
            // 30-juzning oxirgi betlari yodlangan, biri zaif, bittasi yodlanmoqda
            c.hifz.setStatus((590..604).toList(), HifzStatus.MEMORIZED)
            c.hifz.setStatus(listOf(589), HifzStatus.LEARNING)
            c.hifz.rate(596, HifzRating.FORGOT)
            c.bookmarks.saveAyah(2, 255, 42, "Har kuni ertalab")
            c.bookmarks.savePage(50)
            c.bookmarks.saveSurah(36)
            c.duas.setFavorite("tong_sayyid", true)
            c.duas.setFavorite("namoz_qunut", true)
            val sid = c.repository.startSession()
            for (p in 40..45) c.repository.recordReading(sid, p, 95_000L + p * 1000L, 40 * 60_000L)
            c.repository.finishSession(sid, 40 * 60_000L)
            c.repository.setRange(1, 30, 20)
        }
    }

    protected fun launch(ready: String = "Baqara surasi"): Pair<org.robolectric.android.controller.ActivityController<MainActivity>, Activity> {
        val ctl = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = ctl.get()
        waitFor(20_000, ready) { has(a, ready) }
        settle(1200)
        return ctl to a
    }
}

class ShotsLight : ShotBase() {
    @Test
    fun light() {
        seed()
        val (ctl, a) = launch()
        shot(a, "new_01_bugun")
        scroll(a, 900f)
        shot(a, "new_02_bugun_past")

        click(a, "Qur'on")
        settle(1500)
        shot(a, "new_03_quran_suralar")
        click(a, "Juzlar")
        shot(a, "new_04_quran_juzlar")
        click(a, "Saqlangan")
        shot(a, "new_05_saqlangan")

        click(a, "Hifz")
        settle(1500)
        shot(a, "new_06_hifz")
        click(a, "Xarita")
        settle(1500)
        shot(a, "new_07_hifz_xarita")
        click(a, "Orqaga")
        click(a, "Sinov")
        settle(2000)
        shot(a, "new_08_sinov")
        click(a, "Javobni ko'rish")
        shot(a, "new_09_sinov_javob")
        click(a, "Qaysi sura?")
        settle(1200)
        shot(a, "new_10_sinov_sura")
        click(a, "Orqaga")

        click(a, "Duolar")
        settle(2000)
        shot(a, "new_11_duolar")
        click(a, "Namozda", nth = 1) // 0 — sevimlilardagi qator, 1 — bo'lim kartasi
        settle(1000)
        shot(a, "new_12_duo_bolim")
        click(a, "Qunut duosi (vitr)")
        settle(1200)
        shot(a, "new_13_duo")
        click(a, "O'qidim")
        click(a, "Orqaga")
        click(a, "Orqaga")

        click(a, "Bugun")
        click(a, "Davom etish")
        settle(1500)
        shot(a, "new_14_mushaf_42")
        click(a, "Tarjima")
        settle(1500)
        shot(a, "new_15_tarjima")
        click(a, "Baqara, 2:253")
        settle(1200)
        shot(a, "new_16_oyat_varagi")
        close(null)
        ctl.pause().stop().destroy()
    }
}

class ShotsReader : ShotBase() {
    @Test
    fun readerModes() {
        seed()
        val (ctl, a) = launch()
        click(a, "Davom etish")
        settle(5000) // tugmalar o'zi yashirinadi — toza bet (Quran for Android'dagidek)
        shot(a, "new_14b_mushaf_toza")
        tapAt(a, 0.5f, 0.55f)
        click(a, "Yodlash sinovi")
        settle(800)
        repeat(12) { click(a, "Keyingi so'z", wait = 150) }
        click(a, "Oyat")
        settle(600)
        shot(a, "new_17_yodlash_sinovi")
        click(a, "Yodlash sinovi")
        click(a, "Ko'rinish va tinglash")
        settle(800)
        shot(a, "new_18_korinish")
        close(null)
        ctl.pause().stop().destroy()
    }
}

class ShotsOther : ShotBase() {
    @Test
    fun otherScreens() {
        seed()
        val (ctl, a) = launch()
        click(a, "Statistika")
        settle(1500)
        shot(a, "new_19_statistika")
        click(a, "Orqaga")
        click(a, "Sozlamalar")
        settle(1200)
        shot(a, "new_20_sozlamalar")
        scroll(a, 1400f)
        shot(a, "new_21_sozlamalar_past")
        click(a, "Orqaga")
        click(a, "Betlar sanog'i")
        settle(1500)
        shot(a, "new_22_sanoq")
        click(a, "Orqaga")
        click(a, "Mashq")
        settle(1500)
        shot(a, "new_23_mashq_reja")
        click(a, "Boshlash")
        settle(2500)
        click(a, "Boshlash")
        settle(1500)
        shot(a, "new_24_mashq")
        close(null)
        ctl.pause().stop().destroy()
    }
}

class ShotsSearch : ShotBase() {
    @Test
    fun search() {
        seed()
        val (ctl, a) = launch()
        click(a, "Qur'on")
        click(a, "Qidiruv")
        settle(800)
        keyboard = true
        shot(a, "new_25_qidiruv_bosh")
        write(a, "Sura, oyat", "rahmat")
        settle(2500)
        shot(a, "new_26_qidiruv_natija")
        keyboard = false
        close(null)
        ctl.pause().stop().destroy()
    }
}

class ShotsDark : ShotBase() {
    @Test
    fun dark() {
        seed(dark = true)
        val (ctl, a) = launch()
        shot(a, "dark_01_bugun")
        click(a, "Davom etish")
        settle(5000)
        shot(a, "dark_02_mushaf")
        tapAt(a, 0.5f, 0.55f)
        click(a, "Orqaga")
        click(a, "Hifz")
        settle(1500)
        shot(a, "dark_03_hifz")
        click(a, "Duolar")
        settle(1500)
        shot(a, "dark_04_duolar")
        close(null)
        ctl.pause().stop().destroy()
    }
}

@Config(sdk = [34], qualifiers = "w320dp-h640dp-notnight-xhdpi", application = ShotApp::class)
class ShotsSmall : ShotBase() {
    @Test
    fun smallScreenLargeText() {
        RuntimeEnvironment.setFontScale(1.3f)
        seed()
        val (ctl, a) = launch()
        shot(a, "small_01_bugun")
        click(a, "Qur'on")
        settle(1500)
        shot(a, "small_02_quran")
        click(a, "Duolar")
        settle(1500)
        shot(a, "small_03_duolar")
        click(a, "Bugun")
        click(a, "Davom etish")
        settle(1500)
        shot(a, "small_04_mushaf")
        close(null)
        ctl.pause().stop().destroy()
    }
}

class ShotsEmpty : ShotBase() {
    @Test
    fun emptyState() {
        seed(empty = true)
        val (ctl, a) = launch("O'qishni boshlang")
        shot(a, "empty_01_bugun")
        click(a, "Hifz")
        settle(1500)
        shot(a, "empty_02_hifz")
        click(a, "Qur'on")
        click(a, "Saqlangan")
        shot(a, "empty_03_saqlangan")
        close(null)
        ctl.pause().stop().destroy()
    }
}

/** Asl 1441 shrifti bilan betlar: 385 (Qasas boshi), 1–2 (Fotiha, Baqara), tungi ko'rinish. */
class ShotsPrint : ShotBase() {
    @Test
    fun printPages() {
        seed(lastPage = 385)
        org.junit.Assume.assumeTrue(installPrintFonts(listOf(1, 2, 384, 385, 386)))
        val (ctl, a) = launch(ready = "Davom etish")
        click(a, "Davom etish")
        settle(5000)
        shot(a, "print_385")
        tapAt(a, 0.5f, 0.55f)
        shot(a, "print_385_tugmalar")
        click(a, "Orqaga")
        click(a, "Qur'on")
        settle(1500)
        click(a, "Fotiha")
        settle(5000)
        shot(a, "print_001")
        tapAt(a, 0.5f, 0.55f)
        click(a, "Orqaga")
        click(a, "Baqara")
        settle(5000)
        shot(a, "print_002")
        close(null)
        ctl.pause().stop().destroy()
    }
}

/** Asl shrift: tungi ko'rinish va kichik ekran (320 dp, katta yozuv). */
@Config(sdk = [34], qualifiers = "w320dp-h640dp-notnight-xhdpi", application = ShotApp::class)
class ShotsPrintSmall : ShotBase() {
    @Test
    fun printSmallAndDark() {
        RuntimeEnvironment.setFontScale(1.3f)
        seed(dark = true, lastPage = 42)
        org.junit.Assume.assumeTrue(installPrintFonts(listOf(1, 41, 42, 43)))
        val (ctl, a) = launch(ready = "Davom etish")
        click(a, "Davom etish")
        settle(5000)
        shot(a, "print_042_tungi_320dp")
        close(null)
        ctl.pause().stop().destroy()
    }
}


/** "Asl mushaf" bannerining holatlari: taklif, yuklanmoqda (foiz), xato — 320 dp va katta yozuvda. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
@Config(sdk = [34], qualifiers = "w320dp-h640dp-notnight-xhdpi", application = ShotApp::class)
class ShotsFontBanner : Kit() {
    @Test
    fun banners() {
        RuntimeEnvironment.setFontScale(1.3f)
        val ctl = Robolectric.buildActivity(androidx.activity.ComponentActivity::class.java).setup()
        val a = ctl.get()
        a.setContent {
            uz.abdulaziz.quronsanoq.ui.theme.SahifaTheme(mode = 1) {
                val light = uz.abdulaziz.quronsanoq.ui.theme.pageColors(0, uz.abdulaziz.quronsanoq.ui.theme.LightPalette)
                val dark = uz.abdulaziz.quronsanoq.ui.theme.pageColors(2, uz.abdulaziz.quronsanoq.ui.theme.DarkPalette)
                val pack = uz.abdulaziz.quronsanoq.data.mushaf.FontPackState.Downloading(23_000_000L, 52_881_171L)
                val fail = uz.abdulaziz.quronsanoq.data.mushaf.FontPackState.Failed(uz.abdulaziz.quronsanoq.data.mushaf.FontPackState.Reason.NETWORK)
                androidx.compose.foundation.layout.Column(
                    androidx.compose.ui.Modifier.fillMaxSize().background(light.paper).padding(top = 30.dp)
                ) {
                    uz.abdulaziz.quronsanoq.ui.reader.FontBanner(uz.abdulaziz.quronsanoq.data.mushaf.FontPackState.NotInstalled, light, {}, {})
                    uz.abdulaziz.quronsanoq.ui.reader.FontBanner(pack, light, {}, {})
                    uz.abdulaziz.quronsanoq.ui.reader.FontBanner(fail, light, {}, {})
                    androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().background(dark.paper).padding(top = 6.dp)) {
                        uz.abdulaziz.quronsanoq.ui.reader.FontBanner(uz.abdulaziz.quronsanoq.data.mushaf.FontPackState.NotInstalled, dark, {}, {})
                        uz.abdulaziz.quronsanoq.ui.reader.FontBanner(pack, dark, {}, {})
                    }
                }
            }
        }
        settle(1500)
        shot(a, "banner_holatlari_320dp")
        ctl.pause().stop().destroy()
    }
}
