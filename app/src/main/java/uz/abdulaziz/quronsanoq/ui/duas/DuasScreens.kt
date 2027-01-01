package uz.abdulaziz.quronsanoq.ui.duas

import android.content.Intent
import android.view.HapticFeedbackConstants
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import uz.abdulaziz.quronsanoq.AppContainer
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.ui.mushaf.QuranText
import uz.abdulaziz.quronsanoq.engine.Dua
import uz.abdulaziz.quronsanoq.engine.DuaBook
import uz.abdulaziz.quronsanoq.ui.components.appContainer
import uz.abdulaziz.quronsanoq.ui.components.appViewModel
import uz.abdulaziz.quronsanoq.ui.home.QUICK_OPEN
import uz.abdulaziz.quronsanoq.ui.kit.CoverHeader
import uz.abdulaziz.quronsanoq.ui.kit.EmptyState
import uz.abdulaziz.quronsanoq.ui.kit.IconAction
import uz.abdulaziz.quronsanoq.ui.kit.PaperTopBar
import uz.abdulaziz.quronsanoq.ui.kit.Pill
import uz.abdulaziz.quronsanoq.ui.kit.SCard
import uz.abdulaziz.quronsanoq.ui.kit.SChip
import uz.abdulaziz.quronsanoq.ui.kit.SDivider
import uz.abdulaziz.quronsanoq.ui.kit.SIcon
import uz.abdulaziz.quronsanoq.ui.kit.SRow
import uz.abdulaziz.quronsanoq.ui.kit.SearchField
import uz.abdulaziz.quronsanoq.ui.kit.SectionTitle
import uz.abdulaziz.quronsanoq.ui.theme.DuaFont
import uz.abdulaziz.quronsanoq.ui.theme.QuranFont
import uz.abdulaziz.quronsanoq.ui.theme.Sahifa
import uz.abdulaziz.quronsanoq.ui.theme.SerifFont

data class DuasUi(val book: DuaBook = DuaBook(emptyList(), emptyList()), val favorites: List<String> = emptyList(), val loading: Boolean = true)

class DuasViewModel(private val container: AppContainer) : ViewModel() {
    private val book = MutableStateFlow<DuaBook?>(null)
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    init {
        viewModelScope.launch { book.value = container.duas.book() }
    }

    val ui: StateFlow<DuasUi> = combine(book, container.duas.favorites) { b, f ->
        DuasUi(b ?: DuaBook(emptyList(), emptyList()), f, b == null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DuasUi())

    fun setQuery(q: String) {
        _query.value = q.take(60)
    }

    fun toggleFavorite(id: String, fav: Boolean) {
        viewModelScope.launch { container.duas.setFavorite(id, fav) }
    }
}

/** Bo'lim ikonkasi (duas.json dagi nom). */
fun catIcon(name: String): Int = when (name) {
    "sun_horizon" -> R.drawable.ic_sun_horizon
    "moon_stars" -> R.drawable.ic_moon_stars
    "mosque" -> R.drawable.ic_mosque
    "list_checks" -> R.drawable.ic_list_checks
    "quran" -> R.drawable.ic_quran_on
    "book_bookmark" -> R.drawable.ic_book_bookmark
    "moon" -> R.drawable.ic_moon
    "home" -> R.drawable.ic_home
    "calendar" -> R.drawable.ic_calendar
    "forward" -> R.drawable.ic_forward
    "heart" -> R.drawable.ic_heart
    "sparkle" -> R.drawable.ic_sparkle
    "hourglass" -> R.drawable.ic_hourglass
    "sun" -> R.drawable.ic_sun
    else -> R.drawable.ic_dua
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DuasScreen(contentPadding: PaddingValues, openCategory: (String) -> Unit, openDua: (String) -> Unit, openReader: (page: Int, ayah: Int) -> Unit) {
    val vm = appViewModel { DuasViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val q by vm.query.collectAsStateWithLifecycle()
    val c = Sahifa.colors
    val container = appContainer()
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize()) {
        CoverHeader(
            title = stringResource(R.string.duas_title),
            subtitle = stringResource(R.string.duas_subtitle, ui.book.duas.size),
            bottom = { SearchField(q, vm::setQuery, stringResource(R.string.duas_search_hint), Modifier.padding(horizontal = 16.dp), onCover = true) }
        )
        if (q.isNotBlank()) {
            val results = ui.book.search(q)
            if (results.isEmpty()) {
                EmptyState(R.drawable.ic_search, stringResource(R.string.search_nothing))
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 12.dp)) {
                    itemsIndexed(results, key = { _, d -> d.id }) { _, d ->
                        DuaRow(d, ui.book, onClick = { openDua(d.id) })
                        SDivider(inset = 18.dp)
                    }
                }
            }
            return@Column
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(160.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (ui.favorites.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "fav") {
                    Column {
                        Text(stringResource(R.string.duas_favorites), style = Sahifa.type.heading, color = c.ink, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp))
                        SCard(padding = 0.dp) {
                            val favs = ui.favorites.mapNotNull { id -> ui.book.duas.firstOrNull { it.id == id } }
                            for ((i, d) in favs.take(6).withIndex()) {
                                if (i > 0) SDivider(inset = 18.dp)
                                DuaRow(d, ui.book, onClick = { openDua(d.id) })
                            }
                        }
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }, key = "cats") {
                Text(stringResource(R.string.duas_categories), style = Sahifa.type.heading, color = c.ink, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
            }
            items(ui.book.categories, key = { it.id }) { cat ->
                val count = ui.book.inCategory(cat.id).size
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 118.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(c.card)
                        .clickable { openCategory(cat.id) }
                        .padding(16.dp)
                ) {
                    Box(Modifier.size(42.dp).clip(CircleShape).background(c.goldTint), contentAlignment = Alignment.Center) {
                        SIcon(catIcon(cat.icon), tint = c.gold, size = 22.dp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(cat.title, style = Sahifa.type.bodyStrong, color = c.ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.duas_count, count), style = Sahifa.type.small, color = c.inkSoft)
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }, key = "quick") {
                Column {
                    SectionTitle(stringResource(R.string.home_quick_open), Modifier.padding(start = 0.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((label, s, a) in QUICK_OPEN) {
                            SChip(stringResource(label), selected = false, onClick = {
                                scope.launch {
                                    val ayah = container.quranDb.ayah(s, a) ?: return@launch
                                    openReader(ayah.page, ayah.id)
                                }
                            })
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(R.string.duas_source), style = Sahifa.type.small, color = c.inkSoft)
                }
            }
        }
    }
}

@Composable
private fun DuaRow(d: Dua, book: DuaBook, onClick: () -> Unit) {
    val c = Sahifa.colors
    val cat = book.categories.firstOrNull { it.id == d.category }?.title ?: ""
    SRow(
        title = d.title,
        subtitle = cat + (if (d.count > 1) " · ×${d.count}" else ""),
        onClick = onClick,
        trailing = { SIcon(R.drawable.ic_chevron, tint = c.inkSoft) }
    )
}

@Composable
fun DuaCategoryScreen(categoryId: String, onBack: () -> Unit, openDua: (cat: String, index: Int) -> Unit) {
    val vm = appViewModel { DuasViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val c = Sahifa.colors
    val cat = ui.book.categories.firstOrNull { it.id == categoryId }
    val list = ui.book.inCategory(categoryId)
    Column(Modifier.fillMaxSize()) {
        PaperTopBar(title = cat?.title ?: "", subtitle = stringResource(R.string.duas_count, list.size), onBack = onBack)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            itemsIndexed(list, key = { _, d -> d.id }) { i, d ->
                SRow(
                    title = d.title,
                    subtitle = d.meaning.take(90).ifBlank { null },
                    leading = {
                        Box(Modifier.size(36.dp).clip(CircleShape).background(c.cardAlt), contentAlignment = Alignment.Center) {
                            Text((i + 1).toString(), style = Sahifa.type.small.copy(fontFamily = SerifFont), color = c.ink)
                        }
                    },
                    trailing = if (d.count > 1) {
                        { Pill("×${d.count}", c.gold, c.goldTint) }
                    } else {
                        null
                    },
                    onClick = { openDua(categoryId, i) },
                    minHeight = 66.dp
                )
                SDivider(inset = 68.dp)
            }
        }
    }
}

@Composable
fun DuaDetailScreen(categoryId: String, startIndex: Int, duaId: String, onBack: () -> Unit, openReader: (page: Int, ayah: Int) -> Unit) {
    val vm = appViewModel { DuasViewModel(it) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val list: List<Dua> = if (duaId.isNotBlank()) ui.book.duas.filter { it.id == duaId } else ui.book.inCategory(categoryId)
    if (list.isEmpty()) {
        Column(Modifier.fillMaxSize()) { PaperTopBar("", onBack) }
        return
    }
    val pager = rememberPagerState(initialPage = startIndex.coerceIn(0, list.size - 1)) { list.size }
    val catTitle = ui.book.categories.firstOrNull { it.id == list[pager.currentPage].category }?.title ?: ""
    val container = appContainer()
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize()) {
        PaperTopBar(
            title = catTitle,
            subtitle = if (list.size > 1) stringResource(R.string.n_of_m, pager.currentPage + 1, list.size) else null,
            onBack = onBack
        )
        HorizontalPager(pager, Modifier.weight(1f), key = { list[it].id }) { i ->
            val d = list[i]
            DuaPage(
                d = d,
                favorite = d.id in ui.favorites,
                onFavorite = { vm.toggleFavorite(d.id, it) },
                onOpenMushaf = if (d.isQuranic) {
                    {
                        scope.launch {
                            val a = container.quranDb.ayah(d.surah, d.ayahFrom) ?: return@launch
                            openReader(a.page, a.id)
                        }
                    }
                } else {
                    null
                }
            )
        }
    }
}

@Composable
private fun DuaPage(d: Dua, favorite: Boolean, onFavorite: (Boolean) -> Unit, onOpenMushaf: (() -> Unit)?) {
    val c = Sahifa.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val view = LocalView.current
    var counter by rememberSaveable(d.id) { mutableIntStateOf(0) }
    val shareTitle = stringResource(R.string.action_share)
    val copiedMsg = stringResource(R.string.copied)
    val shareText = buildString {
        append(d.title).append("\n\n").append(d.arabic)
        if (d.transliteration.isNotBlank()) append("\n\n").append(d.transliteration)
        append("\n\n").append(d.meaning)
        if (d.source.isNotBlank()) append("\n\n(").append(d.source).append(')')
    }
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Text(d.title, style = Sahifa.type.title, color = c.ink)
            if (d.source.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Pill(d.source, c.gold, c.goldTint, R.drawable.ic_seal, maxLines = 4)
            }
            Spacer(Modifier.height(18.dp))
            if (d.isQuranic) {
                QuranText(
                    d.arabic,
                    Sahifa.type.body.copy(fontFamily = QuranFont, fontSize = 26.sp, lineHeight = 50.sp, textDirection = TextDirection.Rtl),
                    c.ink, Modifier.fillMaxWidth(), textAlign = TextAlign.Right
                )
            } else {
                Text(
                    d.arabic,
                    style = Sahifa.type.body.copy(fontFamily = DuaFont, fontSize = 27.sp, lineHeight = 52.sp, textDirection = TextDirection.Rtl),
                    color = c.ink, textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth()
                )
            }
            if (d.transliteration.isNotBlank()) {
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.dua_reading), style = Sahifa.type.small, color = c.accent)
                Text(d.transliteration, style = Sahifa.type.body.copy(fontWeight = FontWeight.Medium), color = c.ink)
            }
            Spacer(Modifier.height(14.dp))
            Text(stringResource(R.string.dua_meaning), style = Sahifa.type.small, color = c.accent)
            Text(d.meaning, style = Sahifa.type.body, color = c.ink)
            if (d.isQuranic) Text(stringResource(R.string.translation_credit), style = Sahifa.type.small, color = c.inkSoft, modifier = Modifier.padding(top = 4.dp))
            if (d.note.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.accentTint).padding(14.dp)) {
                    SIcon(R.drawable.ic_info, tint = c.accent, size = 20.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(d.note, style = Sahifa.type.label, color = c.ink)
                }
            }
            if (onOpenMushaf != null) {
                Spacer(Modifier.height(10.dp))
                uz.abdulaziz.quronsanoq.ui.kit.TextAction(stringResource(R.string.action_open_in_mushaf), onOpenMushaf)
            }
            Spacer(Modifier.height(16.dp))
        }
        Row(
            Modifier.fillMaxWidth().background(c.card).windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconAction(if (favorite) R.drawable.ic_heart_on else R.drawable.ic_heart, stringResource(R.string.action_favorite), { onFavorite(!favorite) }, tint = if (favorite) c.ribbon else c.inkSoft)
            IconAction(R.drawable.ic_copy, stringResource(R.string.action_copy), {
                clipboard.setText(AnnotatedString(shareText))
                android.widget.Toast.makeText(context, copiedMsg, android.widget.Toast.LENGTH_SHORT).show()
            }, tint = c.inkSoft)
            IconAction(R.drawable.ic_share, shareTitle, {
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareText), shareTitle))
            }, tint = c.inkSoft)
            Spacer(Modifier.weight(1f))
            val done = counter >= d.count
            Row(
                Modifier
                    .heightIn(min = 56.dp)
                    .clip(CircleShape)
                    .background(if (done) c.doneTint else c.cover)
                    .clickable {
                        view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                        counter = if (done) 0 else counter + 1
                    }
                    .padding(horizontal = 22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SIcon(if (done) R.drawable.ic_check_circle else R.drawable.ic_tap, tint = if (done) c.done else c.goldBright, size = 22.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    if (d.count > 1) "$counter / ${d.count}" else if (done) stringResource(R.string.dua_read_done) else stringResource(R.string.dua_read),
                    style = Sahifa.type.button.copy(fontFamily = SerifFont),
                    color = if (done) c.done else c.onCover
                )
            }
        }
    }
}
