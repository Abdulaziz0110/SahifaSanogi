package uz.abdulaziz.quronsanoq.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.engine.DurationFormat
import uz.abdulaziz.quronsanoq.engine.SpeedLevel
import uz.abdulaziz.quronsanoq.ui.components.SectionCard
import uz.abdulaziz.quronsanoq.ui.components.SectionTitle
import uz.abdulaziz.quronsanoq.ui.components.StatTile
import uz.abdulaziz.quronsanoq.ui.components.appViewModel
import uz.abdulaziz.quronsanoq.ui.theme.NumberTextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(contentPadding: PaddingValues, onOpenPage: (Int) -> Unit) {
    val vm = appViewModel { StatsViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier.padding(bottom = contentPadding.calculateBottomPadding()),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { TopAppBar(title = { Text(stringResource(R.string.tab_stats)) }) }
    ) { inner ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "level") { LevelCard(state) }
            item(key = "week") { WeekCard(state) }
            item(key = "trend") { TrendCard(state) }
            item(key = "heat") { HeatmapCard(state) }
            item(key = "totals") { TotalsCard(state) }
            item(key = "juz") { JuzCard(state) }
            if (state.slowest.isNotEmpty()) {
                item(key = "pages") { PageSpeedCard(state, onOpenPage) }
            }
        }
    }
}

@Composable
private fun levelName(level: SpeedLevel): String = stringResource(
    when (level) {
        SpeedLevel.BEGINNER -> R.string.level_beginner
        SpeedLevel.DEVELOPING -> R.string.level_developing
        SpeedLevel.CONFIDENT -> R.string.level_confident
        SpeedLevel.FLUENT -> R.string.level_fluent
        SpeedLevel.MASTER -> R.string.level_master
    }
)

@Composable
private fun LevelCard(state: StatsUiState) {
    SectionCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
        Text(
            text = stringResource(R.string.stats_level_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        val level = state.level
        if (level == null) {
            Text(
                text = stringResource(R.string.stats_level_unknown),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = stringResource(R.string.stats_level_need, state.monthSamples, 5),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            return@SectionCard
        }
        Text(
            text = levelName(level),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Spacer(Modifier.height(10.dp))
        Row {
            StatTile(
                label = stringResource(R.string.stats_avg_month),
                value = state.monthAvgMillis?.let { DurationFormat.clock(it) } ?: stringResource(R.string.dash),
                modifier = Modifier.weight(1f)
            )
            val change = state.changePercent
            StatTile(
                label = stringResource(R.string.stats_change),
                value = when {
                    change == null -> stringResource(R.string.dash)
                    change <= 0 -> stringResource(R.string.percent_faster, -change)
                    else -> stringResource(R.string.percent_slower, change)
                },
                modifier = Modifier.weight(1f),
                accent = MaterialTheme.colorScheme.tertiary
            )
        }
        val next = level.nextThresholdSeconds
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (next == null) {
                stringResource(R.string.stats_level_top)
            } else {
                stringResource(R.string.stats_level_next, DurationFormat.clock(next * 1000L))
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
        Text(
            text = stringResource(R.string.summary_tajweed_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
        )
    }
}

@Composable
private fun WeekCard(state: StatsUiState) {
    val weekdays = stringArrayResource(R.array.weekday_short)
    val barColor = MaterialTheme.colorScheme.primary
    val doneColor = MaterialTheme.colorScheme.tertiary
    val goalColor = MaterialTheme.colorScheme.outline
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    SectionCard {
        SectionTitle(stringResource(R.string.stats_week_title))
        Text(
            text = stringResource(R.string.stats_week_hint, state.goalMinutes),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        val maxMinutes = maxOf(state.goalMinutes.toLong(), state.week.maxOfOrNull { it.minutes } ?: 0L, 1L)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            val n = state.week.size.coerceAtLeast(1)
            val slot = size.width / n
            val barWidth = slot * 0.56f
            state.week.forEachIndexed { i, bar ->
                val left = i * slot + (slot - barWidth) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(left, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(barWidth / 3f)
                )
                val h = size.height * (bar.minutes.toFloat() / maxMinutes.toFloat())
                if (h > 0f) {
                    drawRoundRect(
                        color = if (bar.minutes >= state.goalMinutes) doneColor else barColor,
                        topLeft = Offset(left, size.height - h),
                        size = Size(barWidth, h),
                        cornerRadius = CornerRadius(barWidth / 3f)
                    )
                }
            }
            val goalY = size.height * (1f - state.goalMinutes.toFloat() / maxMinutes.toFloat())
            drawLine(
                color = goalColor,
                start = Offset(0f, goalY),
                end = Offset(size.width, goalY),
                strokeWidth = 2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
            )
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            state.week.forEach { bar ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = bar.minutes.toString(),
                        style = MaterialTheme.typography.labelMedium.merge(NumberTextStyle)
                    )
                    Text(
                        text = weekdays[bar.day.dayOfWeek.value - 1],
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendCard(state: StatsUiState) {
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val pointColor = MaterialTheme.colorScheme.tertiary
    SectionCard {
        SectionTitle(stringResource(R.string.stats_trend_title))
        Text(
            text = stringResource(R.string.stats_trend_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        val points = state.trend
        if (points.size < 2) {
            Text(
                text = stringResource(R.string.stats_trend_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@SectionCard
        }
        val minV = points.minOf { it.averageMillis }
        val maxV = points.maxOf { it.averageMillis }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val pad = 8.dp.toPx()
            val w = size.width - pad * 2
            val h = size.height - pad * 2
            for (k in 0..3) {
                val y = pad + h * k / 3f
                drawLine(gridColor, Offset(pad, y), Offset(pad + w, y), strokeWidth = 1.dp.toPx())
            }
            val span = (maxV - minV).coerceAtLeast(1L).toFloat()
            val path = Path()
            val coords = points.mapIndexed { i, p ->
                val x = pad + w * i / (points.size - 1).toFloat()
                val y = pad + h * (1f - (p.averageMillis - minV).toFloat() / span)
                Offset(x, y)
            }
            coords.forEachIndexed { i, o -> if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y) }
            drawPath(path, lineColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            coords.forEach { drawCircle(pointColor, radius = 4.dp.toPx(), center = it) }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.stats_trend_range, DurationFormat.clock(minV), DurationFormat.clock(maxV)),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HeatmapCard(state: StatsUiState) {
    val empty = MaterialTheme.colorScheme.surfaceContainerHighest
    val full = MaterialTheme.colorScheme.primary
    SectionCard {
        SectionTitle(stringResource(R.string.stats_heat_title))
        Text(
            text = stringResource(R.string.stats_heat_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(12f / 7f)
        ) {
            val cols = 12
            val rows = 7
            val gap = 3.dp.toPx()
            val cell = minOf((size.width - gap * (cols - 1)) / cols, (size.height - gap * (rows - 1)) / rows)
            state.heatmap.forEachIndexed { i, c ->
                if (c.inFuture) return@forEachIndexed
                val col = i / rows
                val row = i % rows
                val color = if (c.fraction <= 0f) empty else lerp(empty, full, 0.25f + 0.75f * c.fraction)
                drawRoundRect(
                    color = color,
                    topLeft = Offset(col * (cell + gap), row * (cell + gap)),
                    size = Size(cell, cell),
                    cornerRadius = CornerRadius(cell / 4f)
                )
            }
        }
    }
}

@Composable
private fun TotalsCard(state: StatsUiState) {
    SectionCard {
        Row {
            StatTile(
                label = stringResource(R.string.stats_streak_now),
                value = state.streak.current.toString(),
                modifier = Modifier.weight(1f),
                accent = MaterialTheme.colorScheme.tertiary
            )
            StatTile(
                label = stringResource(R.string.stats_streak_best),
                value = state.streak.longest.toString(),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(14.dp))
        Row {
            StatTile(
                label = stringResource(R.string.stats_total_time),
                value = stringResource(
                    R.string.hours_minutes,
                    state.totalMillis / 3_600_000L,
                    (state.totalMillis / 60_000L) % 60L
                ),
                modifier = Modifier.weight(1f)
            )
            StatTile(
                label = stringResource(R.string.stats_total_readings),
                value = state.totalReadings.toString(),
                modifier = Modifier.weight(1f),
                accent = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@Composable
private fun JuzCard(state: StatsUiState) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val done = MaterialTheme.colorScheme.primary
    SectionCard {
        SectionTitle(stringResource(R.string.stats_juz_title))
        Spacer(Modifier.height(10.dp))
        state.juz.chunked(6).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { j ->
                    val bg = lerp(track, done, j.fraction)
                    val fg = if (j.fraction > 0.55f) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(bg),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(j.juz.toString(), style = MaterialTheme.typography.titleSmall, color = fg)
                            Text(
                                text = stringResource(R.string.percent_value, (j.fraction * 100f).toInt()),
                                style = MaterialTheme.typography.labelSmall,
                                color = fg,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun PageSpeedCard(state: StatsUiState, onOpenPage: (Int) -> Unit) {
    SectionCard {
        SectionTitle(stringResource(R.string.stats_slowest_title))
        Text(
            text = stringResource(R.string.stats_slowest_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        state.slowest.forEach { PageSpeedRow(it, onOpenPage) }
        Spacer(Modifier.height(12.dp))
        SectionTitle(stringResource(R.string.stats_fastest_title))
        Spacer(Modifier.height(6.dp))
        state.fastest.forEach { PageSpeedRow(it, onOpenPage) }
    }
}

@Composable
private fun PageSpeedRow(item: PageSpeed, onOpenPage: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onOpenPage(item.page) }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.detail_title, item.page),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = DurationFormat.clock(item.averageMillis),
            style = MaterialTheme.typography.titleMedium.merge(NumberTextStyle),
            color = MaterialTheme.colorScheme.primary
        )
    }
}
