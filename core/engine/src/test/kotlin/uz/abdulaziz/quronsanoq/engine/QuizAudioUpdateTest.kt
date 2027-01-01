package uz.abdulaziz.quronsanoq.engine

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizAudioUpdateTest {

    @Test
    fun continuationShowsFollowingAyahsForShortOnes() {
        assertEquals(3, Quiz.continuationCount(listOf(1, 3, 8)))
        assertEquals(1, Quiz.continuationCount(listOf(15, 4)))
        assertEquals(2, Quiz.continuationCount(listOf(5, 9, 3)))
        assertEquals(1, Quiz.continuationCount(listOf(2)))
        assertEquals(0, Quiz.continuationCount(emptyList()))
        assertEquals(3, Quiz.continuationCount(listOf(1, 1, 1, 1)))
    }


    @Test
    fun quizAvoidsRecentAndBuildsOptions() {
        val pool = (1..5).map { QuizAyah(it, 112 + (it % 3), it, 604) }
        val rnd = Random(3)
        repeat(20) {
            val a = Quiz.pick(pool, setOf(1, 2, 3, 4), rnd)
            assertEquals(5, a?.id)
        }
        val q = Quiz.surahQuestion(QuizAyah(9, 114, 1, 604), listOf(114), rnd)
        assertEquals(4, q.options.size)
        assertEquals(4, q.options.toSet().size)
        assertTrue(114 in q.options)
        assertTrue(q.options.all { it in 1..114 })
        assertNull(Quiz.pick(emptyList(), emptySet(), rnd))
        assertEquals(1, Quiz.hintWords(3))
        assertEquals(3, Quiz.hintWords(12))
    }

    @Test
    fun audioPlanRepeatsAndBasmala() {
        val ayahs = listOf(AyahRef(8, 2, 1), AyahRef(9, 2, 2))
        val plan = AudioPlan.build(ayahs, ayahRepeat = 3, rangeRepeat = 2)
        assertEquals(2 * (1 + 3 + 3), plan.size)
        assertTrue(plan[0].basmala)
        assertEquals(1, plan.count { it.basmala && it.round == 1 })
        assertFalse(AudioPlan.build(listOf(AyahRef(1, 1, 1)), 1, 1).any { it.basmala })
        assertFalse(AudioPlan.build(listOf(AyahRef(1236, 9, 1)), 1, 1).any { it.basmala })
        val r = AudioPlan.reciter("husary")
        assertEquals("https://everyayah.com/data/Husary_128kbps/002255.mp3", AudioPlan.url(r, 2, 255))
        assertEquals("alafasy", AudioPlan.reciter("yoq").id)
    }

    @Test
    fun updateInfoParsing() {
        val sha = "a".repeat(64)
        val ok = UpdateInfo.parse("""{"versionCode":12,"versionName":"3.0.12","apk":"SahifaSanogi.apk","sha256":"$sha","size":99,"notes":["Yangi mushaf"," "]}""")
        assertNotNull(ok)
        assertEquals(12, ok?.versionCode)
        assertEquals(listOf("Yangi mushaf"), ok?.notes)
        assertTrue(ok?.isNewerThan(11) == true)
        assertFalse(ok?.isNewerThan(12) == true)
        assertNull(UpdateInfo.parse("""{"versionCode":12,"apk":"x.zip","sha256":"$sha"}"""))
        assertNull(UpdateInfo.parse("""{"versionCode":12,"apk":"a.apk","sha256":"xyz"}"""))
        assertNull(UpdateInfo.parse("not json"))
        assertEquals("00ff10", UpdateInfo.toHex(byteArrayOf(0, -1, 16)))
        assertTrue(UpdatePolicy.shouldCheck(0, 1000, false))
        assertFalse(UpdatePolicy.shouldCheck(1000, 1000 + 60_000, false))
        assertTrue(UpdatePolicy.shouldCheck(1000, 1000 + UpdatePolicy.INTERVAL_MILLIS, false))
        assertTrue(UpdatePolicy.shouldCheck(1000, 1001, true))
    }

    @Test
    fun duaCatalog() {
        val text = """{"categories":[{"id":"tong","title":"Tong","icon":"sun"},{"id":"quran","title":"Qur'ondan","icon":"quran"}],
          "duas":[{"id":"a","cat":"tong","title":"Sayyidul istig'for","ar":"اللَّهُمَّ أَنْتَ رَبِّي","tr":"Allohumma anta Robbiy","uz":"Allohim, Sen Robbimsan","src":"Buxoriy","count":1},
                  {"id":"b","cat":"quran","title":"Ilm so'rash","ayah":"20:25-28","tr":"Robbishroh li sadri"}]}"""
        val book = DuaCatalog.parse(text)
        assertEquals(2, book.duas.size)
        val b = book.duas[1]
        assertTrue(b.isQuranic)
        assertEquals(20, b.surah)
        assertEquals(25, b.ayahFrom)
        assertEquals(28, b.ayahTo)
        assertEquals(20, b.surahTo)
        val multi = DuaCatalog.parse(text.replace("\"20:25-28\"", "\"112:1-114:6\""))
        assertEquals(114, multi.duas[1].surahTo)
        assertEquals(6, multi.duas[1].ayahTo)
        assertEquals(listOf("a"), book.search("robbim").map { it.id })
        assertEquals(listOf("a"), book.search("ربي").map { it.id })
        for (bad in listOf(
            """{"categories":[{"id":"t","title":"T"}],"duas":[{"id":"x","cat":"yoq","title":"X","ar":"ا","uz":"a"}]}""",
            """{"categories":[{"id":"t","title":"T"}],"duas":[{"id":"x","cat":"t","title":"X","ar":"ا","uz":"a"},{"id":"x","cat":"t","title":"Y","ar":"ب","uz":"b"}]}""",
            """{"categories":[{"id":"t","title":"T"}],"duas":[{"id":"x","cat":"t","title":"X","ayah":"2:9-3"}]}""",
            """{"categories":[{"id":"t","title":"T"}],"duas":[{"id":"x","cat":"t","title":"X","uz":"a"}]}""",
            """{"categories":[{"id":"t","title":"T"}],"duas":[{"id":"x","cat":"t","title":"X","ayah":"114:1-112:4"}]}"""
        )) {
            try {
                DuaCatalog.parse(bad)
                throw AssertionError("qabul qilinmasligi kerak edi: $bad")
            } catch (e: JsonFormatException) {
                // kutilgan
            }
        }
    }
}

class DuaAssetTest {
    /** Ilovadagi haqiqiy duolar fayli o'qiladi va tekshiriladi. */
    @Test
    fun bundledDuasAreValid() {
        val file = java.io.File("../../app/src/main/assets/duas.json")
        assertTrue("duas.json topilmadi: ${file.absolutePath}", file.exists())
        val book = DuaCatalog.parse(file.readText(Charsets.UTF_8))
        assertTrue(book.duas.size >= 150)
        assertTrue(book.categories.size >= 10)
        for (c in book.categories) assertTrue("bo'sh bo'lim ${c.id}", book.inCategory(c.id).isNotEmpty())
        for (d in book.duas) {
            assertTrue(d.id, d.title.isNotBlank())
            if (!d.isQuranic) {
                assertTrue(d.id, ArabicText.hasArabic(d.arabic))
                assertTrue(d.id, d.meaning.isNotBlank() && d.transliteration.isNotBlank())
            }
            assertFalse(d.id, d.title.contains('\u02BB') || d.meaning.contains('\u02BB'))
        }
        assertTrue(book.search("qunut").isNotEmpty())
        assertTrue(book.search("saharlik").isNotEmpty())
    }
}
