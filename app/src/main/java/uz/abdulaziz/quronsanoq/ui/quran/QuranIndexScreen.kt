package uz.abdulaziz.quronsanoq.ui.quran

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import uz.abdulaziz.quronsanoq.ui.kit.FitText
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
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
import uz.abdulaziz.quronsanoq.data.BookmarkEntity
import uz.abdulaziz.quronsanoq.data.mushaf.JuzInfo
import uz.abdulaziz.quronsanoq.data.mushaf.Surah
import uz.abdulaziz.quronsanoq.engine.HifzPage
import uz.abdulaziz.quronsanoq.engine.HifzPlanner
import uz.abdulaziz.quronsanoq.engine.QuranLayout
import uz.abdulaziz.quronsanoq.ui.components.appViewModel
import uz.abdulaziz.quronsanoq.ui.kit.CoverHeader
import uz.abdulaziz.quronsanoq.ui.kit.EmptyState
import uz.abdulaziz.quronsanoq.ui.kit.IconAction
import uz.abdulaziz.quronsanoq.ui.kit.LinearMeter
import uz.abdulaziz.quronsanoq.ui.kit.Ribbon
import uz.abdulaziz.quronsanoq.ui.kit.SDivider
import uz.abdulaziz.quronsanoq.ui.kit.SIcon
import uz.abdulaziz.quronsanoq.ui.kit.SRow
import uz.abdulaziz.quronsanoq.ui.kit.Segmented
import uz.abdulaziz.quronsanoq.ui.kit.StarBadge
import uz.abdulaziz.quronsanoq.ui.theme.QuranFont
import uz.abdulaziz.quronsanoq.ui.theme.Sahifa

data class BookmarkItem(val entity: BookmarkEntity, val surahName: String, val preview: String, val page: Int, val juz: Int = 0)

data class QuranIndexState(
    val surahs: List<Surah> = emptyList(),
    val juz: List<JuzInfo> = emptyList(),
    val bookmarks: List<BookmarkItem> = emptyList(),
    val hifz: Map<Int, HifzPage> = emptyMap()
)

class QuranIndexViewModel(private val container: AppContainer) : ViewModel() {

    private val surahs = MutableStateFlow<List<Surah>>(emptyList())
    private val juz = MutableStateFlow<List<JuzInfo>>(emptyList())

    init {
        viewModelScope.launch {
            surahs.value = container.quranDb.surahs()
            juz.value = container.quranDb.juzStarts()
        }
    }

    private val enriched = combine(container.bookmarks.all, surahs, juz) { list, sur, juzList ->
        list.map { b ->
            val page = when (b.kind) {
                BookmarkEntity.KIND_SURAH -> sur.getOrNull(b.surah - 1)?.pageStart ?: 1
                else -> b.page.coerceAtLeast(1)
            }
            // Bet xatcho'pi uchun: shu betda davom etayotgan sura (boshlanish beti <= bet bo'lgan oxirgisi)
            val name = if (b.kind == BookmarkEntity.KIND_PAGE) {
                sur.lastOrNull { it.pageStart <= page }?.nameUz ?: ""
            } else {
                sur.getOrNull(b.surah - 1)?.nameUz ?: ""
            }
            val juzNo = juzList.lastOrNull { it.page <= page }?.juz ?: 0
            BookmarkItem(b, name, b.note, page, juzNo)
        }
    }

    val state: StateFlow<QuranIndexState> = combine(surahs, juz, enriched, container.hifz.pages) { s, j, b, h ->
        QuranIndexState(s, j, b, h)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), QuranIndexState())

    fun delete(item: BookmarkItem, undoLabel: String, message: String, show: suspend (String, String) -> Boolean) {
        viewModelScope.launch {
            container.bookmarks.delete(item.entity.id)
            if (show(message, undoLabel)) container.bookmarks.restore(item.entity)
        }
    }

    fun toggleSurahBookmark(surah: Int, saved: String, removed: String, undo: String, show: suspend (String, String) -> Boolean) {
        viewModelScope.launch {
            val old = container.bookmarks.findSurah(surah)
            if (old != null) {
                container.bookmarks.delete(old.id)
                if (show(removed, undo)) container.bookmarks.restore(old)
            } else {
                val e = container.bookmarks.saveSurah(surah)
                if (show(saved, undo)) container.bookmarks.delete(e.id)
            }
        }
    }
}

@Composable
fun QuranIndexScreen(contentPadding: PaddingValues, openReader: (page: Int, ayah: Int) -> Unit, openSearch: () -> Unit) {
    val vm = appViewModel { QuranIndexViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val c = Sahifa.colors
    val snackbar = LocalSnackbar.current
    val show: suspend (String, String) -> Boolean = { msg, action ->
        snackbar.showSnackbar(msg, action, duration = androidx.compose.material3.SnackbarDuration.Short) == androidx.compose.material3.SnackbarResult.ActionPerformed
    }
    val undo = stringResource(R.string.action_undo)
    val removedMsg = stringResource(R.string.bookmark_removed)
    val savedMsg = stringResource(R.string.bookmark_saved)

    Column(Modifier.fillMaxSize()) {
        CoverHeader(
            title = stringResource(R.string.quran_title),
            subtitle = stringResource(R.string.quran_subtitle),
            actions = { IconAction(R.drawable.ic_search, stringResource(R.string.search_title), openSearch, tint = c.onCover) },
            bottom = {
                Box(Modifier.padding(horizontal = 16.dp).clip(CircleShape).clickable(onClick = openSearch)) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp).background(c.coverDeep).padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SIcon(R.drawable.ic_search, tint = c.onCoverSoft, size = 22.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.search_hint), style = Sahifa.type.body, color = c.onCoverSoft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Segmented(
                    listOf(stringResource(R.string.quran_tab_surahs), stringResource(R.string.quran_tab_juz), stringResource(R.string.quran_tab_saved)),
                    tab, { tab = it }, Modifier.padding(horizontal = 16.dp), onCover = true
                )
            }
        )
        val bottom = PaddingValues(bottom = contentPadding.calculateBottomPadding() + 12.dp)
        when (tab) {
            0 -> LazyColumn(Modifier.fillMaxSize(), contentPadding = bottom) {
                items(state.surahs, key = { it.id }) { s ->
                    SurahRow(s, onClick = { openReader(s.pageStart, 0) }, onLongClick = {
                        vm.toggleSurahBookmark(s.id, savedMsg, removedMsg, undo, show)
                    })
                    SDivider(inset = 76.dp)
                }
            }
            1 -> LazyColumn(Modifier.fillMaxSize(), contentPadding = bottom) {
                items(state.juz, key = { it.juz }) { j ->
                    val range = QuranLayout.pageRangeOfJuz(j.juz)
                    val done = HifzPlanner.progress(state.hifz.values, range)
                    val sName = state.surahs.getOrNull(j.firstAyah.surah - 1)?.nameUz ?: ""
                    JuzRow(j, sName, done.memorized, range.count(), onClick = { openReader(j.page, 0) })
                    SDivider(inset = 76.dp)
                }
            }
            else -> if (state.bookmarks.isEmpty()) {
                EmptyState(
                    icon = R.drawable.ic_bookmarks,
                    title = stringResource(R.string.saved_empty_title),
                    text = stringResource(R.string.saved_empty_text)
                )
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = bottom) {
                    items(state.bookmarks, key = { it.entity.id }) { b ->
                        BookmarkRow(
                            b,
                            onClick = { openReader(b.page, 0) },
                            onDelete = { vm.delete(b, undo, removedMsg, show) }
                        )
                        SDivider(inset = 64.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun SurahRow(s: Surah, onClick: () -> Unit, onLongClick: () -> Unit) {
    val c = Sahifa.colors
    SRow(
        title = s.nameUz,
        subtitle = stringResource(R.string.surah_row_sub, s.ayahCount, s.pageStart),
        leading = { StarBadge(s.id) },
        trailing = {
            // Arabcha nom bezak: tizim yozuvi kattalashsa ham o'lchami o'zgarmaydi, joy nomga qoladi
            val arSize = with(LocalDensity.current) { 22.dp.toSp() }
            Column(Modifier.widthIn(max = 124.dp), horizontalAlignment = Alignment.End) {
                FitText(
                    s.nameAr, Sahifa.type.body.copy(fontFamily = QuranFont, fontSize = arSize, textDirection = TextDirection.Rtl),
                    c.ink, minScale = 0.7f
                )
                Text(
                    stringResource(if (s.makki) R.string.makki else R.string.madani),
                    style = Sahifa.type.small, color = c.inkSoft, maxLines = 1, textAlign = TextAlign.End
                )
            }
        },
        onClick = onClick,
        onLongClick = onLongClick,
        minHeight = 66.dp
    )
}

@Composable
private fun JuzRow(j: JuzInfo, surahName: String, memorized: Int, total: Int, onClick: () -> Unit) {
    val c = Sahifa.colors
    SRow(
        title = stringResource(R.string.juz_n, j.juz),
        subtitle = stringResource(R.string.juz_row_sub, surahName, j.firstAyah.ayah, j.page),
        leading = {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(c.goldTint), contentAlignment = Alignment.Center) {
                Text(j.juz.toString(), style = Sahifa.type.name.copy(fontFamily = uz.abdulaziz.quronsanoq.ui.theme.SerifFont), color = c.gold)
            }
        },
        trailing = if (memorized > 0) {
            {
                Column(Modifier.width(76.dp), horizontalAlignment = Alignment.End) {
                    Text(stringResource(R.string.juz_memorized, memorized, total), style = Sahifa.type.small, color = c.done)
                    Spacer(Modifier.height(4.dp))
                    LinearMeter(memorized.toFloat() / total, color = c.done, height = 6.dp)
                }
            }
        } else {
            null
        },
        onClick = onClick,
        minHeight = 66.dp
    )
}

@Composable
private fun BookmarkRow(b: BookmarkItem, onClick: () -> Unit, onDelete: () -> Unit) {
    val c = Sahifa.colors
    val title = when (b.entity.kind) {
        BookmarkEntity.KIND_AYAH -> stringResource(R.string.bookmark_ayah_title, b.surahName, b.entity.surah, b.entity.ayah)
        BookmarkEntity.KIND_SURAH -> stringResource(R.string.bookmark_surah_title, b.surahName)
        else -> stringResource(R.string.bookmark_page_title, b.page)
    }
    SRow(
        title = title,
        subtitle = when {
            b.preview.isNotBlank() -> b.preview
            b.entity.kind == BookmarkEntity.KIND_PAGE && b.surahName.isNotEmpty() && b.juz > 0 ->
                stringResource(R.string.bookmark_page_sub, b.surahName, b.juz)
            else -> stringResource(R.string.page_n, b.page)
        },
        leading = { Ribbon(width = 14.dp, height = 24.dp) },
        trailing = { IconAction(R.drawable.ic_trash, stringResource(R.string.action_delete), onDelete, tint = c.inkSoft, size = 44.dp, iconSize = 20.dp) },
        onClick = onClick
    )
}
