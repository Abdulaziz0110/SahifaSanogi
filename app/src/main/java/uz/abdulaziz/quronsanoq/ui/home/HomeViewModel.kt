package uz.abdulaziz.quronsanoq.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.abdulaziz.quronsanoq.AppContainer
import uz.abdulaziz.quronsanoq.data.DayMath
import uz.abdulaziz.quronsanoq.data.PageEntity
import uz.abdulaziz.quronsanoq.engine.PracticePlan
import uz.abdulaziz.quronsanoq.engine.SpeedStats
import uz.abdulaziz.quronsanoq.engine.StreakResult

data class HomeUiState(
    val loading: Boolean = true,
    val todayMillis: Long = 0L,
    val goalMinutes: Int = 60,
    val streak: StreakResult = StreakResult(0, 0, false),
    val nextPage: Int = 1,
    val hasHistory: Boolean = false,
    val totalPages: Int = 604,
    val target: Int = 20,
    val pagesDone: Int = 0,
    val averageCount: Float = 0f,
    val khatmCount: Int = 0,
    val todayReadings: Int = 0,
    val todayAvgMillis: Long? = null,
    val monthAvgMillis: Long? = null,
    val attention: List<PageEntity> = emptyList(),
    val backupWarning: Boolean = false,
    val neverBackedUp: Boolean = false
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.repository
    private val monthStart = DayMath.startOfDay(DayMath.today().minusDays(29))

    /** Kun almashganda ham bosh sahifa yangilanishi uchun har daqiqada signal. */
    private val minuteTicker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000L)
        }
    }

    private val base = combine(repo.pages, container.settings.state, repo.lastReadPage) { pages, s, last ->
        Triple(pages, s, last)
    }

    val state: StateFlow<HomeUiState> = combine(
        base,
        repo.sessions,
        repo.readingsSince(monthStart),
        minuteTicker
    ) { (pages, s, last), sessions, readings, _ ->
        val today = DayMath.today()
        val byDay = DayMath.activeByDay(sessions)
        val todayReadings = readings.filter { DayMath.dayOf(it.readAt) == today }.map { it.durationMillis }
        val todaySummary = SpeedStats.summarize(todayReadings)
        val monthSummary = SpeedStats.summarize(readings.map { it.durationMillis })
        val sum = pages.fold(0L) { acc, p -> acc + p.readCount }
        val weekAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        HomeUiState(
            loading = false,
            todayMillis = byDay[today] ?: 0L,
            goalMinutes = s.dailyGoalMinutes,
            streak = DayMath.streak(sessions, s.dailyGoalMinutes, today),
            nextPage = PracticePlan.nextStartPage(last, s.totalPages),
            hasHistory = last != null,
            totalPages = s.totalPages,
            target = s.targetCount,
            pagesDone = pages.count { it.readCount >= s.targetCount },
            averageCount = if (pages.isEmpty()) 0f else sum.toFloat() / pages.size,
            khatmCount = s.khatmCount,
            todayReadings = todaySummary?.count ?: 0,
            todayAvgMillis = todaySummary?.averageMillis,
            monthAvgMillis = monthSummary?.averageMillis,
            attention = pages.filter { it.readCount < s.targetCount }
                .sortedWith(compareBy<PageEntity> { it.readCount }.thenBy { it.pageNumber })
                .take(6),
            backupWarning = s.lastBackupAt < weekAgo,
            neverBackedUp = s.lastBackupAt == 0L
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    fun addManualMinutes(minutes: Int) {
        viewModelScope.launch {
            repo.addManualMinutes(minutes)
            container.refreshWidget()
        }
    }

    fun setKhatmCount(value: Int) {
        container.settings.setKhatmCount(value)
    }
}
