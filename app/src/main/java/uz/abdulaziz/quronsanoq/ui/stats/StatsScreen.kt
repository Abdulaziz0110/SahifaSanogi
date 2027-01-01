package uz.abdulaziz.quronsanoq.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.engine.DurationFormat
import uz.abdulaziz.quronsanoq.engine.SpeedLevel
import uz.abdulaziz.quronsanoq.ui.components.appViewModel
import uz.abdulaziz.quronsanoq.ui.kit.NumberTile
import uz.abdulaziz.quronsanoq.ui.kit.PaperTopBar
import uz.abdulaziz.quronsanoq.ui.kit.SCard
import uz.abdulaziz.quronsanoq.ui.kit.SDivider
import uz.abdulaziz.quronsanoq.ui.kit.SRow
import uz.abdulaziz.quronsanoq.ui.kit.SecondaryButton
import uz.abdulaziz.quronsanoq.ui.kit.SectionTitle
import uz.abdulaziz.quronsanoq.ui.kit.minutesText
import uz.abdulaziz.quronsanoq.ui.theme.Sahifa

@Composable
fun StatsScreen(onBack: () -> Unit, openSanoq: (Int) -> Unit) {
    val vm = appViewModel { StatsViewModel(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    val c = Sahifa.colors
    Column(Modifier.fillMaxSize()) {
        PaperTopBar(stringResource(R.string.stats_title), onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
            SCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Row {
                    NumberTile(minutesText(s.totalMillis / 60_000L), stringResource(R.string.stats_total_time), Modifier.weight(1f))
                    NumberTile(s.totalReadings.toString(), stringResource(R.string.stats_total_readings), Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
                Row {
                    NumberTile(stringResource(R.string.days_n, s.streak.current), stringResource(R.string.stats_streak), Modifier.weight(1f), color = c.gold)
                    NumberTile(stringResource(R.string.days_n, s.streak.longest), stringResource(R.string.stats_longest), Modifier.weight(1f))
                }
            }

            SectionTitle(stringResource(R.string.stats_speed))
            SCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                val level = s.level
                Text(
                    if (level != null) stringArrayResource(R.array.speed_levels)[level.ordinal] else stringResource(R.string.stats_level_unknown),
                    style = Sahifa.type.heading, color = c.ink
                )
                Text(
                    if (s.monthAvgMillis != null) stringResource(R.string.stats_avg_page, DurationFormat.clock(s.monthAvgMillis ?: 0L), s.monthSamples)
                    else stringResource(R.string.stats_need_samples, s.monthSamples),
                    style = Sahifa.type.label, color = c.inkSoft
                )
                val change = s.changePercent
                if (change != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (change <= 0) stringResource(R.string.stats_faster, -change) else stringResource(R.string.stats_slower, change),
                        style = Sahifa.type.bodyStrong, color = if (change <= 0) c.done else c.weak
                    )
                }
                if (level != null && level != SpeedLevel.MASTER) {
                    val next = level.nextThresholdSeconds
                    if (next != null) Text(stringResource(R.string.stats_next_level, next), style = Sahifa.type.small, color = c.inkSoft)
                }
            }

            SectionTitle(stringResource(R.string.stats_week))
            SCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                val days = stringArrayResource(R.array.weekdays_short)
                val max = (s.week.maxOfOrNull { it.minutes } ?: 0L).coerceAtLeast(s.goalMinutes.toLong()).coerceAtLeast(1L)
                val goal = s.goalMinutes.toFloat() / max
                val bar = c.accent
                val track = c.cardAlt
                val goalColor = c.gold
                Canvas(Modifier.fillMaxWidth().height(140.dp)) {
                    val n = s.week.size.coerceAtLeast(1)
                    val slot = size.width / n
                    val bw = slot * 0.5f
                    for ((i, d) in s.week.withIndex()) {
                        val x = slot * i + (slot - bw) / 2
                        drawRoundRect(track, Offset(x, 0f), Size(bw, size.height), CornerRadius(bw / 2))
                        val h = size.height * (d.minutes.toFloat() / max)
                        if (h > 0f) drawRoundRect(bar, Offset(x, size.height - h), Size(bw, h), CornerRadius(bw / 2))
                    }
                    val gy = size.height * (1f - goal)
                    drawLine(goalColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)))
                }
                Row(Modifier.fillMaxWidth()) {
                    for (d in s.week) {
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(d.minutes.toString(), style = Sahifa.type.small, color = c.ink, textAlign = TextAlign.Center)
                            Text(days[d.day.dayOfWeek.value - 1], style = Sahifa.type.small, color = c.inkSoft, textAlign = TextAlign.Center)
                        }
                    }
                }
                Text(stringResource(R.string.stats_goal_line, s.goalMinutes), style = Sahifa.type.small, color = c.gold, modifier = Modifier.padding(top = 6.dp))
            }

            SectionTitle(stringResource(R.string.stats_heatmap))
            SCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                val empty = c.cardAlt
                val full = c.accent
                Canvas(Modifier.fillMaxWidth().height(120.dp)) {
                    val cols = 12
                    val rows = 7
                    val gap = 3.dp.toPx()
                    val cell = minOf((size.width - gap * (cols - 1)) / cols, (size.height - gap * (rows - 1)) / rows)
                    for ((i, h) in s.heatmap.withIndex()) {
                        val col = i / 7
                        val row = i % 7
                        if (h.inFuture) continue
                        val color = if (h.fraction <= 0f) empty else full.copy(alpha = 0.25f + 0.75f * h.fraction)
                        drawRoundRect(color, Offset(col * (cell + gap), row * (cell + gap)), Size(cell, cell), CornerRadius(3.dp.toPx()))
                    }
                }
                Text(stringResource(R.string.stats_heatmap_legend), style = Sahifa.type.small, color = c.inkSoft, modifier = Modifier.padding(top = 6.dp))
            }

            if (s.slowest.isNotEmpty()) {
                SectionTitle(stringResource(R.string.stats_slowest))
                SCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), padding = 0.dp) {
                    for ((i, p) in s.slowest.withIndex()) {
                        if (i > 0) SDivider(inset = 18.dp)
                        SRow(
                            title = stringResource(R.string.page_n, p.page),
                            trailing = { Text(DurationFormat.clock(p.averageMillis), style = Sahifa.type.bodyStrong, color = c.weak) },
                            onClick = { openSanoq(p.page) },
                            minHeight = 54.dp
                        )
                    }
                }
            }
            if (s.fastest.isNotEmpty()) {
                SectionTitle(stringResource(R.string.stats_fastest))
                SCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), padding = 0.dp) {
                    for ((i, p) in s.fastest.withIndex()) {
                        if (i > 0) SDivider(inset = 18.dp)
                        SRow(
                            title = stringResource(R.string.page_n, p.page),
                            trailing = { Text(DurationFormat.clock(p.averageMillis), style = Sahifa.type.bodyStrong, color = c.done) },
                            onClick = { openSanoq(p.page) },
                            minHeight = 54.dp
                        )
                    }
                }
            }

            SectionTitle(stringResource(R.string.stats_juz))
            SCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                val done = c.done
                val track = c.cardAlt
                Canvas(Modifier.fillMaxWidth().height(80.dp)) {
                    val n = 30
                    val gap = 3.dp.toPx()
                    val w = (size.width - gap * (n - 1)) / n
                    for ((i, j) in s.juz.withIndex()) {
                        val x = i * (w + gap)
                        drawRoundRect(track, Offset(x, 0f), Size(w, size.height), CornerRadius(w / 2))
                        val h = size.height * j.fraction
                        if (h > 0f) drawRoundRect(done, Offset(x, size.height - h), Size(w, h), CornerRadius(w / 2))
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("1", style = Sahifa.type.small, color = c.inkSoft)
                    Text(stringResource(R.string.stats_juz_sub), style = Sahifa.type.small, color = c.inkSoft)
                    Text("30", style = Sahifa.type.small, color = c.inkSoft)
                }
            }
            SecondaryButton(
                stringResource(R.string.sanoq_title), { openSanoq(0) },
                Modifier.fillMaxWidth().padding(16.dp), icon = R.drawable.ic_grid
            )
            Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars).width(1.dp))
        }
    }
}
