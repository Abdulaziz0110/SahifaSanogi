package uz.abdulaziz.quronsanoq.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuranLayoutTest {

    @Test
    fun knownJuzBoundaries() {
        assertEquals(1, QuranLayout.juzForPage(1))
        assertEquals(1, QuranLayout.juzForPage(21))
        assertEquals(2, QuranLayout.juzForPage(22))
        assertEquals(10, QuranLayout.juzForPage(200))
        assertEquals(11, QuranLayout.juzForPage(201))
        assertEquals(29, QuranLayout.juzForPage(581))
        assertEquals(30, QuranLayout.juzForPage(582))
        assertEquals(30, QuranLayout.juzForPage(604))
    }

    @Test
    fun juzSizesMatchRealMushaf() {
        val sizes = (1..30).map { QuranLayout.pageRangeOfJuz(it).count() }
        assertEquals(21, sizes[0])
        assertEquals(19, sizes[5])
        assertEquals(21, sizes[6])
        assertEquals(19, sizes[9])
        assertEquals(21, sizes[10])
        assertEquals(23, sizes[29])
        assertEquals(604, sizes.sum())
        for (i in sizes.indices) {
            if (i !in setOf(0, 5, 6, 9, 10, 29)) assertEquals("juz ${i + 1}", 20, sizes[i])
        }
    }

    @Test
    fun rangesAndLookupAgreeForStandard() {
        for (juz in 1..30) {
            for (p in QuranLayout.pageRangeOfJuz(juz)) {
                assertEquals(juz, QuranLayout.juzForPage(p))
            }
        }
    }

    @Test
    fun rangesAndLookupAgreeForCustomTotals() {
        for (total in listOf(30, 31, 100, 548, 610, 850)) {
            var covered = 0
            for (juz in 1..30) {
                val r = QuranLayout.pageRangeOfJuz(juz, total)
                for (p in r) assertEquals("total=$total p=$p", juz, QuranLayout.juzForPage(p, total))
                covered += r.count()
            }
            assertEquals(total, covered)
        }
    }

    @Test
    fun smallTotalsDoNotCrash() {
        assertEquals(1, QuranLayout.juzForPage(1, 1))
        assertTrue(QuranLayout.pageRangeOfJuz(2, 1).isEmpty())
        assertEquals(1, QuranLayout.juzForPage(5, 0))
        assertEquals(30, QuranLayout.juzForPage(9999))
    }
}
