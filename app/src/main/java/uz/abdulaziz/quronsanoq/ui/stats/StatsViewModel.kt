package uz.abdulaziz.quronsanoq.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import uz.abdulaziz.quronsanoq.AppContainer
import uz.abdulaziz.quronsanoq.data.DayMath
import uz.abdulaziz.quronsanoq.engine.QuranLayout
import uz.abdulaziz.quronsanoq.engine.ReadingSample
import uz.abdulaziz.quronsanoq.engine.SpeedLevel
import uz.abdulaziz.quronsanoq.engine.SpeedStats
import uz.abdulaziz.quronsanoq.engine.StreakResult

data class DayBar(val day: LocalDate, val minutes: Long)
data class TrendPoint(val day: LocalDate, val averageMillis: Long)
data class HeatCell(val day: LocalDate, val fraction: Float, val inFuture: Boolean)
data class JuzProgress(val juz: Int, val fraction: Float)
data class PageSpeed(val page: Int, val averageMillis: Long)

data class StatsUiState(
    val loading: Boolean = true,
    val level: SpeedLevel? = null,
    val monthAvgMillis: Long? = null,
    val monthSamples: Int = 0,
    val changePercent: Int? = null,
    val goalMinutes: Int = 60,
    val week: List<DayBar> = emptyList(),
    val trend: List<TrendPoint> = emptyList(),
    val heatmap: List<HeatCell> = emptyList(),
    val streak: StreakResult = StreakResult(0, 0, false),
    val totalMillis: Long = 0L,
    val totalReadings: Int = 0,
    val juz: List<JuzProgress> = emptyList(),
    val slowest: List<PageSpeed> = emptyList(),
    val fastest: List<PageSpeed> = emptyList()
)

class StatsViewModel(container: AppContainer) : ViewModel() {

    private val repo = container.repository
    private val today = DayMath.today()
    private val windowStart = DayMath.startOfDay(today.minusDays(89))

    val state: StateFlow<StatsUiState> = combine(
        repo.sessions,
        repo.readingsSince(windowStart),
        repo.pages,
        container.settings.state,
        repo.totalReadings
    ) { sessions, readings, pages, s, totalReadings ->
        val byDay = DayMath.activeByDay(sessions)
        val samples = readings.map { ReadingSample(DayMath.dayOf(it.readAt), it.pageNumber, it.durationMillis) }
        val monthFrom = today.minusDays(29)
        val prevFrom = today.minusDays(59)
        val month = samples.filter { !it.day.isBefore(monthFrom) }
        val prev = samples.filter { !it.day.isBefore(prevFrom) && it.day.isBefore(monthFrom) }
        val monthSummary = SpeedStats.summarize(month.map { it.durationMillis })
        val prevSummary = SpeedStats.summarize(prev.map { it.durationMillis })

        val week = (6 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            DayBar(d, (byDay[d] ?: 0L) / 60_000L)
        }

        val goalMillis = s.dailyGoalMinutes.coerceAtLeast(1) * 60_000L
        // 12 hafta, dushanbadan boshlanadigan ustunlar.
        val gridStart = today.minusDays((today.dayOfWeek.value - 1).toLong()).minusWeeks(11)
        val heat = (0 until 84).map { i ->
            val d = gridStart.plusDays(i.toLong())
            HeatCell(
                day = d,
                fraction = ((byDay[d] ?: 0L).toFloat() / goalMillis.toFloat()).coerceIn(0f, 1f),
                inFuture = d.isAfter(today)
            )
        }

        val juz = (1..QuranLayout.JUZ_COUNT).map { j ->
            val range = QuranLayout.pageRangeOfJuz(j, s.totalPages)
            val inJuz = pages.filter { it.pageNumber in range }
            val done = inJuz.count { it.readCount >= s.targetCount }
            JuzProgress(j, if (inJuz.isEmpty()) 0f else done.toFloat() / inJuz.size)
        }

        val perPage = SpeedStats.perPageAverages(samples, minSamples = 3)
            .map { (page, avg) -> PageSpeed(page, avg) }

        StatsUiState(
            loading = false,
            level = monthSummary?.let { SpeedStats.level(it.averageMillis, it.count) },
            monthAvgMillis = monthSummary?.averageMillis,
            monthSamples = monthSummary?.count ?: 0,
            changePercent = if (monthSummary != null && prevSummary != null) {
                SpeedStats.changePercent(prevSummary.averageMillis, monthSummary.averageMillis)
            } else {
                null
            },
            goalMinutes = s.dailyGoalMinutes,
            week = week,
            trend = SpeedStats.dailyAverages(month).map { (d, avg) -> TrendPoint(d, avg) },
            heatmap = heat,
            streak = DayMath.streak(sessions, s.dailyGoalMinutes, today),
            totalMillis = sessions.fold(0L) { acc, x -> acc + x.activeMillis },
            totalReadings = totalReadings,
            juz = juz,
            slowest = perPage.sortedByDescending { it.averageMillis }.take(5),
            fastest = perPage.sortedBy { it.averageMillis }.take(5)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())
}
