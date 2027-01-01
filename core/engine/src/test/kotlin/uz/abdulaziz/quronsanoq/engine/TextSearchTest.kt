package uz.abdulaziz.quronsanoq.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TextSearchTest {

    private val names = listOf(
        SurahName(1, listOf("Fotiha", "Al-Fatihah", "الفاتحة")),
        SurahName(2, listOf("Baqara", "Al-Baqarah", "البقرة")),
        SurahName(18, listOf("Kahf", "Al-Kahf", "الكهف")),
        SurahName(36, listOf("Yosin", "Ya-Sin", "يس")),
        SurahName(55, listOf("Rahmon", "Ar-Rahman", "الرحمن")),
        SurahName(56, listOf("Voqi'a", "Al-Waqi'ah", "الواقعة")),
        SurahName(67, listOf("Mulk", "Al-Mulk", "الملك")),
        SurahName(112, listOf("Ixlos", "Al-Ikhlas", "الإخلاص")),
        SurahName(114, listOf("Nos", "An-Nas", "الناس")),
    )
    private val counts = mapOf(1 to 7, 2 to 286, 18 to 110, 36 to 83, 55 to 78, 56 to 96, 67 to 30, 112 to 4, 114 to 6)
    private fun parse(q: String) = SearchQuery.parse(q, 604, names) { counts[it] ?: 0 }

    @Test
    fun arabicNormalization() {
        assertEquals("الرحمن", ArabicText.normalize("ٱلرَّحۡمَٰنِ"))
        assertEquals("بسم الله الرحمن الرحيم", ArabicText.normalize("بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ\u00a0١"))
        assertEquals("الم", ArabicText.normalize("الٓمٓ ١"))
        assertEquals("قل هو الله احد", ArabicText.normalize("قُلۡ هُوَ ٱللَّهُ أَحَدٌ"))
        assertEquals("ايه", ArabicText.normalize("آيَة"))
        assertTrue(ArabicText.hasArabic("سلام"))
        assertTrue(!ArabicText.hasArabic("salom"))
    }

    @Test
    fun latinAndNames() {
        assertEquals("mo'min bo'lsa", ArabicText.latin("Mo`min   Bo\u2019lsa"))
        assertEquals(ArabicText.foldName("Yosin"), ArabicText.foldName("Yasin"))
        assertEquals(ArabicText.foldName("Fotiha"), ArabicText.foldName("Fatiha"))
        assertEquals(ArabicText.foldName("Ixlos"), ArabicText.foldName("Ikhlas"))
        assertEquals(ArabicText.foldName("Nos"), ArabicText.foldName("An-Nas"))
        assertEquals(ArabicText.foldName("Baqara"), ArabicText.foldName("Al-Baqara"))
    }

    @Test
    fun parsesNumbersAndReferences() {
        assertEquals(255, parse("255").page)
        assertEquals(45, parse("45-bet").page)
        assertEquals(45, parse("bet 45").page)
        assertNull(parse("605").page)
        assertEquals(3, parse("3-juz").juz)
        assertEquals(30, parse("30 pora").juz)
        val r = parse("2:255")
        assertEquals(2, r.surah)
        assertEquals(255, r.ayah)
        assertNull(parse("2:300").ayah)
        val n = parse("baqara 255")
        assertEquals(2, n.surah)
        assertEquals(255, n.ayah)
    }

    @Test
    fun parsesNamesAndText() {
        assertEquals(36, parse("Yasin").surah)
        assertEquals(36, parse("yosin").surah)
        assertEquals(67, parse("mulk").surah)
        assertEquals(56, parse("Vaqia").surah)
        assertEquals(112, parse("ixlos").surah)
        assertEquals(18, parse("kahf").surah)
        val ar = parse("الرحمن")
        assertEquals("الرحمن", ar.arabic)
        assertEquals(55, ar.surah)
        val lat = parse("sabr qiling")
        assertEquals("sabr qiling", lat.latin)
        assertNull(lat.surah)
    }
}
