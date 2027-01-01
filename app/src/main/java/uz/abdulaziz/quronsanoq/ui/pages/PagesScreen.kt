package uz.abdulaziz.quronsanoq.ui.pages

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.data.PageEntity
import uz.abdulaziz.quronsanoq.engine.DurationFormat
import uz.abdulaziz.quronsanoq.engine.SpeedStats
import uz.abdulaziz.quronsanoq.ui.components.appViewModel
import uz.abdulaziz.quronsanoq.ui.kit.IconAction
import uz.abdulaziz.quronsanoq.ui.kit.LinearMeter
import uz.abdulaziz.quronsanoq.ui.kit.PaperTopBar
import uz.abdulaziz.quronsanoq.ui.kit.PrimaryButton
import uz.abdulaziz.quronsanoq.ui.kit.SChip
import uz.abdulaziz.quronsanoq.ui.kit.SahifaSheet
import uz.abdulaziz.quronsanoq.ui.kit.SearchField
import uz.abdulaziz.quronsanoq.ui.kit.SecondaryButton
import uz.abdulaziz.quronsanoq.ui.kit.Stepper
import uz.abdulaziz.quronsanoq.ui.kit.TextAction
import uz.abdulaziz.quronsanoq.ui.theme.Sahifa
import uz.abdulaziz.quronsanoq.ui.theme.SerifFont

/** Betlar sanog'i: har bet necha marta o'qilgani (maqsad — sozlamalardagi son). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PagesScreen(focusPage: Int?, onBack: () -> Unit, openReader: (Int) -> Unit) {
    val vm = appViewModel { PagesViewModel(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    val c = Sahifa.colors
    var detail by rememberSaveable { mutableIntStateOf(focusPage ?: 0) }
    var setValueOpen by rememberSaveable { mutableStateOf(false) }
    val grid = rememberLazyGridState()
    LaunchedEffect(focusPage, s.pages.size) {
        if (focusPage != null && s.pages.isNotEmpty()) grid.scrollToItem((focusPage - 1).coerceIn(0, s.pages.size - 1))
    }
    val done = s.pages.count { it.readCount >= s.target }

    Column(Modifier.fillMaxSize().imePadding()) {
        PaperTopBar(
            title = if (s.selectionMode) stringResource(R.string.selected_n, s.selected.size) else stringResource(R.string.sanoq_title),
            subtitle = if (s.selectionMode) null else stringResource(R.string.sanoq_sub, done, s.target),
            onBack = if (s.selectionMode) vm::clearSelection else onBack,
            actions = {
                if (s.selectionMode) IconAction(R.drawable.ic_list_checks, stringResource(R.string.select_all), vm::selectAllVisible)
            }
        )
        SearchField(s.query, vm::setQuery, stringResource(R.string.sanoq_find), Modifier.padding(horizontal = 16.dp))
        LazyRow(
            Modifier.fillMaxWidth().padding(vertical = 10.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { SChip(stringResource(R.string.all), s.juzFilter == 0, { vm.setJuzFilter(0) }) }
            items((1..30).toList()) { j -> SChip(stringResource(R.string.juz_n, j), s.juzFilter == j, { vm.setJuzFilter(j) }) }
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(64.dp),
            state = grid,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(s.pages, key = { it.pageNumber }) { p ->
                PageCell(p, s.target, p.pageNumber in s.selected, onClick = {
                    if (s.selectionMode) vm.toggleSelect(p.pageNumber) else detail = p.pageNumber
                }, onLongClick = { vm.toggleSelect(p.pageNumber) })
            }
        }
        if (s.selectionMode) {
            Row(
                Modifier.fillMaxWidth().background(c.card).windowInsetsPadding(WindowInsets.navigationBars).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrimaryButton(stringResource(R.string.sanoq_plus_one), vm::incrementSelected, Modifier.weight(1f), icon = R.drawable.ic_plus)
                SecondaryButton(stringResource(R.string.sanoq_set_value), { setValueOpen = true }, Modifier.weight(1f))
            }
        }
    }

    if (detail > 0) {
        val page = s.pages.firstOrNull { it.pageNumber == detail }
        if (page != null) PageSheet(page, s.target, vm, onDismiss = { detail = 0 }, openReader = { detail = 0; openReader(it) })
    }
    if (setValueOpen) {
        var v by rememberSaveable { mutableIntStateOf(s.target) }
        SahifaSheet(onDismiss = { setValueOpen = false }) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(stringResource(R.string.sanoq_set_value), style = Sahifa.type.heading, color = c.ink)
                Spacer(Modifier.height(12.dp))
                Stepper(v, { v = it }, 0..999, Modifier.align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(12.dp))
                PrimaryButton(stringResource(R.string.action_save), {
                    vm.setSelectedValue(v)
                    setValueOpen = false
                }, Modifier.fillMaxWidth())
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PageCell(p: PageEntity, target: Int, selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val c = Sahifa.colors
    val frac = (p.readCount.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f)
    val full = p.readCount >= target
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .heightIn(min = 64.dp)
            .clip(shape)
            .background(if (full) c.doneTint else c.card)
            .border(if (selected) 2.5.dp else 1.dp, if (selected) c.ribbon else c.line, shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(p.pageNumber.toString(), style = Sahifa.type.label.copy(fontFamily = SerifFont, fontWeight = FontWeight.Bold), color = c.ink)
        Text(p.readCount.toString(), style = Sahifa.type.small.copy(fontSize = 14.sp), color = if (full) c.done else c.inkSoft)
        Spacer(Modifier.height(4.dp))
        LinearMeter(frac, color = if (full) c.done else c.accent, height = 4.dp)
    }
}

@Composable
private fun PageSheet(p: PageEntity, target: Int, vm: PagesViewModel, onDismiss: () -> Unit, openReader: (Int) -> Unit) {
    val c = Sahifa.colors
    val readings by remember(p.pageNumber) { vm.readingsFor(p.pageNumber) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val summary = SpeedStats.summarize(readings.map { it.durationMillis })
    SahifaSheet(onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text(stringResource(R.string.page_n, p.pageNumber), style = Sahifa.type.heading, color = c.ink)
            Text(stringResource(R.string.juz_n, p.juz), style = Sahifa.type.label, color = c.inkSoft)
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.sanoq_count), style = Sahifa.type.bodyStrong, color = c.ink)
                    Text(stringResource(R.string.sanoq_target, target), style = Sahifa.type.small, color = c.inkSoft)
                }
                Stepper(p.readCount, { vm.setCount(p.pageNumber, it) }, 0..999)
            }
            if (summary != null) {
                Spacer(Modifier.height(14.dp))
                Text(
                    stringResource(R.string.sanoq_speed, DurationFormat.clock(summary.averageMillis), DurationFormat.clock(summary.bestMillis), summary.count),
                    style = Sahifa.type.label, color = c.inkSoft
                )
            }
            Spacer(Modifier.height(16.dp))
            PrimaryButton(stringResource(R.string.action_open_in_mushaf), { openReader(p.pageNumber) }, Modifier.fillMaxWidth(), icon = R.drawable.ic_book_bookmark)
            Spacer(Modifier.width(1.dp))
            TextAction(stringResource(R.string.action_close), onDismiss, Modifier.align(Alignment.CenterHorizontally), color = c.inkSoft)
        }
    }
}
