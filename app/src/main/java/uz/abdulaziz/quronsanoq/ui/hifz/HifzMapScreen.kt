package uz.abdulaziz.quronsanoq.ui.hifz

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.abdulaziz.quronsanoq.AppContainer
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.engine.HifzPage
import uz.abdulaziz.quronsanoq.engine.HifzPlanner
import uz.abdulaziz.quronsanoq.engine.HifzStatus
import uz.abdulaziz.quronsanoq.engine.QuranLayout
import uz.abdulaziz.quronsanoq.ui.components.appViewModel
import uz.abdulaziz.quronsanoq.ui.kit.IconAction
import uz.abdulaziz.quronsanoq.ui.kit.PaperTopBar
import uz.abdulaziz.quronsanoq.ui.kit.PrimaryButton
import uz.abdulaziz.quronsanoq.ui.kit.SIcon
import uz.abdulaziz.quronsanoq.ui.kit.SahifaSheet
import uz.abdulaziz.quronsanoq.ui.kit.SecondaryButton
import uz.abdulaziz.quronsanoq.ui.kit.Segmented
import uz.abdulaziz.quronsanoq.ui.kit.StatusTag
import uz.abdulaziz.quronsanoq.ui.kit.SSwitchRow
import uz.abdulaziz.quronsanoq.ui.theme.Sahifa

class HifzMapViewModel(private val container: AppContainer) : ViewModel() {

    val pages: StateFlow<Map<Int, HifzPage>> =
        container.hifz.pages.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    private val _selected = MutableStateFlow<Set<Int>>(emptySet())
    val selected: StateFlow<Set<Int>> = _selected.asStateFlow()

    fun toggle(page: Int) {
        _selected.value = if (page in _selected.value) _selected.value - page else _selected.value + page
    }

    fun selectJuz(juz: Int) {
        val r = QuranLayout.pageRangeOfJuz(juz).toSet()
        _selected.value = if (_selected.value.containsAll(r)) _selected.value - r else _selected.value + r
    }

    fun clear() {
        _selected.value = emptySet()
    }

    fun apply(status: HifzStatus) {
        val sel = _selected.value
        viewModelScope.launch {
            container.hifz.setStatus(sel, status)
            if (status != HifzStatus.NONE) {
                val s = container.settings.current
                if (!s.hifzStarted) container.settings.setHifz(s.hifzDailyNew, s.hifzDailyReview, s.hifzBackward)
            }
            _selected.value = emptySet()
        }
    }

    fun setStatus(page: Int, status: HifzStatus) {
        viewModelScope.launch { container.hifz.setStatus(listOf(page), status) }
    }

    fun setWeak(page: Int, weak: Boolean) {
        viewModelScope.launch { container.hifz.setWeak(page, weak) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HifzMapScreen(onBack: () -> Unit, openReader: (Int) -> Unit) {
    val vm = appViewModel { HifzMapViewModel(it) }
    val pages by vm.pages.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val c = Sahifa.colors
    var sheetPage by rememberSaveable { mutableIntStateOf(0) }
    val selecting = selected.isNotEmpty()
    val progress = HifzPlanner.progress(pages.values)
    val gridState = rememberLazyGridState()
    var scrolled by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(pages) {
        // Ochilganda yodlash boshlangan juzga o'tamiz (30-juzdan boshlaganlar pastga tushib yurmasin)
        if (scrolled || pages.isEmpty()) return@LaunchedEffect
        scrolled = true
        val first = pages.values.filter { it.status != HifzStatus.NONE }.minOfOrNull { it.page } ?: return@LaunchedEffect
        val juz = QuranLayout.juzForPage(first)
        var index = 0
        for (k in 1 until juz) index += 1 + QuranLayout.pageRangeOfJuz(k).count()
        gridState.scrollToItem(index)
    }

    Column(Modifier.fillMaxSize()) {
        PaperTopBar(
            title = if (selecting) stringResource(R.string.selected_n, selected.size) else stringResource(R.string.hifz_map),
            subtitle = if (selecting) null else stringResource(R.string.hifz_map_sub, progress.memorized, progress.learning),
            onBack = if (selecting) vm::clear else onBack
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            StatusTag(HifzStatus.MEMORIZED, false)
            StatusTag(HifzStatus.LEARNING, false)
            StatusTag(HifzStatus.MEMORIZED, true)
        }
        if (progress.memorized + progress.learning == 0) {
            // Faqat birinchi marta: qanday belgilashni bir qatorda aytamiz
            Text(
                stringResource(R.string.hifz_map_hint), style = Sahifa.type.small, color = c.inkSoft,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
            )
        }
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(52.dp),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (j in 1..QuranLayout.JUZ_COUNT) {
                val range = QuranLayout.pageRangeOfJuz(j)
                item(key = "h$j", span = { GridItemSpan(maxLineSpan) }) {
                    val done = range.count { pages[it]?.status == HifzStatus.MEMORIZED }
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { vm.selectJuz(j) }.padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.juz_n, j), style = Sahifa.type.name, color = c.ink, modifier = Modifier.weight(1f))
                        Text(stringResource(R.string.juz_memorized, done, range.count()), style = Sahifa.type.small, color = if (done == range.count()) c.done else c.inkSoft)
                    }
                }
                items(range.toList(), key = { it }) { p ->
                    Cell(p, pages[p], p in selected, onClick = {
                        if (selecting) vm.toggle(p) else sheetPage = p
                    }, onLongClick = { vm.toggle(p) })
                }
            }
        }
        if (selecting) {
            Column(
                Modifier.fillMaxWidth().background(c.card).windowInsetsPadding(WindowInsets.navigationBars).padding(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(stringResource(R.string.hifz_status_memorized), { vm.apply(HifzStatus.MEMORIZED) }, Modifier.weight(1f), icon = R.drawable.ic_check)
                    SecondaryButton(stringResource(R.string.hifz_status_learning), { vm.apply(HifzStatus.LEARNING) }, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IconAction(R.drawable.ic_close, stringResource(R.string.action_cancel), vm::clear, tint = c.inkSoft)
                    SecondaryButton(stringResource(R.string.hifz_clear_status), { vm.apply(HifzStatus.NONE) }, color = c.error)
                }
            }
        }
    }

    if (sheetPage > 0) {
        val p = sheetPage
        val hp = pages[p]
        SahifaSheet(onDismiss = { sheetPage = 0 }) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(stringResource(R.string.hifz_page_title, p), style = Sahifa.type.heading, color = c.ink)
                Spacer(Modifier.height(14.dp))
                val options = listOf(HifzStatus.NONE to R.string.hifz_status_none, HifzStatus.LEARNING to R.string.hifz_status_learning, HifzStatus.MEMORIZED to R.string.hifz_status_memorized)
                Segmented(options.map { stringResource(it.second) }, options.indexOfFirst { it.first == (hp?.status ?: HifzStatus.NONE) }, { vm.setStatus(p, options[it].first) })
                if (hp?.status == HifzStatus.MEMORIZED) {
                    Spacer(Modifier.height(6.dp))
                    SSwitchRow(stringResource(R.string.hifz_weak_toggle), hp.weak, { vm.setWeak(p, it) }, Modifier.padding(horizontal = 0.dp))
                    Text(stringResource(R.string.hifz_reviews_n, hp.reviews, hp.strength), style = Sahifa.type.small, color = c.inkSoft)
                }
                Spacer(Modifier.height(14.dp))
                PrimaryButton(stringResource(R.string.action_open_in_mushaf), { sheetPage = 0; openReader(p) }, Modifier.fillMaxWidth(), icon = R.drawable.ic_book_bookmark)
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Cell(page: Int, hp: HifzPage?, selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val c = Sahifa.colors
    val (bg, fg, icon) = when {
        hp?.status == HifzStatus.MEMORIZED && hp.weak -> Triple(c.weakTint, c.weak, R.drawable.ic_warning)
        hp?.status == HifzStatus.MEMORIZED -> Triple(c.doneTint, c.done, R.drawable.ic_check)
        hp?.status == HifzStatus.LEARNING -> Triple(c.learningTint, c.learning, R.drawable.ic_hourglass)
        else -> Triple(c.card, c.inkSoft, 0)
    }
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(bg)
            .border(if (selected) 2.5.dp else 1.dp, if (selected) c.ribbon else c.line, shape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center
    ) {
        Text(page.toString(), style = Sahifa.type.small.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp), color = if (hp == null) c.inkSoft else fg)
        if (icon != 0) SIcon(icon, Modifier.align(Alignment.TopEnd).padding(3.dp), tint = fg, size = 12.dp)
        if (selected) SIcon(R.drawable.ic_check_circle, Modifier.align(Alignment.BottomEnd).padding(3.dp), tint = c.ribbon, size = 14.dp)
    }
}
