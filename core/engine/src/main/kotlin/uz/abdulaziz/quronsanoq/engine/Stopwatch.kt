package uz.abdulaziz.quronsanoq.engine

/**
 * O'zgarmas (immutable) sekundomer holati. Vaqt tashqaridan beriladi
 * (ilovada SystemClock.elapsedRealtime), shuning uchun to'liq testlanadi.
 *
 * total — pauzalarsiz umumiy faol vaqt.
 * lap   — joriy o'qish (bitta betni bir marta o'qish) uchun ketgan faol vaqt.
 */
data class Stopwatch(
    val totalBeforeMillis: Long = 0L,
    val lapBeforeMillis: Long = 0L,
    val runningSince: Long? = null
) {
    val isRunning: Boolean get() = runningSince != null

    private fun runningPart(now: Long): Long {
        val since = runningSince ?: return 0L
        return (now - since).coerceAtLeast(0L)
    }

    fun totalMillis(now: Long): Long = totalBeforeMillis + runningPart(now)

    fun lapMillis(now: Long): Long = lapBeforeMillis + runningPart(now)

    fun start(now: Long): Stopwatch = if (isRunning) this else copy(runningSince = now)

    fun pause(now: Long): Stopwatch {
        if (!isRunning) return this
        val part = runningPart(now)
        return Stopwatch(
            totalBeforeMillis = totalBeforeMillis + part,
            lapBeforeMillis = lapBeforeMillis + part,
            runningSince = null
        )
    }

    /** Joriy o'qishni yakunlaydi: o'qish davomiyligi va yangi holatni qaytaradi. */
    fun lap(now: Long): LapResult {
        val lapDuration = lapMillis(now)
        val next = Stopwatch(
            totalBeforeMillis = totalMillis(now),
            lapBeforeMillis = 0L,
            runningSince = if (isRunning) now else null
        )
        return LapResult(lapDuration, next)
    }

    /** Oxirgi o'qish bekor qilinganda uning vaqtini joriy o'qishga qaytaradi. */
    fun restoreLap(durationMillis: Long): Stopwatch =
        copy(lapBeforeMillis = lapBeforeMillis + durationMillis.coerceAtLeast(0L))
}

data class LapResult(val durationMillis: Long, val stopwatch: Stopwatch)
