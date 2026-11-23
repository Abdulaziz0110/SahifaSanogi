package uz.abdulaziz.quronsanoq.ui.practice

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import uz.abdulaziz.quronsanoq.AppContainer
import uz.abdulaziz.quronsanoq.data.DayMath
import uz.abdulaziz.quronsanoq.engine.PracticePlan
import uz.abdulaziz.quronsanoq.engine.PracticeProgress
import uz.abdulaziz.quronsanoq.engine.SpeedStats
import uz.abdulaziz.quronsanoq.engine.Stopwatch

enum class PracticePhase { LOADING, READY, RUNNING, PAUSED, FINISHED }

data class Lap(
    val readingId: Long,
    val page: Int,
    val rep: Int,
    val durationMillis: Long
)

data class PracticeSummary(
    val totalMillis: Long,
    val readings: Int,
    val averageMillis: Long?,
    val bestMillis: Long?,
    val bestPage: Int?,
    val previousAverageMillis: Long?,
    val todayMillisAfter: Long,
    val goalMinutes: Int
)

data class PracticeUiState(
    val phase: PracticePhase = PracticePhase.LOADING,
    val progress: PracticeProgress,
    val stopwatch: Stopwatch = Stopwatch(),
    val now: Long = 0L,
    val laps: List<Lap> = emptyList(),
    val previousAvgByPage: Map<Int, Long> = emptyMap(),
    val previousOverallAvg: Long? = null,
    val todayBeforeMillis: Long = 0L,
    val goalMinutes: Int = 60,
    val totalPages: Int = 604,
    val summary: PracticeSummary? = null
) {
    val lapMillis: Long get() = stopwatch.lapMillis(now)
    val totalMillis: Long get() = stopwatch.totalMillis(now)
    val todayMillis: Long get() = todayBeforeMillis + totalMillis
    val lapsOnCurrentPage: List<Lap>
        get() = progress.currentPage?.let { p -> laps.filter { it.page == p } } ?: emptyList()
}

class PracticeViewModel(
    private val container: AppContainer,
    startPage: Int,
    pageCount: Int,
    reps: Int
) : ViewModel() {

    private val repo = container.repository
    private val mutex = Mutex()
    private var sessionId: Long? = null
    private var tickerJob: Job? = null
    private var lastSaveAt = 0L

    private val _state: MutableStateFlow<PracticeUiState>
    val state: StateFlow<PracticeUiState>

    init {
        val settings = container.settings.current
        val plan = PracticePlan.create(startPage, pageCount, reps, settings.totalPages)
        _state = MutableStateFlow(
            PracticeUiState(
                progress = PracticeProgress(plan),
                goalMinutes = settings.dailyGoalMinutes,
                totalPages = settings.totalPages
            )
        )
        state = _state.asStateFlow()
        container.settings.setPracticeDefaults(plan.pages.size, plan.repsPerPage)
        viewModelScope.launch { loadHistory(plan) }
    }

    private suspend fun loadHistory(plan: PracticePlan) {
        val byPage = HashMap<Int, Long>()
        for (p in plan.pages.distinct()) {
            SpeedStats.summarize(repo.durationsForPage(p))?.let { byPage[p] = it.averageMillis }
        }
        val today = DayMath.today()
        val monthStart = DayMath.startOfDay(today.minusDays(29))
        val recent = repo.readingsSince(monthStart).first()
        val overall = SpeedStats.summarize(recent.map { it.durationMillis })?.averageMillis
        val todayBefore = repo.activeMillisBetween(DayMath.startOfDay(today), DayMath.startOfDay(today.plusDays(1)))
        _state.update {
            it.copy(
                phase = PracticePhase.READY,
                previousAvgByPage = byPage,
                previousOverallAvg = overall,
                todayBeforeMillis = todayBefore,
                now = SystemClock.elapsedRealtime()
            )
        }
    }

    fun start() {
        if (_state.value.phase != PracticePhase.READY) return
        val now = SystemClock.elapsedRealtime()
        _state.update { it.copy(phase = PracticePhase.RUNNING, stopwatch = it.stopwatch.start(now), now = now) }
        startTicker()
        viewModelScope.launch {
            mutex.withLock { sessionId = repo.startSession() }
        }
    }

    fun pauseOrResume() {
        val now = SystemClock.elapsedRealtime()
        when (_state.value.phase) {
            PracticePhase.RUNNING -> {
                _state.update { it.copy(phase = PracticePhase.PAUSED, stopwatch = it.stopwatch.pause(now), now = now) }
                saveActive()
            }
            PracticePhase.PAUSED -> {
                _state.update { it.copy(phase = PracticePhase.RUNNING, stopwatch = it.stopwatch.start(now), now = now) }
                startTicker()
            }
            else -> Unit
        }
    }

    /** "O'qidim" — joriy betni bir marta o'qish yakunlandi. */
    fun completeReading() {
        val tapAt = SystemClock.elapsedRealtime()
        val snapshot = _state.value
        if (snapshot.phase != PracticePhase.RUNNING) return
        if (snapshot.stopwatch.lapMillis(tapAt) < MIN_LAP_MILLIS) return
        viewModelScope.launch {
            mutex.withLock {
                val current = _state.value
                if (current.phase != PracticePhase.RUNNING) return@withLock
                val page = current.progress.currentPage ?: return@withLock
                val lap = current.stopwatch.lap(tapAt)
                if (lap.durationMillis < MIN_LAP_MILLIS) return@withLock
                val sid = sessionId ?: repo.startSession().also { sessionId = it }
                val id = repo.recordReading(sid, page, lap.durationMillis, lap.stopwatch.totalMillis(tapAt))
                val newProgress = current.progress.advance()
                _state.update {
                    it.copy(
                        stopwatch = lap.stopwatch,
                        progress = newProgress,
                        laps = it.laps + Lap(id, page, current.progress.currentRep, lap.durationMillis),
                        now = tapAt
                    )
                }
                if (newProgress.isFinished) finishLocked()
            }
        }
    }

    fun undoLast() {
        viewModelScope.launch {
            mutex.withLock {
                val current = _state.value
                if (current.phase != PracticePhase.RUNNING && current.phase != PracticePhase.PAUSED) return@withLock
                val last = current.laps.lastOrNull() ?: return@withLock
                val sid = sessionId ?: return@withLock
                val now = SystemClock.elapsedRealtime()
                val restored = current.stopwatch.restoreLap(last.durationMillis)
                repo.undoReading(last.readingId, sid, restored.totalMillis(now))
                _state.update {
                    it.copy(
                        stopwatch = restored,
                        progress = it.progress.undo(),
                        laps = it.laps.dropLast(1),
                        now = now
                    )
                }
            }
        }
    }

    fun finish() {
        viewModelScope.launch { mutex.withLock { finishLocked() } }
    }

    private suspend fun finishLocked() {
        val current = _state.value
        if (current.phase == PracticePhase.FINISHED) return
        val now = SystemClock.elapsedRealtime()
        val stopped = current.stopwatch.pause(now)
        val total = stopped.totalMillis(now)
        sessionId?.let { repo.finishSession(it, total) }
        tickerJob?.cancel()
        val valid = current.laps.filter { it.durationMillis >= SpeedStats.MIN_VALID_MILLIS }
        val summary = SpeedStats.summarize(valid.map { it.durationMillis })
        val best = valid.minByOrNull { it.durationMillis }
        _state.update {
            it.copy(
                phase = PracticePhase.FINISHED,
                stopwatch = stopped,
                now = now,
                summary = PracticeSummary(
                    totalMillis = total,
                    readings = current.laps.size,
                    averageMillis = summary?.averageMillis,
                    bestMillis = best?.durationMillis,
                    bestPage = best?.page,
                    previousAverageMillis = current.previousOverallAvg,
                    todayMillisAfter = current.todayBeforeMillis + total,
                    goalMinutes = current.goalMinutes
                )
            )
        }
        container.refreshWidget()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive && _state.value.phase == PracticePhase.RUNNING) {
                val now = SystemClock.elapsedRealtime()
                _state.update { it.copy(now = now) }
                if (now - lastSaveAt >= SAVE_INTERVAL_MILLIS) {
                    lastSaveAt = now
                    saveActive()
                }
                delay(TICK_MILLIS)
            }
        }
    }

    private fun saveActive() {
        val sid = sessionId ?: return
        val total = _state.value.let { it.stopwatch.totalMillis(SystemClock.elapsedRealtime()) }
        viewModelScope.launch { repo.updateSessionActive(sid, total) }
    }

    override fun onCleared() {
        val sid = sessionId
        val current = _state.value
        if (sid != null && current.phase != PracticePhase.FINISHED) {
            val total = current.stopwatch.totalMillis(SystemClock.elapsedRealtime())
            container.applicationScope.launch {
                repo.finishSession(sid, total)
                container.refreshWidgetNow()
            }
        }
        super.onCleared()
    }

    companion object {
        private const val MIN_LAP_MILLIS = 1_500L
        private const val TICK_MILLIS = 200L
        private const val SAVE_INTERVAL_MILLIS = 15_000L
    }
}
