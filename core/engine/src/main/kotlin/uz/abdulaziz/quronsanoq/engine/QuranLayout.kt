package uz.abdulaziz.quronsanoq.engine

/**
 * Standart 604 betlik Madina mushafi (Uthmani, 15 qatorli, King Fahd nashri)
 * bo'yicha juz chegaralari. Juzlar bir xil emas: 24 tasi 20 betdan,
 * 1-, 7- va 11-juz 21 betdan, 6- va 10-juz 19 betdan, 30-juz 23 bet.
 * Boshqa nashr (jami betlar soni 604 emas) uchun nisbiy taqsimot ishlatiladi.
 */
object QuranLayout {

    const val STANDARD_PAGES = 604
    const val JUZ_COUNT = 30

    private val JUZ_START_PAGES = intArrayOf(
        1, 22, 42, 62, 82, 102, 121, 142, 162, 182,
        201, 222, 242, 262, 282, 302, 322, 342, 362, 382,
        402, 422, 442, 462, 482, 502, 522, 542, 562, 582
    )

    /** Bet qaysi juzga tegishli (1..30). Diapazondan tashqari bet chegaraga qisiladi. */
    fun juzForPage(page: Int, totalPages: Int = STANDARD_PAGES): Int {
        if (totalPages <= 0) return 1
        val p = page.coerceIn(1, totalPages)
        if (totalPages == STANDARD_PAGES) {
            var juz = 1
            for (i in JUZ_START_PAGES.indices) {
                if (p >= JUZ_START_PAGES[i]) juz = i + 1 else break
            }
            return juz
        }
        val juz = (((p - 1).toLong() * JUZ_COUNT) / totalPages).toInt() + 1
        return juz.coerceIn(1, JUZ_COUNT)
    }

    /** Juzdagi betlar oralig'i. Juda kam betli nashrda bo'sh oraliq qaytishi mumkin. */
    fun pageRangeOfJuz(juz: Int, totalPages: Int = STANDARD_PAGES): IntRange {
        if (juz !in 1..JUZ_COUNT || totalPages <= 0) return IntRange.EMPTY
        if (totalPages == STANDARD_PAGES) {
            val start = JUZ_START_PAGES[juz - 1]
            val end = if (juz == JUZ_COUNT) STANDARD_PAGES else JUZ_START_PAGES[juz] - 1
            return start..end
        }
        val start = ceilDiv((juz - 1).toLong() * totalPages, JUZ_COUNT.toLong()).toInt() + 1
        val end = ceilDiv(juz.toLong() * totalPages, JUZ_COUNT.toLong()).toInt()
        return if (start > end) IntRange.EMPTY else start..end
    }

    private fun ceilDiv(a: Long, b: Long): Long = (a + b - 1) / b
}
