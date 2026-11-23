package uz.abdulaziz.quronsanoq.ui.practice

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.engine.DurationFormat
import uz.abdulaziz.quronsanoq.engine.QuranLayout
import uz.abdulaziz.quronsanoq.engine.SpeedStats
import uz.abdulaziz.quronsanoq.ui.components.AppIcons
import uz.abdulaziz.quronsanoq.ui.components.ConfirmDialog
import uz.abdulaziz.quronsanoq.ui.components.ProgressRing
import uz.abdulaziz.quronsanoq.ui.components.SectionCard
import uz.abdulaziz.quronsanoq.ui.components.SectionTitle
import uz.abdulaziz.quronsanoq.ui.components.StatTile
import uz.abdulaziz.quronsanoq.ui.components.appViewModel
import uz.abdulaziz.quronsanoq.ui.theme.NumberTextStyle
import uz.abdulaziz.quronsanoq.ui.theme.TimerTextStyle

private val FasterColor = Color(0xFF2E8B57)
private val SlowerColor = Color(0xFFC0563E)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeScreen(startPage: Int, pageCount: Int, reps: Int, onExit: () -> Unit) {
    val vm = appViewModel(key = "practice-$startPage-$pageCount-$reps") {
        PracticeViewModel(it, startPage, pageCount, reps)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    var confirmExit by remember { mutableStateOf(false) }

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val active = state.phase == PracticePhase.RUNNING || state.phase == PracticePhase.PAUSED
    BackHandler(enabled = active) { confirmExit = true }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.practice_title)) },
                navigationIcon = {
                    IconButton(onClick = { if (active) confirmExit = true else onExit() }) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_close))
                    }
                }
            )
        }
    ) { inner ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .navigationBarsPadding()
        ) {
            when (state.phase) {
                PracticePhase.LOADING -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                PracticePhase.FINISHED -> SummaryContent(state = state, onExit = onExit)
                else -> RunContent(
                    state = state,
                    onStart = vm::start,
                    onLap = vm::completeReading,
                    onPause = vm::pauseOrResume,
                    onUndo = vm::undoLast,
                    onFinish = { confirmExit = true }
                )
            }
        }
    }

    if (confirmExit) {
        ConfirmDialog(
            title = stringResource(R.string.practice_finish_title),
            message = stringResource(R.string.practice_finish_message, state.progress.completedReadings),
            confirmText = stringResource(R.string.practice_finish),
            onConfirm = {
                confirmExit = false
                vm.finish()
            },
            onDismiss = { confirmExit = false }
        )
    }
}

@Composable
private fun RunContent(
    state: PracticeUiState,
    onStart: () -> Unit,
    onLap: () -> Unit,
    onPause: () -> Unit,
    onUndo: () -> Unit,
    onFinish: () -> Unit
) {
    val progress = state.progress
    val page = progress.currentPage ?: progress.plan.pages.last()
    val juz = QuranLayout.juzForPage(page, state.totalPages)
    val prevAvg = state.previousAvgByPage[page]
    val ready = state.phase == PracticePhase.READY
    val paused = state.phase == PracticePhase.PAUSED
    val goalMillis = state.goalMinutes.coerceAtLeast(1) * 60_000L

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.practice_page, page),
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = stringResource(
                R.string.practice_rep_line,
                juz,
                progress.currentRep,
                progress.plan.repsPerPage
            ),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(
            progress = { progress.completedReadings.toFloat() / progress.plan.totalReadings.coerceAtLeast(1) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
        Text(
            text = stringResource(R.string.practice_overall, progress.completedReadings, progress.plan.totalReadings),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            textAlign = TextAlign.End
        )

        Spacer(Modifier.height(16.dp))
        ProgressRing(
            progress = state.todayMillis.toFloat() / goalMillis.toFloat(),
            size = 232.dp,
            stroke = 10.dp
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = DurationFormat.clock(state.lapMillis),
                    style = TimerTextStyle,
                    color = if (paused) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(if (paused) R.string.practice_paused else R.string.practice_current_reading),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (prevAvg != null && !ready) {
                    val diff = state.lapMillis - prevAvg
                    Text(
                        text = deltaText(diff),
                        style = MaterialTheme.typography.labelLarge.merge(NumberTextStyle),
                        color = if (diff <= 0) FasterColor else SlowerColor
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            StatTile(
                label = stringResource(R.string.practice_session_time),
                value = DurationFormat.clock(state.totalMillis),
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = stringResource(R.string.practice_today_goal, state.goalMinutes),
                value = stringResource(R.string.minutes_short, DurationFormat.minutes(state.todayMillis)),
                modifier = Modifier.weight(1f),
                accent = MaterialTheme.colorScheme.tertiary
            )
            StatTile(
                label = stringResource(R.string.practice_page_avg),
                value = prevAvg?.let { DurationFormat.clock(it) } ?: stringResource(R.string.dash),
                modifier = Modifier.weight(1f),
                accent = MaterialTheme.colorScheme.secondary
            )
        }

        Spacer(Modifier.height(20.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            FilledTonalIconButton(
                onClick = onUndo,
                enabled = !ready && state.laps.isNotEmpty(),
                modifier = Modifier.size(56.dp)
            ) {
                Icon(AppIcons.Undo, contentDescription = stringResource(R.string.practice_undo))
            }
            Button(
                onClick = if (ready) onStart else onLap,
                enabled = ready || !paused,
                shape = CircleShape,
                contentPadding = ButtonDefaults.ContentPadding,
                modifier = Modifier.size(132.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        if (ready) Icons.Filled.PlayArrow else Icons.Filled.Check,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        text = stringResource(if (ready) R.string.practice_start else R.string.practice_done_reading),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                }
            }
            FilledTonalIconButton(
                onClick = onPause,
                enabled = !ready,
                modifier = Modifier.size(56.dp)
            ) {
                Icon(
                    if (paused) Icons.Filled.PlayArrow else AppIcons.Pause,
                    contentDescription = stringResource(if (paused) R.string.practice_resume else R.string.practice_pause)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        if (!ready) {
            TextButton(onClick = onFinish) {
                Icon(AppIcons.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.practice_finish))
            }
        } else {
            Text(
                text = stringResource(R.string.practice_ready_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        val pageLaps = state.lapsOnCurrentPage
        if (pageLaps.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            SectionCard {
                SectionTitle(stringResource(R.string.practice_laps_title, page))
                Spacer(Modifier.height(8.dp))
                pageLaps.forEach { lap ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.practice_lap_label, lap.rep),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        if (prevAvg != null) {
                            val diff = lap.durationMillis - prevAvg
                            Text(
                                text = deltaText(diff),
                                style = MaterialTheme.typography.bodySmall.merge(NumberTextStyle),
                                color = if (diff <= 0) FasterColor else SlowerColor
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        Text(
                            text = DurationFormat.clock(lap.durationMillis),
                            style = MaterialTheme.typography.titleMedium.merge(NumberTextStyle)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun deltaText(diffMillis: Long): String {
    val clock = DurationFormat.clock(kotlin.math.abs(diffMillis))
    return if (diffMillis <= 0) {
        stringResource(R.string.delta_faster, clock)
    } else {
        stringResource(R.string.delta_slower, clock)
    }
}

@Composable
private fun SummaryContent(state: PracticeUiState, onExit: () -> Unit) {
    val summary = state.summary ?: return
    val change = if (summary.averageMillis != null && summary.previousAverageMillis != null) {
        SpeedStats.changePercent(summary.previousAverageMillis, summary.averageMillis)
    } else {
        null
    }
    val goalMillis = summary.goalMinutes.coerceAtLeast(1) * 60_000L
    val goalDone = summary.todayMillisAfter >= goalMillis

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = stringResource(R.string.summary_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.primary
        )
        SectionCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
            Row {
                StatTile(
                    label = stringResource(R.string.summary_time),
                    value = DurationFormat.clock(summary.totalMillis),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = stringResource(R.string.stat_readings),
                    value = summary.readings.toString(),
                    modifier = Modifier.weight(1f),
                    accent = MaterialTheme.colorScheme.tertiary
                )
            }
            Spacer(Modifier.height(14.dp))
            Row {
                StatTile(
                    label = stringResource(R.string.summary_avg),
                    value = summary.averageMillis?.let { DurationFormat.clock(it) } ?: stringResource(R.string.dash),
                    modifier = Modifier.weight(1f)
                )
                StatTile(
                    label = summary.bestPage?.let { stringResource(R.string.summary_best_page, it) }
                        ?: stringResource(R.string.stat_best),
                    value = summary.bestMillis?.let { DurationFormat.clock(it) } ?: stringResource(R.string.dash),
                    modifier = Modifier.weight(1f),
                    accent = MaterialTheme.colorScheme.tertiary
                )
            }
        }
        if (change != null) {
            SectionCard {
                Text(
                    text = if (change <= 0) {
                        stringResource(R.string.summary_faster, -change)
                    } else {
                        stringResource(R.string.summary_slower, change)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = if (change <= 0) FasterColor else SlowerColor
                )
                Text(
                    text = stringResource(
                        R.string.summary_compare_hint,
                        DurationFormat.clock(summary.previousAverageMillis ?: 0L)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        SectionCard {
            Text(
                text = if (goalDone) {
                    stringResource(R.string.summary_goal_done)
                } else {
                    stringResource(
                        R.string.summary_goal_left,
                        DurationFormat.minutes((goalMillis - summary.todayMillisAfter).coerceAtLeast(0L))
                    )
                },
                style = MaterialTheme.typography.titleMedium
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (summary.todayMillisAfter.toFloat() / goalMillis.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
        }
        HorizontalDivider()
        Text(
            text = stringResource(R.string.summary_tajweed_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Button(
            onClick = onExit,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) { Text(stringResource(R.string.summary_close)) }
    }
}
