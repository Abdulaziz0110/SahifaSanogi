package uz.abdulaziz.quronsanoq.ui.practice

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.ui.kit.rememberLoaded
import uz.abdulaziz.quronsanoq.data.mushaf.MushafPageData
import uz.abdulaziz.quronsanoq.data.mushaf.QuranMeta
import uz.abdulaziz.quronsanoq.engine.DurationFormat
import uz.abdulaziz.quronsanoq.engine.PracticePlan
import uz.abdulaziz.quronsanoq.ui.components.appContainer
import uz.abdulaziz.quronsanoq.ui.components.appViewModel
import uz.abdulaziz.quronsanoq.ui.kit.IconAction
import uz.abdulaziz.quronsanoq.ui.kit.LinearMeter
import uz.abdulaziz.quronsanoq.ui.kit.NumberTile
import uz.abdulaziz.quronsanoq.ui.kit.PaperTopBar
import uz.abdulaziz.quronsanoq.ui.kit.PrimaryButton
import uz.abdulaziz.quronsanoq.ui.kit.SCard
import uz.abdulaziz.quronsanoq.ui.kit.Stepper
import uz.abdulaziz.quronsanoq.ui.mushaf.MushafFont
import uz.abdulaziz.quronsanoq.ui.mushaf.MushafPage
import uz.abdulaziz.quronsanoq.ui.theme.Sahifa
import uz.abdulaziz.quronsanoq.ui.theme.SerifFont
import uz.abdulaziz.quronsanoq.ui.theme.pageColors

@Composable
fun PracticeSetupScreen(initialStart: Int, onBack: () -> Unit, onStart: (start: Int, count: Int, reps: Int) -> Unit) {
    val container = appContainer()
    val s = container.settings.current
    var start by rememberSaveable { mutableIntStateOf(initialStart.coerceIn(1, 604)) }
    var count by rememberSaveable { mutableIntStateOf(s.practicePageCount.coerceIn(1, 20)) }
    var reps by rememberSaveable { mutableIntStateOf(s.practiceReps.coerceIn(1, 50)) }
    val c = Sahifa.colors
    val plan = PracticePlan.create(start, count, reps, 604)
    val name by rememberLoaded("", start) {
        val p = container.quranDb.page(start)
        p.surahIds.mapNotNull { container.quranDb.surah(it)?.nameUz }.joinToString(", ")
    }
    Column(Modifier.fillMaxSize()) {
        PaperTopBar(stringResource(R.string.practice_title), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            SCard(Modifier.fillMaxWidth()) {
                SetupRow(stringResource(R.string.practice_start_page), name) { Stepper(start, { start = it }, 1..604) }
                Spacer(Modifier.height(14.dp))
                SetupRow(stringResource(R.string.practice_pages), null) { Stepper(count, { count = it }, 1..20) }
                Spacer(Modifier.height(14.dp))
                SetupRow(stringResource(R.string.practice_reps), null) { Stepper(reps, { reps = it }, 1..50) }
            }
            Spacer(Modifier.height(12.dp))
            SCard(Modifier.fillMaxWidth(), color = c.accentTint, border = false) {
                Text(stringResource(R.string.practice_plan), style = Sahifa.type.label, color = c.inkSoft)
                Text(
                    stringResource(R.string.practice_plan_pages, plan.pages.first(), plan.pages.last()),
                    style = Sahifa.type.name, color = c.ink
                )
                Text(stringResource(R.string.practice_plan_total, plan.pages.size, plan.repsPerPage, plan.totalReadings), style = Sahifa.type.label, color = c.inkSoft)
            }
        }
        PrimaryButton(
            stringResource(R.string.action_start), { onStart(start, count, reps) },
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars).padding(16.dp),
            icon = R.drawable.ic_play
        )
    }
}

@Composable
private fun SetupRow(title: String, subtitle: String?, control: @Composable () -> Unit) {
    val c = Sahifa.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = Sahifa.type.bodyStrong, color = c.ink)
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = Sahifa.type.small, color = c.inkSoft)
        }
        control()
    }
}

@Composable
fun PracticeScreen(startPage: Int, pageCount: Int, reps: Int, onExit: () -> Unit) {
    val vm = appViewModel(key = "practice-$startPage-$pageCount-$reps") { PracticeViewModel(it, startPage, pageCount, reps) }
    val s by vm.state.collectAsStateWithLifecycle()
    val container = appContainer()
    val settings by container.settings.state.collectAsStateWithLifecycle()
    val c = Sahifa.colors
    val colors = pageColors(settings.readerTheme, c)
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val meta by rememberLoaded<QuranMeta?>(null, Unit) { container.quranDb.meta() }
    val page = s.progress.currentPage ?: s.progress.plan.pages.last()
    val data by rememberLoaded<MushafPageData?>(null, page) { container.quranDb.page(page) }

    Column(Modifier.fillMaxSize().background(colors.paper)) {
        PaperTopBar(
            title = stringResource(R.string.page_n, page),
            subtitle = stringResource(R.string.practice_rep, s.progress.currentRep, s.progress.plan.repsPerPage),
            onBack = onExit,
            background = colors.paper
        )
        LinearMeter(
            s.progress.completedReadings.toFloat() / s.progress.plan.totalReadings.coerceAtLeast(1),
            Modifier.padding(horizontal = 16.dp), height = 6.dp
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val d = data
            val m = meta
            if (s.phase == PracticePhase.FINISHED && s.summary != null) {
                SummaryCard(s)
            } else if (d != null && m != null) {
                // Mashqda ham o'qish oynasidagi shrift: asl mushaf yuklangan bo'lsa, o'shani ishlatadi
                val fonts = container.mushafFonts
                val usePrint = settings.useV1Font && fonts.isInstalled()
                val family = remember(page, usePrint) { if (usePrint) fonts.typeface(page)?.let { FontFamily(it) } else null }
                val basmala = remember(usePrint) { if (usePrint) fonts.typeface(1)?.let { FontFamily(it) } else null }
                MushafPage(
                    data = d, meta = m, font = family?.let { MushafFont.Print(it, basmala) } ?: MushafFont.Hafs, colors = colors,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(c.cover)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(DurationFormat.clock(s.lapMillis), style = Sahifa.type.display.copy(fontSize = 40.sp), color = c.onCover)
                    val prev = s.previousAvgByPage[page]
                    Text(
                        if (prev != null) stringResource(R.string.practice_prev_avg, DurationFormat.clock(prev)) else stringResource(R.string.practice_current_read),
                        style = Sahifa.type.small, color = c.onCoverSoft
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(DurationFormat.clock(s.totalMillis), style = Sahifa.type.name.copy(fontFamily = SerifFont), color = c.goldBright)
                    Text(stringResource(R.string.practice_today, DurationFormat.minutes(s.todayMillis).toInt(), s.goalMinutes), style = Sahifa.type.small, color = c.onCoverSoft)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                when (s.phase) {
                    PracticePhase.LOADING, PracticePhase.READY -> PrimaryButton(
                        stringResource(R.string.action_start), vm::start, Modifier.weight(1f), icon = R.drawable.ic_play,
                        enabled = s.phase == PracticePhase.READY, container = c.goldBright, content = c.coverDeep
                    )
                    PracticePhase.RUNNING, PracticePhase.PAUSED -> {
                        IconAction(R.drawable.ic_undo, stringResource(R.string.action_undo), vm::undoLast, tint = c.onCover, background = c.coverDeep, enabled = s.laps.isNotEmpty())
                        PrimaryButton(
                            stringResource(R.string.practice_done_reading), vm::completeReading, Modifier.weight(1f), icon = R.drawable.ic_check,
                            enabled = s.phase == PracticePhase.RUNNING, container = c.goldBright, content = c.coverDeep
                        )
                        IconAction(
                            if (s.phase == PracticePhase.RUNNING) R.drawable.ic_pause else R.drawable.ic_play,
                            stringResource(R.string.audio_pause), vm::pauseOrResume, tint = c.onCover, background = c.coverDeep
                        )
                    }
                    PracticePhase.FINISHED -> PrimaryButton(stringResource(R.string.action_close), onExit, Modifier.weight(1f), container = c.goldBright, content = c.coverDeep)
                }
            }
            if (s.phase == PracticePhase.RUNNING || s.phase == PracticePhase.PAUSED) {
                uz.abdulaziz.quronsanoq.ui.kit.TextAction(stringResource(R.string.practice_finish), vm::finish, Modifier.align(Alignment.CenterHorizontally), color = c.onCoverSoft)
            }
        }
    }
}

@Composable
private fun SummaryCard(s: PracticeUiState) {
    val c = Sahifa.colors
    val sum = s.summary ?: return
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text(stringResource(R.string.practice_summary), style = Sahifa.type.title, color = c.ink)
        Spacer(Modifier.height(12.dp))
        SCard(Modifier.fillMaxWidth()) {
            Row {
                NumberTile(DurationFormat.clock(sum.totalMillis), stringResource(R.string.practice_total_time), Modifier.weight(1f))
                NumberTile(sum.readings.toString(), stringResource(R.string.practice_readings), Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row {
                NumberTile(sum.averageMillis?.let { DurationFormat.clock(it) } ?: "—", stringResource(R.string.practice_avg), Modifier.weight(1f))
                NumberTile(
                    sum.bestMillis?.let { DurationFormat.clock(it) } ?: "—",
                    sum.bestPage?.let { stringResource(R.string.practice_best_page, it) } ?: stringResource(R.string.practice_best),
                    Modifier.weight(1f)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        val goalDone = DurationFormat.minutes(sum.todayMillisAfter) >= sum.goalMinutes
        Text(
            if (goalDone) stringResource(R.string.home_goal_done) else stringResource(R.string.practice_today, DurationFormat.minutes(sum.todayMillisAfter).toInt(), sum.goalMinutes),
            style = Sahifa.type.bodyStrong, color = if (goalDone) c.done else c.ink
        )
        Spacer(Modifier.width(1.dp))
    }
}
