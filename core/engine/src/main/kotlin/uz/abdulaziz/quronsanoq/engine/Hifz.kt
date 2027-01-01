package uz.abdulaziz.quronsanoq.engine

/** Betning yodlash holati. */
enum class HifzStatus(val code: Int) {
    NONE(0), LEARNING(1), MEMORIZED(2);

    companion object {
        fun of(code: Int): HifzStatus = entries.firstOrNull { it.code == code } ?: NONE
    }
}

/** Takrorlashdan keyingi baho. */
enum class HifzRating { EASY, GOOD, HARD, FORGOT }

/**
 * @param strength 1..MAX: qanchalik mustahkam yodlangan (takrorlash oralig'ini belgilaydi)
 * @param lastReviewDay oxirgi takror kuni (epoch kun), yo'q bo'lsa null
 * @param memorizedDay yodlangan kuni (epoch kun)
 */
data class HifzPage(
    val page: Int,
    val status: HifzStatus,
    val strength: Int = 1,
    val lastReviewDay: Long? = null,
    val memorizedDay: Long? = null,
    val reviews: Int = 0,
    val weak: Boolean = false
)

data class HifzSettings(
    /** Kuniga nechta yangi bet (yangi dars). */
    val dailyNew: Int = 1,
    /** Kuniga eng ko'p nechta eski bet takrorlanadi (murojaat). */
    val dailyReview: Int = 10,
    /** Oxirgi necha kunda yodlanganlar har kuni takrorlanadi (yaqin takror). */
    val recentDays: Int = 7,
    /** true — 604-betdan boshlab orqaga (30-juzdan), false — boshidan. */
    val backward: Boolean = false
)

/**
 * Bugungi reja — an'anaviy hifz usuli: yangi dars (sabaq), yaqin takror (sabqi), eski takror (manzil).
 */
data class HifzPlan(val newPages: List<Int>, val recent: List<Int>, val review: List<Int>) {
    val all: List<Int> get() = newPages + recent + review
}

object HifzPlanner {
    const val MAX_STRENGTH = 7
    private val INTERVALS = intArrayOf(1, 2, 4, 7, 12, 20, 30)

    fun intervalDays(strength: Int): Int = INTERVALS[strength.coerceIn(1, MAX_STRENGTH) - 1]

    fun dueDay(p: HifzPage): Long {
        val base = p.lastReviewDay ?: p.memorizedDay ?: 0L
        return base + intervalDays(p.strength)
    }

    fun plan(pages: Map<Int, HifzPage>, today: Long, s: HifzSettings, totalPages: Int = QuranLayout.STANDARD_PAGES): HifzPlan {
        val doneToday = pages.values.filter { it.lastReviewDay == today }.map { it.page }.toSet()

        // 1) Yangi dars: boshlangan (yodlanmoqda) betlar, keyin navbatdagi yodlanmagan bet
        val newList = ArrayList<Int>()
        val learning = pages.values.filter { it.status == HifzStatus.LEARNING }.map { it.page }
            .let { l -> if (s.backward) l.sortedDescending() else l.sorted() }
        for (p in learning) if (newList.size < s.dailyNew && p !in doneToday) newList.add(p)
        if (newList.size < s.dailyNew) {
            val order = if (s.backward) (totalPages downTo 1) else (1..totalPages)
            for (p in order) {
                if (newList.size >= s.dailyNew) break
                val st = pages[p]?.status ?: HifzStatus.NONE
                if (st == HifzStatus.NONE && p !in newList && p !in doneToday) newList.add(p)
            }
        }

        val memorized = pages.values.filter { it.status == HifzStatus.MEMORIZED }

        // 2) Yaqin takror: oxirgi recentDays kunda yodlanganlar
        val recent = memorized
            .filter { it.memorizedDay != null && today - (it.memorizedDay ?: 0L) in 0 until s.recentDays.toLong() && it.page !in doneToday }
            .sortedBy { it.page }
            .map { it.page }

        // 3) Eski takror: muddati kelganlar, eng kechikkan va zaifi birinchi
        val recentSet = recent.toSet()
        val review = memorized
            .filter { it.page !in recentSet && it.page !in doneToday && dueDay(it) <= today }
            .sortedWith(
                compareByDescending<HifzPage> { it.weak }
                    .thenBy { dueDay(it) }
                    .thenBy { it.strength }
                    .thenBy { it.page }
            )
            .take(s.dailyReview.coerceAtLeast(0))
            .map { it.page }
        return HifzPlan(newList, recent, review)
    }

    /** Takrorlashdan keyin bet holatini yangilaydi. */
    fun rate(p: HifzPage, rating: HifzRating, today: Long): HifzPage {
        val strength = when (rating) {
            HifzRating.EASY -> p.strength + 2
            HifzRating.GOOD -> p.strength + 1
            HifzRating.HARD -> p.strength
            HifzRating.FORGOT -> 1
        }.coerceIn(1, MAX_STRENGTH)
        val status = if (p.status == HifzStatus.NONE) HifzStatus.LEARNING else p.status
        return p.copy(
            status = status,
            strength = strength,
            lastReviewDay = today,
            reviews = p.reviews + 1,
            weak = rating == HifzRating.FORGOT || (rating == HifzRating.HARD && p.weak)
        )
    }

    /** Betni "yodladim" deb belgilash. */
    fun memorize(p: HifzPage?, page: Int, today: Long): HifzPage =
        (p ?: HifzPage(page, HifzStatus.NONE)).copy(
            status = HifzStatus.MEMORIZED,
            memorizedDay = p?.memorizedDay ?: today,
            lastReviewDay = today,
            strength = (p?.strength ?: 1).coerceAtLeast(1),
            weak = false
        )

    data class Progress(val memorized: Int, val learning: Int, val weak: Int, val total: Int) {
        val percent: Int get() = if (total == 0) 0 else memorized * 100 / total
    }

    fun progress(pages: Collection<HifzPage>, range: IntRange = 1..QuranLayout.STANDARD_PAGES): Progress {
        val inRange = pages.filter { it.page in range }
        return Progress(
            memorized = inRange.count { it.status == HifzStatus.MEMORIZED },
            learning = inRange.count { it.status == HifzStatus.LEARNING },
            weak = inRange.count { it.weak && it.status == HifzStatus.MEMORIZED },
            total = range.count()
        )
    }

    /** Muddati o'tgan (takrorlanishi kerak bo'lgan) yodlangan betlar soni. */
    fun overdue(pages: Collection<HifzPage>, today: Long): Int =
        pages.count { it.status == HifzStatus.MEMORIZED && dueDay(it) < today }
}
