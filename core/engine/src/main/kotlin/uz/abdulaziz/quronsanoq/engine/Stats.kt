package uz.abdulaziz.quronsanoq.engine

import java.time.LocalDate

/** Bitta betni bir marta o'qish natijasi. */
data class ReadingSample(val day: LocalDate, val pageNumber: Int, val durationMillis: Long)

data class SpeedSummary(
    val count: Int,
    val averageMillis: Long,
    val medianMillis: Long,
    val bestMillis: Long,
    val worstMillis: Long
)

/** Bir bet o'qish tezligi darajasi. Chegaralar sekundda (bir betga o'rtacha). */
enum class SpeedLevel(val upperBoundSeconds: Long) {
    BEGINNER(Long.MAX_VALUE),
    DEVELOPING(240L),
    CONFIDENT(150L),
    FLUENT(100L),
    MASTER(70L);

    /** Keyingi darajaga o'tish uchun bir bet o'rtacha shu sekunddan kam bo'lishi kerak. */
    val nextThresholdSeconds: Long?
        get() = entries.getOrNull(ordinal + 1)?.upperBoundSeconds
}

object SpeedStats {

    /** Tasodifiy ikki marta bosishni hisobga olmaslik uchun minimal o'qish vaqti. */
    const val MIN_VALID_MILLIS = 5_000L

    /** Darajani aniqlash uchun kerakli minimal o'qishlar soni. */
    const val MIN_SAMPLES_FOR_LEVEL = 5

    fun valid(durations: List<Long>): List<Long> = durations.filter { it >= MIN_VALID_MILLIS }

    fun summarize(durations: List<Long>): SpeedSummary? {
        val list = valid(durations).sorted()
        if (list.isEmpty()) return null
        val sum = list.fold(0L) { acc, v -> acc + v }
        val mid = list.size / 2
        val median = if (list.size % 2 == 1) list[mid] else (list[mid - 1] + list[mid]) / 2
        return SpeedSummary(
            count = list.size,
            averageMillis = sum / list.size,
            medianMillis = median,
            bestMillis = list.first(),
            worstMillis = list.last()
        )
    }

    fun level(averageMillis: Long, sampleCount: Int): SpeedLevel? {
        if (sampleCount < MIN_SAMPLES_FOR_LEVEL || averageMillis <= 0L) return null
        val seconds = averageMillis / 1000L
        var result = SpeedLevel.BEGINNER
        for (lvl in SpeedLevel.entries) {
            if (seconds < lvl.upperBoundSeconds) result = lvl
        }
        return result
    }

    /**
     * Foizdagi o'zgarish: manfiy son — tezlashgan (vaqt kamaygan), musbat — sekinlashgan.
     * Oldingi qiymat bo'lmasa null.
     */
    fun changePercent(previousAverageMillis: Long, currentAverageMillis: Long): Int? {
        if (previousAverageMillis <= 0L || currentAverageMillis <= 0L) return null
        val diff = currentAverageMillis - previousAverageMillis
        return ((diff * 100L) / previousAverageMillis).toInt()
    }

    /** Kunlik o'rtacha o'qish vaqti (faqat o'qish bo'lgan kunlar), sana bo'yicha tartiblangan. */
    fun dailyAverages(samples: List<ReadingSample>): List<Pair<LocalDate, Long>> {
        val byDay = sortedMapOf<LocalDate, MutableList<Long>>()
        for (s in samples) {
            if (s.durationMillis >= MIN_VALID_MILLIS) {
                byDay.getOrPut(s.day) { ArrayList() }.add(s.durationMillis)
            }
        }
        return byDay.map { (day, list) -> day to list.fold(0L) { a, v -> a + v } / list.size }
    }

    /** Har bir bet uchun o'rtacha vaqt; faqat kamida minSamples o'qishi bor betlar. */
    fun perPageAverages(samples: List<ReadingSample>, minSamples: Int = 3): Map<Int, Long> {
        val byPage = HashMap<Int, MutableList<Long>>()
        for (s in samples) {
            if (s.durationMillis >= MIN_VALID_MILLIS) {
                byPage.getOrPut(s.pageNumber) { ArrayList() }.add(s.durationMillis)
            }
        }
        val result = HashMap<Int, Long>()
        for ((page, list) in byPage) {
            if (list.size >= minSamples) result[page] = list.fold(0L) { a, v -> a + v } / list.size
        }
        return result
    }
}

data class StreakResult(val current: Int, val longest: Int, val todayDone: Boolean)

object Streaks {

    /**
     * goalDays — kunlik maqsad bajarilgan kunlar.
     * Bugun hali bajarilmagan bo'lsa, seriya kechadan boshlab sanaladi (uzilmagan hisoblanadi).
     */
    fun compute(goalDays: Set<LocalDate>, today: LocalDate): StreakResult {
        val todayDone = today in goalDays
        var cursor = if (todayDone) today else today.minusDays(1)
        var current = 0
        while (cursor in goalDays) {
            current++
            cursor = cursor.minusDays(1)
        }
        var longest = 0
        var run = 0
        var prev: LocalDate? = null
        for (day in goalDays.sorted()) {
            run = if (prev != null && prev.plusDays(1) == day) run + 1 else 1
            if (run > longest) longest = run
            prev = day
        }
        return StreakResult(current, longest, todayDone)
    }

    fun goalDays(activeMillisByDay: Map<LocalDate, Long>, goalMinutes: Int): Set<LocalDate> {
        val goalMillis = goalMinutes.coerceAtLeast(1).toLong() * 60_000L
        return activeMillisByDay.filterValues { it >= goalMillis }.keys
    }
}

object DurationFormat {
    /** 75000 -> "1:15", 3_725_000 -> "1:02:05". Raqamli format, matn emas. */
    fun clock(millis: Long): String {
        val totalSeconds = (millis.coerceAtLeast(0L)) / 1000L
        val h = totalSeconds / 3600L
        val m = (totalSeconds % 3600L) / 60L
        val s = totalSeconds % 60L
        val ss = if (s < 10) "0$s" else "$s"
        return if (h > 0) {
            val mm = if (m < 10) "0$m" else "$m"
            "$h:$mm:$ss"
        } else {
            "$m:$ss"
        }
    }

    /** Butun daqiqalar (pastga yaxlitlangan). */
    fun minutes(millis: Long): Long = millis.coerceAtLeast(0L) / 60_000L
}
