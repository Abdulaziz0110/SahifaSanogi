package uz.abdulaziz.quronsanoq.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bazadagi qidiruv ustunlari Python'da (tools/quran/build_quran_db.py) hisoblangan.
 * Ilovadagi ArabicText bilan aynan bir xil chiqishi shart, aks holda qidiruv topmay qoladi.
 */
class NormalizeParityTest {

    @Test
    fun kotlinMatchesPythonColumns() {
        val stream = javaClass.classLoader?.getResourceAsStream("normalize_fixture.tsv")
            ?: throw AssertionError("normalize_fixture.tsv topilmadi")
        val rows = stream.bufferedReader(Charsets.UTF_8).readLines().filter { it.isNotBlank() }
        assertTrue(rows.size > 600)
        for (row in rows) {
            val c = row.split('\t')
            assertEquals(6, c.size)
            assertEquals(c[1], ArabicText.normalize(c[0]))
            assertEquals(c[3], ArabicText.normalize(c[2]))
            assertEquals(c[5], ArabicText.latin(c[4]))
        }
    }
}
