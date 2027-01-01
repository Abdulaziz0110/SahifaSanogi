package uz.abdulaziz.quronsanoq.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeometryHifzTest {

    @Test
    fun justifiedLineFillsWidthRightToLeft() {
        val p = MushafGeometry.place(floatArrayOf(50f, 30f, 20f), 200f, centered = false, minGap = 5f)
        assertEquals(1f, p.scale)
        assertEquals(150f, p.left[0], 0.01f)          // birinchi so'z o'ng chetda
        assertEquals(0f, p.left[2], 0.01f)            // oxirgisi chap chetda
        assertEquals(50f, p.gap, 0.01f)
        assertTrue(p.left[0] > p.left[1] && p.left[1] > p.left[2])
    }

    @Test
    fun centeredAndOverflow() {
        val c = MushafGeometry.place(floatArrayOf(40f, 40f), 200f, centered = true, minGap = 10f)
        assertEquals(105f, c.left[0], 0.01f)
        assertEquals(55f, c.left[1], 0.01f)
        val o = MushafGeometry.place(floatArrayOf(100f, 100f), 150f, centered = false, minGap = 10f)
        assertTrue(o.scale < 1f)
        assertEquals(0f, o.left[1], 0.5f)
        assertEquals(1, MushafGeometry.hit(floatArrayOf(100f, 0f), floatArrayOf(80f, 80f), 1f, 40f, 8f))
        assertEquals(-1, MushafGeometry.hit(floatArrayOf(100f, 0f), floatArrayOf(80f, 80f), 1f, 90f, 5f))
        assertEquals(0.5f, MushafGeometry.fitScale(listOf(100f, 400f, 300f), 200f), 0.001f)
    }

    private fun mem(page: Int, day: Long, strength: Int = 1, last: Long? = day, weak: Boolean = false) =
        HifzPage(page, HifzStatus.MEMORIZED, strength, last, day, 1, weak)

    @Test
    fun plansNewRecentAndReview() {
        val today = 20_000L
        val pages = mapOf(
            1 to mem(1, today - 60, strength = 3, last = today - 10),   // muddati o'tgan
            2 to mem(2, today - 60, strength = 7, last = today - 3),    // hali erta
            3 to mem(3, today - 2, last = today - 1),                   // yaqinda yodlangan
            4 to HifzPage(4, HifzStatus.LEARNING),
            5 to mem(5, today - 60, strength = 2, last = today - 9, weak = true)
        )
        val plan = HifzPlanner.plan(pages, today, HifzSettings(dailyNew = 2, dailyReview = 10, recentDays = 7))
        assertEquals(listOf(4, 6), plan.newPages)
        assertEquals(listOf(3), plan.recent)
        assertEquals(listOf(5, 1), plan.review)      // zaifi birinchi
        val back = HifzPlanner.plan(emptyMap(), today, HifzSettings(dailyNew = 2, backward = true))
        assertEquals(listOf(604, 603), back.newPages)
    }

    @Test
    fun ratingAndProgress() {
        val today = 100L
        val p = mem(10, 50, strength = 3, last = 90)
        val good = HifzPlanner.rate(p, HifzRating.GOOD, today)
        assertEquals(4, good.strength)
        assertEquals(today, good.lastReviewDay)
        val forgot = HifzPlanner.rate(good, HifzRating.FORGOT, today)
        assertEquals(1, forgot.strength)
        assertTrue(forgot.weak)
        val done = HifzPlanner.plan(mapOf(10 to forgot), today, HifzSettings())
        assertTrue(10 !in done.review)                 // bugun takrorlangani qayta chiqmaydi
        val m = HifzPlanner.memorize(null, 7, today)
        assertEquals(HifzStatus.MEMORIZED, m.status)
        assertEquals(today, m.memorizedDay)
        val pr = HifzPlanner.progress(listOf(m, good, HifzPage(3, HifzStatus.LEARNING)), 1..20)
        assertEquals(2, pr.memorized)
        assertEquals(1, pr.learning)
        assertEquals(10, pr.percent)
    }
}
