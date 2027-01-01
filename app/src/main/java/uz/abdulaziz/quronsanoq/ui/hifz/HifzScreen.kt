package uz.abdulaziz.quronsanoq.ui.hifz

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.abdulaziz.quronsanoq.AppContainer
import uz.abdulaziz.quronsanoq.LocalSnackbar
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.data.DayMath
import uz.abdulaziz.quronsanoq.engine.HifzPage
import uz.abdulaziz.quronsanoq.engine.HifzPlan
import uz.abdulaziz.quronsanoq.engine.HifzPlanner
import uz.abdulaziz.quronsanoq.engine.HifzRating
import uz.abdulaziz.quronsanoq.engine.HifzSettings
import uz.abdulaziz.quronsanoq.engine.HifzStatus
import uz.abdulaziz.quronsanoq.engine.QuranLayout
import uz.abdulaziz.quronsanoq.ui.components.appViewModel
import uz.abdulaziz.quronsanoq.ui.kit.CoverHeader
import uz.abdulaziz.quronsanoq.ui.kit.IconAction
import uz.abdulaziz.quronsanoq.ui.kit.LinearMeter
import uz.abdulaziz.quronsanoq.ui.kit.PrimaryButton
import uz.abdulaziz.quronsanoq.ui.kit.SCard
import uz.abdulaziz.quronsanoq.ui.kit.SDivider
import uz.abdulaziz.quronsanoq.ui.kit.SIcon
import uz.abdulaziz.quronsanoq.ui.kit.SRow
import uz.abdulaziz.quronsanoq.ui.kit.SahifaSheet
import uz.abdulaziz.quronsanoq.ui.kit.SecondaryButton
import uz.abdulaziz.quronsanoq.ui.kit.Segmented
import uz.abdulaziz.quronsanoq.ui.kit.StatusTag
import uz.abdulaziz.quronsanoq.ui.kit.Stepper
import uz.abdulaziz.quronsanoq.ui.kit.TextAction
import uz.abdulaziz.quronsanoq.ui.reader.RatingRow
import uz.abdulaziz.quronsanoq.ui.theme.Sahifa
import uz.abdulaziz.quronsanoq.ui.theme.SerifFont

data class HifzUi(
    val loading: Boolean = true,
    val started: Boolean = false,
    val plan: HifzPlan = HifzPlan(emptyList(), emptyList(), emptyList()),
    val pages: Map<Int, HifzPage> = emptyMap(),
    val names: Map<Int, String> = emptyMap(),
    val memorized: Int = 0,
    val learning: Int = 0,
    val juzDone: Int = 0,
    val overdue: Int = 0,
    val doneToday: Int = 0,
    val dailyNew: Int = 1,
    val dailyReview: Int = 10,
    val backward: Boolean = true,
    val tomorrow: Int = 0,
    val weakPages: List<Int> = emptyList()
)

class HifzViewModel(private val container: AppContainer) : ViewModel() {

    private val names = MutableStateFlow<Map<Int, String>>(emptyMap())

    val state: StateFlow<HifzUi> = combine(container.hifz.pages, container.settings.state, names) { pages, s, n ->
        val today = DayMath.epochDay()
        val settings = HifzSettings(s.hifzDailyNew, s.hifzDailyReview, 7, s.hifzBackward)
        val plan = HifzPlanner.plan(pages, today, settings)
        val next = HifzPlanner.plan(pages, today + 1, settings)
        val planSet = plan.all.toSet()
        val weakPages = pages.values.filter { it.weak && it.page !in planSet }.map { it.page }.sorted().take(10)
        val need = (plan.all + weakPages).filter { it !in n }
        if (need.isNotEmpty()) loadNames(need)
        val prog = HifzPlanner.progress(pages.values)
        val juzDone = (1..30).count { j ->
            val r = QuranLayout.pageRangeOfJuz(j)
            r.all { pages[it]?.status == HifzStatus.MEMORIZED }
        }
        HifzUi(
            loading = false,
            started = s.hifzStarted || pages.isNotEmpty(),
            plan = plan,
            pages = pages,
            names = n,
            memorized = prog.memorized,
            learning = prog.learning,
            juzDone = juzDone,
            overdue = HifzPlanner.overdue(pages.values, today),
            doneToday = pages.values.count { it.lastReviewDay == today },
            dailyNew = s.hifzDailyNew,
            dailyReview = s.hifzDailyReview,
            backward = s.hifzBackward,
            tomorrow = next.recent.size + next.review.size,
            weakPages = weakPages
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HifzUi())

    private val loading = HashSet<Int>()

    private fun loadNames(pages: List<Int>) {
        val todo = pages.filter { loading.add(it) }
        if (todo.isEmpty()) return
        viewModelScope.launch {
            val add = todo.associateWith { container.quranDb.surahNamesOnPage(it) }
            names.value = names.value + add
        }
    }

    fun start(backward: Boolean) {
        val s = container.settings.current
        container.settings.setHifz(s.hifzDailyNew, s.hifzDailyReview, backward)
    }

    fun setPlan(dailyNew: Int, dailyReview: Int, backward: Boolean) = container.settings.setHifz(dailyNew, dailyReview, backward)

    fun memorize(page: Int, onDone: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            val old = container.hifz.get(page)
            container.hifz.setStatus(listOf(page), HifzStatus.MEMORIZED)
            onDone { container.hifz.restore(page, old) }
        }
    }

    fun startLearning(page: Int) {
        viewModelScope.launch { container.hifz.setStatus(listOf(page), HifzStatus.LEARNING) }
    }

    fun rate(page: Int, rating: HifzRating, onDone: (suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            val old = container.hifz.get(page)
            container.hifz.rate(page, rating)
            onDone { container.hifz.restore(page, old) }
        }
    }
}

@Composable
fun HifzScreen(contentPadding: PaddingValues, openReader: (page: Int, hide: Boolean) -> Unit, openMap: () -> Unit, openQuiz: () -> Unit) {
    val vm = appViewModel { HifzViewModel(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    val c = Sahifa.colors
    val snackbar = LocalSnackbar.current
    val scope = rememberCoroutineScope()
    var ratePage by rememberSaveable { mutableIntStateOf(0) }
    var showPlan by rememberSaveable { mutableStateOf(false) }
    val savedMsg = stringResource(R.string.saved)
    val memorizedMsg = stringResource(R.string.hifz_memorized_msg)
    val undo = stringResource(R.string.action_undo)
    val showUndo: (String, suspend () -> Unit) -> Unit = { msg, action ->
        scope.launch {
            if (snackbar.showSnackbar(msg, undo, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) action()
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = contentPadding.calculateBottomPadding() + 16.dp)) {
        CoverHeader(
            title = stringResource(R.string.hifz_title),
            subtitle = stringResource(R.string.hifz_subtitle),
            actions = {
                IconAction(R.drawable.ic_grid, stringResource(R.string.hifz_map), openMap, tint = c.onCover)
                IconAction(R.drawable.ic_question, stringResource(R.string.quiz_title), openQuiz, tint = c.onCover)
                IconAction(R.drawable.ic_sliders, stringResource(R.string.hifz_plan_settings), { showPlan = true }, tint = c.onCover)
            },
            bottom = {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.Bottom) {
                    Text(s.memorized.toString(), style = Sahifa.type.display, color = c.onCover)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.padding(bottom = 8.dp)) {
                        Text(stringResource(R.string.hifz_pages_memorized), style = Sahifa.type.label, color = c.onCover)
                        Text(
                            stringResource(R.string.hifz_progress_sub, s.memorized * 100 / 604, s.juzDone),
                            style = Sahifa.type.small, color = c.goldBright
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                LinearMeter(s.memorized / 604f, Modifier.padding(horizontal = 20.dp), color = c.goldBright, track = c.coverDeep, height = 10.dp)
            }
        )

        if (!s.loading && !s.started) {
            StartCard(onStart = vm::start, openMap = openMap)
            return@Column
        }
        val plan = s.plan
        if (plan.all.isEmpty()) {
            SCard(Modifier.fillMaxWidth().padding(16.dp), color = c.doneTint, border = false) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SIcon(R.drawable.ic_check_circle, tint = c.done, size = 28.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(stringResource(R.string.hifz_all_done), style = Sahifa.type.name, color = c.ink)
                        Text(stringResource(R.string.hifz_done_today, s.doneToday), style = Sahifa.type.label, color = c.inkSoft)
                        if (s.tomorrow > 0) {
                            Text(stringResource(R.string.hifz_tomorrow, s.tomorrow), style = Sahifa.type.label, color = c.inkSoft)
                        }
                    }
                }
            }
        }
        if (plan.newPages.isNotEmpty()) {
            PlanSection(stringResource(R.string.hifz_new), stringResource(R.string.hifz_new_sub), c.learning) {
                for (p in plan.newPages) {
                    val hp = s.pages[p]
                    PlanRow(p, s.names[p], hp) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconAction(R.drawable.ic_book_bookmark, stringResource(R.string.action_read), { openReader(p, false); if (hp == null) vm.startLearning(p) }, tint = c.accent, size = 44.dp)
                            IconAction(R.drawable.ic_eye_off, stringResource(R.string.hifz_test_page), { openReader(p, true) }, tint = c.accent, size = 44.dp)
                            IconAction(R.drawable.ic_check, stringResource(R.string.hifz_memorized_btn), { vm.memorize(p) { u -> showUndo(memorizedMsg, u) } }, tint = c.onAccent, background = c.accent, size = 44.dp)
                        }
                    }
                }
            }
        }
        if (plan.all.isNotEmpty() && plan.recent.isEmpty() && plan.review.isEmpty() && s.memorized > 0) {
            // Takror bugun yo'q yoki bajarilgan: ertangi yukni ko'rsatamiz
            SCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), color = c.doneTint, border = false) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SIcon(R.drawable.ic_check_circle, tint = c.done, size = 28.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            if (s.doneToday > 0) stringResource(R.string.hifz_done_today, s.doneToday) else stringResource(R.string.hifz_review_none),
                            style = Sahifa.type.name, color = c.ink
                        )
                        if (s.tomorrow > 0) {
                            Text(stringResource(R.string.hifz_tomorrow, s.tomorrow), style = Sahifa.type.label, color = c.inkSoft)
                        }
                    }
                }
            }
        }
        if (plan.recent.isNotEmpty()) {
            PlanSection(stringResource(R.string.hifz_recent), stringResource(R.string.hifz_recent_sub), c.accent) {
                for (p in plan.recent) ReviewRow(p, s, openReader) { ratePage = p }
            }
        }
        if (plan.review.isNotEmpty()) {
            PlanSection(stringResource(R.string.hifz_review), stringResource(R.string.hifz_review_sub, s.overdue), c.gold) {
                for (p in plan.review) ReviewRow(p, s, openReader) { ratePage = p }
            }
        }
        if (s.weakPages.isNotEmpty()) {
            PlanSection(stringResource(R.string.hifz_weak_title), stringResource(R.string.hifz_weak_sub), c.weak) {
                for (p in s.weakPages) ReviewRow(p, s, openReader) { ratePage = p }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton(stringResource(R.string.hifz_map), openMap, Modifier.weight(1f), icon = R.drawable.ic_grid)
            SecondaryButton(stringResource(R.string.quiz_title), openQuiz, Modifier.weight(1f), icon = R.drawable.ic_question)
        }
    }

    if (ratePage > 0) {
        val page = ratePage
        SahifaSheet(onDismiss = { ratePage = 0 }) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(stringResource(R.string.hifz_page_title, page), style = Sahifa.type.heading, color = c.ink)
                Text(stringResource(R.string.hide_rate_q), style = Sahifa.type.body, color = c.inkSoft)
                Spacer(Modifier.height(14.dp))
                RatingRow { r ->
                    vm.rate(page, r) { u -> showUndo(savedMsg, u) }
                    ratePage = 0
                }
                Spacer(Modifier.height(10.dp))
                TextAction(stringResource(R.string.hifz_test_page), { ratePage = 0; openReader(page, true) })
            }
        }
    }
    if (showPlan) {
        PlanSheet(s, onDismiss = { showPlan = false }, onChange = vm::setPlan)
    }
}

@Composable
private fun StartCard(onStart: (Boolean) -> Unit, openMap: () -> Unit) {
    val c = Sahifa.colors
    SCard(Modifier.fillMaxWidth().padding(16.dp)) {
        Text(stringResource(R.string.hifz_start_title), style = Sahifa.type.heading, color = c.ink)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.hifz_start_text), style = Sahifa.type.body, color = c.inkSoft)
        Spacer(Modifier.height(16.dp))
        PrimaryButton(stringResource(R.string.hifz_start_back), { onStart(true) }, Modifier.fillMaxWidth(), icon = R.drawable.ic_star)
        Spacer(Modifier.height(10.dp))
        SecondaryButton(stringResource(R.string.hifz_start_forward), { onStart(false) }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        TextAction(stringResource(R.string.hifz_mark_existing), openMap, Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun PlanSection(title: String, subtitle: String, color: Color, content: @Composable () -> Unit) {
    val c = Sahifa.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(Modifier.padding(start = 4.dp, top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
            Spacer(Modifier.width(8.dp))
            Column {
                Text(title, style = Sahifa.type.heading, color = c.ink)
                Text(subtitle, style = Sahifa.type.small, color = c.inkSoft)
            }
        }
        SCard(padding = 0.dp, color = c.card) {
            content()
        }
    }
}

@Composable
private fun PlanRow(page: Int, names: String?, hp: HifzPage?, trailing: @Composable () -> Unit) {
    val c = Sahifa.colors
    SRow(
        title = stringResource(R.string.page_n, page),
        subtitle = names ?: "",
        leading = {
            // Bet raqami sarlavhada bor — bu yerda juz ko'rsatiladi
            Column(
                Modifier.defaultMinSize(46.dp, 46.dp).clip(RoundedCornerShape(12.dp)).background(c.cardAlt).padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(QuranLayout.juzForPage(page).toString(), style = Sahifa.type.label.copy(fontFamily = SerifFont), color = c.ink, maxLines = 1, overflow = TextOverflow.Clip)
                Text(stringResource(R.string.juz_short), style = Sahifa.type.small, color = c.inkSoft, maxLines = 1)
            }
        },
        trailing = trailing,
        minHeight = 64.dp
    )
    if (hp?.weak == true) {
        StatusTag(hp.status, true, Modifier.padding(start = 78.dp, bottom = 8.dp))
    }
    SDivider(inset = 78.dp)
}

@Composable
private fun ReviewRow(page: Int, s: HifzUi, openReader: (Int, Boolean) -> Unit, onRate: () -> Unit) {
    val c = Sahifa.colors
    PlanRow(page, s.names[page], s.pages[page]) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            IconAction(R.drawable.ic_eye_off, stringResource(R.string.hifz_test_page), { openReader(page, true) }, tint = c.accent, size = 44.dp)
            IconAction(R.drawable.ic_check, stringResource(R.string.hifz_reviewed), onRate, tint = c.onAccent, background = c.accent, size = 44.dp)
        }
    }
}

@Composable
private fun PlanSheet(s: HifzUi, onDismiss: () -> Unit, onChange: (Int, Int, Boolean) -> Unit) {
    val c = Sahifa.colors
    SahifaSheet(onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(stringResource(R.string.hifz_plan_settings), style = Sahifa.type.heading, color = c.ink)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.hifz_daily_new), style = Sahifa.type.bodyStrong, color = c.ink)
                    Text(stringResource(R.string.hifz_daily_new_sub), style = Sahifa.type.small, color = c.inkSoft)
                }
                Stepper(s.dailyNew, { onChange(it, s.dailyReview, s.backward) }, 1..5)
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.hifz_daily_review), style = Sahifa.type.bodyStrong, color = c.ink)
                    Text(stringResource(R.string.hifz_daily_review_sub), style = Sahifa.type.small, color = c.inkSoft)
                }
                Stepper(s.dailyReview, { onChange(s.dailyNew, it, s.backward) }, 2..40)
            }
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.hifz_direction), style = Sahifa.type.bodyStrong, color = c.ink)
            Spacer(Modifier.height(8.dp))
            Segmented(
                listOf(stringResource(R.string.hifz_dir_back), stringResource(R.string.hifz_dir_forward)),
                if (s.backward) 0 else 1, { onChange(s.dailyNew, s.dailyReview, it == 0) }
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}
