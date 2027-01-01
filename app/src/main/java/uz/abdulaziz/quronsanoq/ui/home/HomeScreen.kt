package uz.abdulaziz.quronsanoq.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.Routes
import uz.abdulaziz.quronsanoq.data.DayMath
import uz.abdulaziz.quronsanoq.engine.DurationFormat
import uz.abdulaziz.quronsanoq.ui.components.appContainer
import uz.abdulaziz.quronsanoq.ui.components.appViewModel
import uz.abdulaziz.quronsanoq.ui.kit.CoverHeader
import uz.abdulaziz.quronsanoq.ui.kit.IconAction
import uz.abdulaziz.quronsanoq.ui.kit.PrimaryButton
import uz.abdulaziz.quronsanoq.ui.kit.Ribbon
import uz.abdulaziz.quronsanoq.ui.kit.RingMeter
import uz.abdulaziz.quronsanoq.ui.kit.SCard
import uz.abdulaziz.quronsanoq.ui.kit.SChip
import uz.abdulaziz.quronsanoq.ui.kit.SIcon
import uz.abdulaziz.quronsanoq.ui.kit.SRow
import uz.abdulaziz.quronsanoq.ui.kit.SahifaDialog
import uz.abdulaziz.quronsanoq.ui.kit.SectionTitle
import uz.abdulaziz.quronsanoq.ui.kit.hijriDate
import uz.abdulaziz.quronsanoq.ui.kit.minutesText
import uz.abdulaziz.quronsanoq.ui.kit.uzDate
import uz.abdulaziz.quronsanoq.ui.theme.Sahifa
import uz.abdulaziz.quronsanoq.update.UpdateState

/** Tez ochiladigan joylar: (sarlavha, sura, oyat). */
val QUICK_OPEN = listOf(
    Triple(R.string.quick_yasin, 36, 1),
    Triple(R.string.quick_mulk, 67, 1),
    Triple(R.string.quick_kahf, 18, 1),
    Triple(R.string.quick_waqia, 56, 1),
    Triple(R.string.quick_rahman, 55, 1),
    Triple(R.string.quick_kursi, 2, 255),
    Triple(R.string.quick_baqara_end, 2, 285)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    contentPadding: PaddingValues,
    openReader: (page: Int, ayah: Int) -> Unit,
    openTab: (String) -> Unit,
    openDuaCategory: (String) -> Unit,
    openPractice: (Int) -> Unit,
    openSanoq: () -> Unit,
    openStats: () -> Unit,
    openSettings: () -> Unit
) {
    val vm = appViewModel { HomeViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val container = appContainer()
    val update by container.updater.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val c = Sahifa.colors
    var showTime by rememberSaveable { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = contentPadding.calculateBottomPadding() + 16.dp)
    ) {
        val today = DayMath.today()
        val hijri = hijriDate(today)
        CoverHeader(
            title = stringResource(R.string.home_greeting),
            subtitle = uzDate(today) + (hijri?.let { " · $it" } ?: ""),
            actions = {
                IconAction(R.drawable.ic_stats, stringResource(R.string.stats_title), openStats, tint = c.onCover)
                IconAction(R.drawable.ic_settings, stringResource(R.string.settings_title), openSettings, tint = c.onCover)
            },
            bottom = { GoalBlock(state, onAddTime = { showTime = true }) }
        )

        if (update is UpdateState.Ready || update is UpdateState.NeedsPermission) {
            UpdateBanner(onUpdate = { container.updater.install(userInitiated = true) })
        }

        // Davom etish: qizil lenta bilan
        SCard(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp), padding = 0.dp) {
            Box(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    val info = state.continueInfo
                    Text(
                        stringResource(if (info != null || state.loading) R.string.home_last_read else R.string.quran_title),
                        style = Sahifa.type.label, color = c.inkSoft
                    )
                    Spacer(Modifier.height(4.dp))
                    if (state.loading) {
                        Spacer(Modifier.height(52.dp))
                    } else if (info != null) {
                        Text(
                            stringResource(R.string.home_continue_surah, info.surahName),
                            style = Sahifa.type.heading, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(end = 36.dp)
                        )
                        Text(stringResource(R.string.page_juz, info.page, info.juz), style = Sahifa.type.body, color = c.inkSoft)
                    } else {
                        Text(stringResource(R.string.home_start_reading), style = Sahifa.type.heading, color = c.ink, modifier = Modifier.padding(end = 36.dp))
                        Text(stringResource(R.string.home_start_reading_sub), style = Sahifa.type.body, color = c.inkSoft)
                    }
                    Spacer(Modifier.height(14.dp))
                    PrimaryButton(
                        text = stringResource(if (info != null) R.string.action_continue else R.string.action_open_mushaf),
                        icon = R.drawable.ic_book_bookmark,
                        onClick = { openReader(info?.page ?: 1, 0) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Ribbon(Modifier.align(Alignment.TopEnd).padding(end = 22.dp), width = 18.dp, height = 34.dp)
            }
        }

        // Bugungi hifz
        SCard(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), onClick = { openTab(Routes.HIFZ) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(c.learningTint), contentAlignment = Alignment.Center) {
                    SIcon(R.drawable.ic_hifz_on, tint = c.learning, size = 24.dp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.home_hifz_title), style = Sahifa.type.name, color = c.ink)
                    Text(
                        if (state.hifzStarted) stringResource(R.string.home_hifz_memorized, state.memorized) else stringResource(R.string.home_hifz_invite),
                        style = Sahifa.type.label, color = c.inkSoft
                    )
                }
                SIcon(R.drawable.ic_chevron, tint = c.inkSoft)
            }
            if (state.hifzStarted) {
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PlanCount(stringResource(R.string.hifz_new), state.hifzNew.size, c.learning, Modifier.weight(1f))
                    PlanCount(stringResource(R.string.hifz_recent), state.hifzRecent, c.accent, Modifier.weight(1f))
                    PlanCount(stringResource(R.string.hifz_review), state.hifzReview, c.gold, Modifier.weight(1f))
                }
            }
        }

        // Zikr (vaqtga qarab)
        val dhikrTitle = when (state.dhikr) {
            "tong" -> R.string.home_dhikr_morning
            "kech" -> R.string.home_dhikr_evening
            else -> R.string.home_dhikr_istigfor
        }
        val dhikrIcon = when (state.dhikr) {
            "tong" -> R.drawable.ic_sun_horizon
            "kech" -> R.drawable.ic_moon_stars
            else -> R.drawable.ic_sparkle
        }
        SCard(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), onClick = { openDuaCategory(state.dhikr) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).clip(CircleShape).background(c.goldTint), contentAlignment = Alignment.Center) {
                    SIcon(dhikrIcon, tint = c.gold, size = 24.dp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(stringResource(dhikrTitle), style = Sahifa.type.name, color = c.ink)
                    Text(stringResource(R.string.home_dhikr_sub), style = Sahifa.type.label, color = c.inkSoft)
                }
                SIcon(R.drawable.ic_chevron, tint = c.inkSoft)
            }
        }

        SectionTitle(stringResource(R.string.home_quick_open))
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for ((label, s, a) in QUICK_OPEN) {
                SChip(stringResource(label), selected = false, onClick = {
                    scope.launch {
                        val ayah = container.quranDb.ayah(s, a) ?: return@launch
                        openReader(ayah.page, ayah.id)
                    }
                })
            }
        }

        SectionTitle(stringResource(R.string.home_tools))
        SCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp), padding = 0.dp) {
            SRow(
                title = stringResource(R.string.practice_title),
                subtitle = stringResource(R.string.home_practice_sub, state.nextPracticePage),
                leading = { SIcon(R.drawable.ic_timer, tint = c.accent) },
                trailing = { SIcon(R.drawable.ic_chevron, tint = c.inkSoft) },
                onClick = { openPractice(state.nextPracticePage) }
            )
            uz.abdulaziz.quronsanoq.ui.kit.SDivider(inset = 56.dp)
            SRow(
                title = stringResource(R.string.sanoq_title),
                subtitle = stringResource(R.string.home_sanoq_sub, state.pagesDone, state.target),
                leading = { SIcon(R.drawable.ic_grid, tint = c.accent) },
                trailing = { SIcon(R.drawable.ic_chevron, tint = c.inkSoft) },
                onClick = openSanoq
            )
            uz.abdulaziz.quronsanoq.ui.kit.SDivider(inset = 56.dp)
            SRow(
                title = stringResource(R.string.home_add_time),
                subtitle = stringResource(R.string.home_add_time_sub),
                leading = { SIcon(R.drawable.ic_clock, tint = c.accent) },
                trailing = { SIcon(R.drawable.ic_plus, tint = c.inkSoft) },
                onClick = { showTime = true }
            )
        }

        if (state.backupDue) {
            SCard(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp), onClick = openSettings, color = c.goldTint, border = false) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SIcon(R.drawable.ic_backup, tint = c.gold)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(R.string.home_backup_due), style = Sahifa.type.label, color = c.ink, modifier = Modifier.weight(1f))
                    SIcon(R.drawable.ic_chevron, tint = c.gold)
                }
            }
        }
    }

    if (showTime) {
        AddTimeDialog(onDismiss = { showTime = false }, onAdd = {
            vm.addManualMinutes(it)
            showTime = false
        })
    }
}

@Composable
private fun GoalBlock(state: HomeUiState, onAddTime: () -> Unit) {
    val c = Sahifa.colors
    val minutes = DurationFormat.minutes(state.todayMillis)
    val fraction = if (state.goalMinutes > 0) minutes.toFloat() / state.goalMinutes else 0f
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        RingMeter(fraction, Modifier.size(112.dp), stroke = 11.dp) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(minutes.toString(), style = Sahifa.type.display.copy(fontSize = Sahifa.type.number.fontSize), color = c.onCover)
                Text(stringResource(R.string.home_of_goal, state.goalMinutes), style = Sahifa.type.small, color = c.onCoverSoft)
            }
        }
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (minutes >= state.goalMinutes) stringResource(R.string.home_goal_done) else stringResource(R.string.home_goal_left, minutesText((state.goalMinutes - minutes).coerceAtLeast(0))),
                style = Sahifa.type.name, color = c.onCover
            )
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SIcon(R.drawable.ic_flame, tint = c.goldBright, size = 20.dp)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.home_streak, state.streak.current), style = Sahifa.type.label, color = c.onCover)
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(c.coverDeep).clickable(onClick = onAddTime).padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SIcon(R.drawable.ic_plus, tint = c.goldBright, size = 18.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.home_add_time_short), style = Sahifa.type.label, color = c.onCover)
                }
            }
        }
    }
}

@Composable
private fun PlanCount(label: String, count: Int, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    val c = Sahifa.colors
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(c.cardAlt).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(count.toString(), style = Sahifa.type.number, color = color)
        Text(label, style = Sahifa.type.small, color = c.inkSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun UpdateBanner(onUpdate: () -> Unit) {
    val c = Sahifa.colors
    SCard(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp), color = c.accentTint, border = false) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SIcon(R.drawable.ic_update, tint = c.accent)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.update_ready_title), style = Sahifa.type.name, color = c.ink)
                Text(stringResource(R.string.update_ready_banner), style = Sahifa.type.small, color = c.inkSoft)
            }
        }
        Spacer(Modifier.height(12.dp))
        PrimaryButton(stringResource(R.string.action_update), onUpdate, Modifier.fillMaxWidth(), icon = R.drawable.ic_download)
    }
}

@Composable
fun AddTimeDialog(onDismiss: () -> Unit, onAdd: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf("15") }
    val c = Sahifa.colors
    val value = text.toIntOrNull()?.takeIf { it in 1..600 }
    SahifaDialog(
        title = stringResource(R.string.home_add_time),
        confirm = stringResource(R.string.action_add),
        onConfirm = { if (value != null) onAdd(value) },
        onDismiss = onDismiss,
        dismiss = stringResource(R.string.action_cancel)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (m in listOf(10, 15, 30, 60)) {
                SChip(stringResource(R.string.fmt_min, m), selected = text == m.toString(), onClick = { text = m.toString() })
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = text,
            onValueChange = { t -> text = t.filter { it.isDigit() }.take(3) },
            singleLine = true,
            label = { Text(stringResource(R.string.home_add_time_field)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = value == null,
            textStyle = Sahifa.type.body,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, focusedLabelColor = c.accent, cursorColor = c.accent)
        )
    }
}
