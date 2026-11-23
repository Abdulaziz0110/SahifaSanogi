package uz.abdulaziz.quronsanoq.ui.pages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.abdulaziz.quronsanoq.AppContainer
import uz.abdulaziz.quronsanoq.data.PageEntity
import uz.abdulaziz.quronsanoq.data.ReadingEntity
import uz.abdulaziz.quronsanoq.engine.QuranLayout

data class PagesUiState(
    val pages: List<PageEntity> = emptyList(),
    val target: Int = 20,
    val totalPages: Int = 604,
    val juzFilter: Int = 0,
    val query: String = "",
    val selected: Set<Int> = emptySet()
) {
    val selectionMode: Boolean get() = selected.isNotEmpty()
}

class PagesViewModel(private val container: AppContainer) : ViewModel() {

    private val repo = container.repository
    private val juzFilter = MutableStateFlow(0)
    private val query = MutableStateFlow("")
    private val selected = MutableStateFlow<Set<Int>>(emptySet())

    private val filters = combine(juzFilter, query, selected) { j, q, s -> Triple(j, q, s) }

    val state: StateFlow<PagesUiState> = combine(repo.pages, container.settings.state, filters) { pages, s, f ->
        val (juz, q, sel) = f
        val number = q.trim().toIntOrNull()
        val filtered = pages.filter { p ->
            (juz == 0 || QuranLayout.juzForPage(p.pageNumber, s.totalPages) == juz) &&
                (number == null || p.pageNumber.toString().startsWith(number.toString()))
        }
        PagesUiState(
            pages = filtered,
            target = s.targetCount,
            totalPages = s.totalPages,
            juzFilter = juz,
            query = q,
            selected = sel
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PagesUiState())

    fun setJuzFilter(juz: Int) {
        juzFilter.value = juz
    }

    fun setQuery(text: String) {
        query.value = text.filter { it.isDigit() }.take(4)
    }

    fun toggleSelect(page: Int) {
        selected.update { if (page in it) it - page else it + page }
    }

    fun selectAllVisible() {
        selected.value = state.value.pages.map { it.pageNumber }.toSet()
    }

    fun clearSelection() {
        selected.value = emptySet()
    }

    fun incrementSelected() {
        val pages = selected.value.toList()
        viewModelScope.launch {
            repo.incrementPages(pages)
            clearSelection()
        }
    }

    fun setSelectedValue(value: Int) {
        val pages = selected.value.toList()
        viewModelScope.launch {
            repo.setPagesValue(pages, value)
            clearSelection()
        }
    }

    fun setRange(from: Int, to: Int, value: Int) {
        viewModelScope.launch { repo.setRange(from, to, value) }
    }

    fun setCount(page: Int, value: Int) {
        viewModelScope.launch { repo.setCount(page, value) }
    }

    fun readingsFor(page: Int): Flow<List<ReadingEntity>> = repo.readingsForPage(page)
}
