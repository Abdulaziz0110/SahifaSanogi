package uz.abdulaziz.quronsanoq.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import uz.abdulaziz.quronsanoq.AppContainer
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.ui.mushaf.QuranText
import uz.abdulaziz.quronsanoq.data.mushaf.Ayah
import uz.abdulaziz.quronsanoq.data.mushaf.Surah
import uz.abdulaziz.quronsanoq.engine.ParsedQuery
import uz.abdulaziz.quronsanoq.engine.QuranLayout
import uz.abdulaziz.quronsanoq.engine.SearchQuery
import uz.abdulaziz.quronsanoq.engine.SurahName
import uz.abdulaziz.quronsanoq.ui.components.appViewModel
import uz.abdulaziz.quronsanoq.ui.kit.EmptyState
import uz.abdulaziz.quronsanoq.ui.kit.IconAction
import uz.abdulaziz.quronsanoq.ui.kit.SChip
import uz.abdulaziz.quronsanoq.ui.kit.SDivider
import uz.abdulaziz.quronsanoq.ui.kit.SIcon
import uz.abdulaziz.quronsanoq.ui.kit.SRow
import uz.abdulaziz.quronsanoq.ui.kit.SearchField
import uz.abdulaziz.quronsanoq.ui.kit.SectionTitle
import uz.abdulaziz.quronsanoq.ui.kit.StarBadge
import uz.abdulaziz.quronsanoq.ui.theme.QuranFont
import uz.abdulaziz.quronsanoq.ui.theme.Sahifa

sealed interface Jump {
    data class Page(val page: Int) : Jump
    data class Juz(val juz: Int, val page: Int) : Jump
    data class AyahRef(val ayah: Ayah) : Jump
}

data class SearchResult(
    val query: String = "",
    val jumps: List<Jump> = emptyList(),
    val surahs: List<Surah> = emptyList(),
    val ayahs: List<Ayah> = emptyList(),
    val searched: Boolean = false
)

@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SearchViewModel(private val container: AppContainer) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    fun setQuery(q: String) {
        _query.value = q.take(80)
    }

    val result: StateFlow<SearchResult> = _query
        .debounce(250)
        .mapLatest { q -> search(q) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchResult())

    private suspend fun search(q: String): SearchResult {
        if (q.isBlank()) return SearchResult(q)
        val surahs = container.quranDb.surahs()
        val names = surahs.map { s -> SurahName(s.id, listOf(s.nameUz, s.nameAr) + EXTRA_NAMES[s.id].orEmpty()) }
        val p: ParsedQuery = SearchQuery.parse(q, QuranLayout.STANDARD_PAGES, names) { id -> surahs.getOrNull(id - 1)?.ayahCount ?: 0 }
        val jumps = ArrayList<Jump>()
        p.page?.let { jumps.add(Jump.Page(it)) }
        p.juz?.let { jumps.add(Jump.Juz(it, QuranLayout.pageRangeOfJuz(it).first)) }
        val ps = p.surah
        val pa = p.ayah
        if (ps != null && pa != null) container.quranDb.ayah(ps, pa)?.let { jumps.add(Jump.AyahRef(it)) }
        val sMatches = if (ps != null && pa == null) listOfNotNull(surahs.getOrNull(ps - 1)) else emptyList()
        val ayahs = if (p.arabic != null || (p.latin != null && p.page == null && p.juz == null && p.ayah == null)) {
            container.quranDb.search(p.arabic, if (p.arabic == null) p.latin else null)
        } else {
            emptyList()
        }
        return SearchResult(q, jumps, sMatches, ayahs, true)
    }

    companion object {
        /** Mashhur boshqacha yozilishlar (lotin va ruscha klaviaturada). */
        private val EXTRA_NAMES = mapOf(
            1 to listOf("Fatiha", "Al-Fatiha"), 2 to listOf("Baqarah", "Al-Baqara"), 3 to listOf("Oli Imron", "Ali Imran"),
            18 to listOf("Kahf", "Al-Kahf"), 36 to listOf("Yasin", "Ya-Sin", "Ясин"), 55 to listOf("Rahman", "Ar-Rahman"),
            56 to listOf("Waqia", "Al-Waqiah"), 67 to listOf("Mulk", "Al-Mulk", "Табарак"), 112 to listOf("Ikhlas", "Al-Ikhlas"),
            113 to listOf("Falaq", "Al-Falaq"), 114 to listOf("Nas", "An-Nas")
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(onBack: () -> Unit, openReader: (page: Int, ayah: Int) -> Unit) {
    val vm = appViewModel { SearchViewModel(it) }
    val q by vm.query.collectAsStateWithLifecycle()
    val r by vm.result.collectAsStateWithLifecycle()
    val c = Sahifa.colors
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    // Klaviatura ochiq: natijalar ixcham (har biri 1 qator), shunda ekranga 5 tadan ko'p sig'adi
    val compact = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val arabicQuery = q.any { it in '\u0600'..'\u06FF' }
    Column(Modifier.fillMaxSize().imePadding()) {
        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconAction(R.drawable.ic_back, stringResource(R.string.cd_back), onBack)
            SearchField(q, vm::setQuery, stringResource(R.string.search_hint), Modifier.weight(1f), focusRequester = focus)
        }
        if (q.isBlank()) {
            SectionTitle(stringResource(R.string.search_examples))
            FlowRow(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (ex in listOf("2:255", "Yosin", "30-juz", "45-bet", "rahmat", "الرحمن")) {
                    SChip(ex, selected = false, onClick = { vm.setQuery(ex) })
                }
            }
            Text(
                stringResource(R.string.search_help), style = Sahifa.type.label, color = c.inkSoft,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
            )
            return@Column
        }
        if (r.searched && r.jumps.isEmpty() && r.surahs.isEmpty() && r.ayahs.isEmpty()) {
            EmptyState(R.drawable.ic_search, stringResource(R.string.search_nothing), text = stringResource(R.string.search_help))
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(r.jumps, key = { it.toString() }) { j ->
                when (j) {
                    is Jump.Page -> JumpRow(stringResource(R.string.page_n, j.page), stringResource(R.string.search_open_page)) { openReader(j.page, 0) }
                    is Jump.Juz -> JumpRow(stringResource(R.string.juz_n, j.juz), stringResource(R.string.page_n, j.page)) { openReader(j.page, 0) }
                    is Jump.AyahRef -> JumpRow(
                        stringResource(R.string.ayah_ref_short, j.ayah.surah, j.ayah.ayah),
                        stringResource(R.string.page_n, j.ayah.page)
                    ) { openReader(j.ayah.page, j.ayah.id) }
                }
                SDivider(inset = 60.dp)
            }
            items(r.surahs, key = { "s" + it.id }) { s ->
                SRow(
                    title = s.nameUz,
                    subtitle = stringResource(R.string.surah_row_sub, s.ayahCount, s.pageStart),
                    leading = { StarBadge(s.id) },
                    trailing = {
                        val arSize = with(LocalDensity.current) { 22.dp.toSp() }
                        Text(
                            s.nameAr,
                            style = Sahifa.type.body.copy(fontFamily = uz.abdulaziz.quronsanoq.ui.theme.QuranFont, fontSize = arSize),
                            color = c.ink, maxLines = 1
                        )
                    },
                    onClick = { openReader(s.pageStart, 0) }
                )
                SDivider(inset = 76.dp)
            }
            if (r.ayahs.isNotEmpty()) {
                item(key = "count") {
                    Text(
                        stringResource(R.string.search_found, r.ayahs.size), style = Sahifa.type.label, color = c.inkSoft,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                }
            }
            items(r.ayahs, key = { "a" + it.id }) { a ->
                Column(Modifier.fillMaxWidth().clickable { openReader(a.page, a.id) }.padding(horizontal = 20.dp, vertical = if (compact) 8.dp else 12.dp)) {
                    Text(stringResource(R.string.search_ayah_ref, a.surah, a.ayah, a.page), style = Sahifa.type.small, color = c.accent)
                    Spacer(Modifier.height(4.dp))
                    // Klaviatura ochiqda faqat mos kelgan tildagi bitta qator: arabcha so'z — oyat, lotincha — tarjima
                    if (!compact || arabicQuery) {
                        QuranText(
                            a.text, Sahifa.type.body.copy(fontFamily = QuranFont, fontSize = 21.sp, lineHeight = if (compact) 32.sp else 38.sp, textDirection = TextDirection.Rtl),
                            c.ink, Modifier.fillMaxWidth(), textAlign = TextAlign.Right, maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!compact || !arabicQuery) {
                        val shown = remember(a.id, q, compact) { matchSnippet(a.uz, q, if (compact) 18 else 60) }
                        Text(
                            highlightMatch(shown, q, c.accent), style = Sahifa.type.label, color = if (compact) c.ink else c.inkSoft,
                            maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                SDivider()
            }
        }
    }
}

@Composable
private fun JumpRow(title: String, subtitle: String, onClick: () -> Unit) {
    val c = Sahifa.colors
    SRow(
        title = title,
        subtitle = subtitle,
        leading = { SIcon(R.drawable.ic_forward, tint = c.accent) },
        trailing = { SIcon(R.drawable.ic_chevron, tint = c.inkSoft) },
        onClick = onClick
    )
}

/** Topilgan so'z qatorda ko'rinsin: undan oldingi uzun qism "…" bilan qisqartiriladi. */
internal fun matchSnippet(text: String, query: String, before: Int): String {
    val q = query.trim()
    if (q.length < 2) return text
    val i = text.indexOf(q, ignoreCase = true)
    if (i < 0 || i <= before + 6) return text
    val cut = text.lastIndexOf(' ', i - before)
    val start = if (cut < 0) 0 else cut + 1
    return if (start == 0) text else "\u2026" + text.substring(start)
}

/** Topilgan so'zni qalin va rangli qiladi (ko'pi bilan 3 marta). */
internal fun highlightMatch(text: String, query: String, color: androidx.compose.ui.graphics.Color): androidx.compose.ui.text.AnnotatedString {
    val q = query.trim()
    return androidx.compose.ui.text.buildAnnotatedString {
        append(text)
        if (q.length < 2) return@buildAnnotatedString
        var from = 0
        var n = 0
        while (n < 3) {
            val i = text.indexOf(q, from, ignoreCase = true)
            if (i < 0) break
            addStyle(androidx.compose.ui.text.SpanStyle(color = color, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), i, i + q.length)
            from = i + q.length
            n++
        }
    }
}
