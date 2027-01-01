package uz.abdulaziz.quronsanoq.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.abdulaziz.quronsanoq.AppContainer
import uz.abdulaziz.quronsanoq.data.DayMath
import uz.abdulaziz.quronsanoq.data.mushaf.Surah
import uz.abdulaziz.quronsanoq.engine.HifzPlanner
import uz.abdulaziz.quronsanoq.engine.HifzSettings
import uz.abdulaziz.quronsanoq.engine.PracticePlan
import uz.abdulaziz.quronsanoq.engine.StreakResult

data class ContinueInfo(val page: Int, val surahName: String, val juz: Int)

data class HomeUiState(
    val loading: Boolean = true,
    val todayMillis: Long = 0L,
    val goalMinutes: Int = 60,
    val streak: StreakResult = StreakResult(0, 0, false),
    val todayReadings: Int = 0,
    val continueInfo: ContinueInfo? = null,
    val nextPracticePage: Int = 1,
    val pagesDone: Int = 0,
    val target: Int = 20,
    val hifzStarted: Boolean = false,
    val hifzNew: List<Int> = emptyList(),
    val hifzRecent: Int = 0,
    val hifzReview: Int = 0,
    val memorized: Int = 0,
    val dhikr: String = "tong",
    val backupDue: Boolean = false
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.repository
    private val surahs = MutableStateFlow<List<Surah>>(emptyList())
    private val pageSurah = MutableStateFlow<Map<Int, Pair<String, Int>>>(emptyMap())

    private val minuteTicker = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000L)
        }
    }

    init {
        viewModelScope.launch { surahs.value = container.quranDb.surahs() }
    }

    private val base = combine(repo.pages, container.settings.state, repo.lastReadPage, surahs, pageSurah) { pages, s, last, sur, ps ->
        Base(pages.count { it.readCount >= s.targetCount }, s, last, sur, ps)
    }

    private data class Base(
        val pagesDone: Int,
        val s: uz.abdulaziz.quronsanoq.data.AppSettings,
        val last: Int?,
        val surahs: List<Surah>,
        val pageSurah: Map<Int, Pair<String, Int>>
    )

    val state: StateFlow<HomeUiState> = combine(base, repo.sessions, container.hifz.pages, minuteTicker) { b, sessions, hifz, _ ->
        val s = b.s
        val today = DayMath.today()
        val byDay = DayMath.activeByDay(sessions)
        val plan = HifzPlanner.plan(hifz, DayMath.epochDay(today), HifzSettings(s.hifzDailyNew, s.hifzDailyReview, 7, s.hifzBackward))
        val cont = if (s.hasLastPage) {
            val info = b.pageSurah[s.lastPage]
            if (info == null) requestPageInfo(s.lastPage)
            ContinueInfo(s.lastPage, info?.first ?: "", info?.second ?: 0)
        } else {
            null
        }
        val hour = LocalTime.now().hour
        val monthAgo = System.currentTimeMillis() - 14L * 24 * 60 * 60 * 1000
        HomeUiState(
            loading = false,
            todayMillis = byDay[today] ?: 0L,
            goalMinutes = s.dailyGoalMinutes,
            streak = DayMath.streak(sessions, s.dailyGoalMinutes, today),
            continueInfo = cont,
            nextPracticePage = PracticePlan.nextStartPage(b.last, s.totalPages),
            pagesDone = b.pagesDone,
            target = s.targetCount,
            hifzStarted = s.hifzStarted || hifz.isNotEmpty(),
            hifzNew = plan.newPages,
            hifzRecent = plan.recent.size,
            hifzReview = plan.review.size,
            memorized = HifzPlanner.progress(hifz.values).memorized,
            dhikr = if (hour in 3..11) "tong" else if (hour in 15..23) "kech" else "istigfor",
            backupDue = s.lastBackupAt < monthAgo && sessions.size >= 3
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    private val requested = HashSet<Int>()

    private fun requestPageInfo(page: Int) {
        if (!requested.add(page)) return
        viewModelScope.launch {
            val data = container.quranDb.page(page)
            val sid = data.surahIds.lastOrNull() ?: data.firstAyah?.surah ?: 1
            val name = container.quranDb.surah(sid)?.nameUz ?: ""
            pageSurah.value = pageSurah.value + (page to (name to data.juz))
        }
    }

    fun addManualMinutes(minutes: Int) {
        viewModelScope.launch {
            repo.addManualMinutes(minutes)
            container.refreshWidget()
        }
    }
}
