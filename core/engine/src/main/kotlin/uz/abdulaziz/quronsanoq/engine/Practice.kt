package uz.abdulaziz.quronsanoq.engine

/** Mashq rejasi: qaysi betlar va har birini necha marta o'qish. */
data class PracticePlan(val pages: List<Int>, val repsPerPage: Int) {
    val totalReadings: Int get() = pages.size * repsPerPage

    companion object {
        const val MAX_PAGES = 60
        const val MAX_REPS = 100

        /**
         * startPage dan boshlab pageCount ta bet. Mushaf oxiridan oshsa,
         * 1-betdan davom etadi (hatm aylanasi).
         */
        fun create(startPage: Int, pageCount: Int, repsPerPage: Int, totalPages: Int): PracticePlan {
            val total = totalPages.coerceAtLeast(1)
            val count = pageCount.coerceIn(1, minOf(MAX_PAGES, total))
            val reps = repsPerPage.coerceIn(1, MAX_REPS)
            val start = startPage.coerceIn(1, total)
            val pages = ArrayList<Int>(count)
            for (i in 0 until count) {
                pages.add(((start - 1 + i) % total) + 1)
            }
            return PracticePlan(pages, reps)
        }

        /** Oxirgi o'qilgan betdan keyingi bet (mushaf oxirida 1-betga qaytadi). */
        fun nextStartPage(lastReadPage: Int?, totalPages: Int): Int {
            val total = totalPages.coerceAtLeast(1)
            if (lastReadPage == null || lastReadPage < 1) return 1
            return if (lastReadPage >= total) 1 else lastReadPage + 1
        }
    }
}

/** Mashq jarayoni: joriy bet va takror. O'zgarmas holat. */
data class PracticeProgress(
    val plan: PracticePlan,
    val pageIndex: Int = 0,
    val repsDoneOnPage: Int = 0
) {
    val isFinished: Boolean get() = pageIndex >= plan.pages.size

    val currentPage: Int? get() = plan.pages.getOrNull(pageIndex)

    /** 1 dan boshlanadigan joriy takror raqami. */
    val currentRep: Int get() = if (isFinished) plan.repsPerPage else repsDoneOnPage + 1

    val completedReadings: Int
        get() = if (isFinished) plan.totalReadings else pageIndex * plan.repsPerPage + repsDoneOnPage

    /** Bitta o'qish yakunlandi. */
    fun advance(): PracticeProgress {
        if (isFinished) return this
        val done = repsDoneOnPage + 1
        return if (done >= plan.repsPerPage) {
            copy(pageIndex = pageIndex + 1, repsDoneOnPage = 0)
        } else {
            copy(repsDoneOnPage = done)
        }
    }

    /** Oxirgi o'qishni bekor qilish. Hech narsa o'qilmagan bo'lsa o'zgarmaydi. */
    fun undo(): PracticeProgress {
        if (completedReadings == 0) return this
        return if (repsDoneOnPage > 0) {
            copy(repsDoneOnPage = repsDoneOnPage - 1)
        } else {
            copy(pageIndex = pageIndex - 1, repsDoneOnPage = plan.repsPerPage - 1)
        }
    }
}
