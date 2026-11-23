package uz.abdulaziz.quronsanoq.ui.home

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.data.DayMath
import uz.abdulaziz.quronsanoq.engine.DurationFormat
import uz.abdulaziz.quronsanoq.engine.QuranLayout
import uz.abdulaziz.quronsanoq.ui.components.AppIcons
import uz.abdulaziz.quronsanoq.ui.components.NumberInputDialog
import uz.abdulaziz.quronsanoq.ui.components.ProgressRing
import uz.abdulaziz.quronsanoq.ui.components.SectionCard
import uz.abdulaziz.quronsanoq.ui.components.SectionTitle
import uz.abdulaziz.quronsanoq.ui.components.StatTile
import uz.abdulaziz.quronsanoq.ui.components.appViewModel
import uz.abdulaziz.quronsanoq.ui.theme.NumberTextStyle

private const val QURAN_APP_PACKAGE = "com.quran.labs.androidquran"

@Composable
fun HomeScreen(
    contentPadding: PaddingValues,
    onStartPractice: (Int) -> Unit,
    onOpenPage: (Int) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStats: () -> Unit
) {
    val vm = appViewModel { HomeViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showManual by remember { mutableStateOf(false) }
    var showKhatm by remember { mutableStateOf(false) }

    val months = stringArrayResource(R.array.month_names)
    val weekdays = stringArrayResource(R.array.weekday_names)
    val today = DayMath.today()
    val dateText = stringResource(
        R.string.home_date,
        today.dayOfMonth,
        months[today.monthValue - 1],
        weekdays[today.dayOfWeek.value - 1]
    )
    val notFoundText = stringResource(R.string.quran_app_not_found)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 8.dp,
            bottom = contentPadding.calculateBottomPadding() + 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") {
            Column(modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                Text(
                    text = stringResource(R.string.home_greeting),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item(key = "goal") {
            GoalCard(
                state = state,
                onStart = { onStartPractice(state.nextPage) },
                onAddManual = { showManual = true }
            )
        }

        if (state.backupWarning && !state.loading) {
            item(key = "backup") {
                SectionCard(
                    modifier = Modifier.clickable { onOpenSettings() },
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    if (state.neverBackedUp) R.string.home_backup_never else R.string.home_backup_old
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                text = stringResource(R.string.home_backup_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                    }
                }
            }
        }

        item(key = "continue") {
            val juz = QuranLayout.juzForPage(state.nextPage, state.totalPages)
            SectionCard(modifier = Modifier.clickable { onStartPractice(state.nextPage) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        AppIcons.Book,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                if (state.hasHistory) R.string.home_continue_title else R.string.home_begin_title
                            ),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(R.string.home_continue_page, state.nextPage, juz),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }
        }

        item(key = "speed") {
            SectionCard(modifier = Modifier.clickable { onOpenStats() }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle(stringResource(R.string.home_speed_title), Modifier.weight(1f))
                    Icon(AppIcons.BarChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(12.dp))
                Row {
                    StatTile(
                        label = stringResource(R.string.home_speed_today, state.todayReadings),
                        value = state.todayAvgMillis?.let { DurationFormat.clock(it) } ?: stringResource(R.string.dash),
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = stringResource(R.string.home_speed_month),
                        value = state.monthAvgMillis?.let { DurationFormat.clock(it) } ?: stringResource(R.string.dash),
                        modifier = Modifier.weight(1f),
                        accent = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }

        item(key = "progress") {
            val fraction = if (state.totalPages > 0) state.pagesDone.toFloat() / state.totalPages else 0f
            SectionCard {
                SectionTitle(stringResource(R.string.home_progress_title))
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.home_pages_done, state.pagesDone, state.totalPages, state.target),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatTile(
                        label = stringResource(R.string.home_average_count),
                        value = stringResource(R.string.decimal_one, state.averageCount),
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = stringResource(R.string.home_khatm),
                        value = state.khatmCount.toString(),
                        modifier = Modifier.weight(1f),
                        accent = MaterialTheme.colorScheme.tertiary
                    )
                    IconButton(onClick = { showKhatm = true }) {
                        Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.home_khatm_edit))
                    }
                }
            }
        }

        if (state.attention.isNotEmpty()) {
            item(key = "attention") {
                AttentionCard(state = state, onOpenPage = onOpenPage)
            }
        }

        item(key = "open_quran") {
            OutlinedButton(
                onClick = { openQuranApp(context, notFoundText) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(AppIcons.Book, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.home_open_quran))
            }
        }
    }

    if (showManual) {
        NumberInputDialog(
            title = stringResource(R.string.manual_time_title),
            label = stringResource(R.string.manual_time_label),
            initial = null,
            range = 1..600,
            onConfirm = {
                vm.addManualMinutes(it)
                showManual = false
            },
            onDismiss = { showManual = false }
        )
    }
    if (showKhatm) {
        NumberInputDialog(
            title = stringResource(R.string.home_khatm_edit),
            label = stringResource(R.string.home_khatm),
            initial = state.khatmCount,
            range = 0..10_000,
            onConfirm = {
                vm.setKhatmCount(it)
                showKhatm = false
            },
            onDismiss = { showKhatm = false }
        )
    }
}

@Composable
private fun GoalCard(state: HomeUiState, onStart: () -> Unit, onAddManual: () -> Unit) {
    val minutes = DurationFormat.minutes(state.todayMillis)
    val goal = state.goalMinutes.coerceAtLeast(1)
    val progress = state.todayMillis.toFloat() / (goal * 60_000L).toFloat()
    val percent = (progress * 100f).toInt()
    SectionCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(
                progress = progress,
                size = 136.dp,
                stroke = 12.dp,
                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = minutes.toString(),
                        style = MaterialTheme.typography.displaySmall.merge(NumberTextStyle),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = stringResource(R.string.goal_of_minutes, goal),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_goal_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (progress >= 1f) {
                        stringResource(R.string.home_goal_done)
                    } else {
                        stringResource(R.string.home_goal_percent, percent)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        AppIcons.Flame,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.streak_days, state.streak.current),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                Text(
                    text = stringResource(R.string.streak_best, state.streak.longest),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onStart, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.home_start_practice))
            }
            FilledTonalButton(onClick = onAddManual) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.home_add_time))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AttentionCard(state: HomeUiState, onOpenPage: (Int) -> Unit) {
    SectionCard {
        SectionTitle(stringResource(R.string.home_attention_title))
        Text(
            text = stringResource(R.string.home_attention_hint, state.target),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            state.attention.forEach { page ->
                AssistChip(
                    onClick = { onOpenPage(page.pageNumber) },
                    label = {
                        Text(stringResource(R.string.home_attention_chip, page.pageNumber, page.readCount, state.target))
                    }
                )
            }
        }
    }
}

private fun openQuranApp(context: Context, notFoundText: String) {
    val launch = context.packageManager.getLaunchIntentForPackage(QURAN_APP_PACKAGE)
    if (launch != null) {
        context.startActivity(launch)
        return
    }
    Toast.makeText(context, notFoundText, Toast.LENGTH_SHORT).show()
    val targets = listOf(
        "market://details?id=$QURAN_APP_PACKAGE",
        "https://play.google.com/store/apps/details?id=$QURAN_APP_PACKAGE"
    )
    for (target in targets) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return
        } catch (e: ActivityNotFoundException) {
            // keyingi variantni sinab ko'ramiz
        }
    }
}
