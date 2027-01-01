package uz.abdulaziz.quronsanoq.ui.reader

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import uz.abdulaziz.quronsanoq.AppContainer
import uz.abdulaziz.quronsanoq.data.AppSettings
import uz.abdulaziz.quronsanoq.data.BookmarkEntity
import uz.abdulaziz.quronsanoq.data.mushaf.Ayah
import uz.abdulaziz.quronsanoq.data.mushaf.MushafLine
import uz.abdulaziz.quronsanoq.data.mushaf.MushafPageData
import uz.abdulaziz.quronsanoq.data.mushaf.QuranMeta
import uz.abdulaziz.quronsanoq.data.mushaf.Surah
import uz.abdulaziz.quronsanoq.engine.HifzPage
import uz.abdulaziz.quronsanoq.engine.HifzRating
import uz.abdulaziz.quronsanoq.engine.HifzStatus
import uz.abdulaziz.quronsanoq.ui.mushaf.HideState

data class ReaderUi(
    val meta: QuranMeta? = null,
    val surahs: List<Surah> = emptyList(),
    val counts: Map<Int, Int> = emptyMap(),
    val bookmarkedPages: Set<Int> = emptySet(),
    val ayahBookmarks: Map<Long, BookmarkEntity> = emptyMap(),
    val hifz: Map<Int, HifzPage> = emptyMap(),
    val settings: AppSettings? = null
) {
    fun ayahKey(surah: Int, ayah: Int): Long = surah * 1000L + ayah
}

class ReaderViewModel(
    private val container: AppContainer,
    initialPage: Int,
    startHidden: Boolean
) : ViewModel() {

    private val repo = container.repository
    private val meta = MutableStateFlow<QuranMeta?>(null)
    private val surahs = MutableStateFlow<List<Surah>>(emptyList())

    val startPage: Int = when {
        initialPage in 1..604 -> initialPage
        container.settings.current.hasLastPage -> container.settings.current.lastPage
        else -> 1
    }

    private val _hideMode = MutableStateFlow(startHidden)
    val hideMode: StateFlow<Boolean> = _hideMode.asStateFlow()

    private val _hide = MutableStateFlow<Map<Int, HideState>>(emptyMap())
    val hide: StateFlow<Map<Int, HideState>> = _hide.asStateFlow()

    val audio = container.audio.state
    val fontPack = container.mushafFonts.state

    init {
        viewModelScope.launch {
            meta.value = container.quranDb.meta()
            surahs.value = container.quranDb.surahs()
        }
    }

    private val bookmarks = container.bookmarks.all.map { list ->
        val pages = list.filter { it.kind == BookmarkEntity.KIND_PAGE }.map { it.page }.toSet()
        val ayahs = list.filter { it.kind == BookmarkEntity.KIND_AYAH }.associateBy { it.surah * 1000L + it.ayah }
        pages to ayahs
    }

    val ui: StateFlow<ReaderUi> = combine(
        combine(meta, surahs) { m, s -> m to s },
        repo.pages.map { list -> list.associate { it.pageNumber to it.readCount } },
        bookmarks,
        container.hifz.pages,
        container.settings.state
    ) { ms, counts, bm, hifz, s ->
        ReaderUi(ms.first, ms.second, counts, bm.first, bm.second, hifz, s)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReaderUi())

    suspend fun page(p: Int): MushafPageData = container.quranDb.page(p)

    suspend fun ayah(id: Int): Ayah? = container.quranDb.ayah(id)

    // ------------------------------------------------------------ bet va o'qish vaqti

    private var currentPage = startPage
    private var pageOpenedAt = SystemClock.elapsedRealtime()

    fun onPageVisible(page: Int) {
        if (page != currentPage) {
            currentPage = page
            pageOpenedAt = SystemClock.elapsedRealtime()
        }
        interact()
        container.settings.setLastPage(page, System.currentTimeMillis())
    }

    /** "O'qidim": bet sanog'i +1. Betda 20 soniyadan 30 daqiqagacha turilgan bo'lsa, tezlik statistikasiga ham yoziladi. */
    fun readPage(page: Int) {
        val dwell = SystemClock.elapsedRealtime() - pageOpenedAt
        viewModelScope.launch {
            val sid = ensureSession()
            if (sid != null && page == currentPage && dwell in 20_000L..1_800_000L) {
                repo.recordReading(sid, page, dwell, activeMillis)
            } else {
                repo.incrementPages(listOf(page))
            }
            pageOpenedAt = SystemClock.elapsedRealtime()
            container.refreshWidget()
        }
    }

    fun setCount(page: Int, value: Int) {
        viewModelScope.launch { repo.setCount(page, value) }
    }

    private var sessionId: Long? = null
    private var activeMillis = 0L
    private var lastTick = 0L
    private var lastInteraction = 0L
    private var ticker: Job? = null
    private var lastSaved = 0L

    fun interact() {
        lastInteraction = SystemClock.elapsedRealtime()
    }

    fun onResume() {
        lastTick = SystemClock.elapsedRealtime()
        interact()
        ticker?.cancel()
        ticker = viewModelScope.launch {
            while (isActive) {
                delay(5_000L)
                tick()
            }
        }
    }

    fun onPause() {
        ticker?.cancel()
        tick()
        save()
    }

    private fun tick() {
        val now = SystemClock.elapsedRealtime()
        val delta = now - lastTick
        lastTick = now
        // 5 daqiqa hech narsa bosilmasa, vaqt hisoblanmaydi (telefon ochiq qolib ketgan).
        if (delta in 1..60_000L && now - lastInteraction <= IDLE_LIMIT) activeMillis += delta
        if (activeMillis - lastSaved >= 30_000L) save()
    }

    private suspend fun ensureSession(): Long? {
        sessionId?.let { return it }
        return repo.startSession().also { sessionId = it }
    }

    private fun save() {
        if (activeMillis < 10_000L) return
        lastSaved = activeMillis
        val total = activeMillis
        viewModelScope.launch {
            val sid = ensureSession() ?: return@launch
            repo.updateSessionActive(sid, total)
        }
    }

    override fun onCleared() {
        val sid = sessionId
        val total = activeMillis
        container.applicationScope.launch {
            if (sid != null) {
                repo.finishSession(sid, total)
            } else if (total >= 10_000L) {
                val id = repo.startSession()
                repo.finishSession(id, total)
            }
            container.refreshWidgetNow()
        }
        super.onCleared()
    }

    // ------------------------------------------------------------ saqlanganlar

    fun togglePageBookmark(page: Int, onDone: (saved: Boolean, undo: suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            val old = container.bookmarks.findPage(page)
            if (old != null) {
                container.bookmarks.delete(old.id)
                onDone(false) { container.bookmarks.restore(old) }
            } else {
                val e = container.bookmarks.savePage(page)
                onDone(true) { container.bookmarks.delete(e.id) }
            }
        }
    }

    fun saveAyah(a: Ayah, note: String) {
        viewModelScope.launch { container.bookmarks.saveAyah(a.surah, a.ayah, a.page, note) }
    }

    fun deleteAyahBookmark(a: Ayah, onDone: (undo: suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            val old = container.bookmarks.findAyah(a.surah, a.ayah) ?: return@launch
            container.bookmarks.delete(old.id)
            onDone { container.bookmarks.restore(old) }
        }
    }

    // ------------------------------------------------------------ yodlash

    fun setHifz(page: Int, status: HifzStatus, onDone: (undo: suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            val old = container.hifz.get(page)
            container.hifz.setStatus(listOf(page), status)
            onDone { container.hifz.restore(page, old) }
        }
    }

    fun rate(page: Int, rating: HifzRating, onDone: (undo: suspend () -> Unit) -> Unit) {
        viewModelScope.launch {
            val old = container.hifz.get(page)
            container.hifz.rate(page, rating)
            onDone { container.hifz.restore(page, old) }
        }
    }

    // ------------------------------------------------------------ yashirish (yodlash sinovi)

    fun setHideMode(on: Boolean) {
        _hideMode.value = on
        if (!on) _hide.value = emptyMap()
    }

    private fun stateOf(page: Int) = _hide.value[page] ?: HideState()

    fun revealWord(page: Int, index: Int) {
        _hide.update { it + (page to stateOf(page).let { s -> s.copy(revealed = s.revealed + index) }) }
    }

    fun revealAyah(page: Int, ayahId: Int) {
        _hide.update { it + (page to stateOf(page).let { s -> s.copy(revealedAyahs = s.revealedAyahs + ayahId) }) }
    }

    /** Keyingi yashirin so'zni ochadi (o'qish tartibida). */
    fun revealNext(data: MushafPageData) {
        val s = stateOf(data.page)
        val next = wordOrder(data).firstOrNull { (i, ayah, end) -> !end && i !in s.revealed && ayah !in s.revealedAyahs } ?: return
        revealWord(data.page, next.first)
    }

    /** Keyingi yashirin oyatni to'liq ochadi. */
    fun revealNextAyah(data: MushafPageData) {
        val s = stateOf(data.page)
        val next = wordOrder(data).firstOrNull { (i, ayah, end) -> !end && i !in s.revealed && ayah !in s.revealedAyahs } ?: return
        revealAyah(data.page, next.second)
    }

    fun revealAll(data: MushafPageData) {
        _hide.update { it + (data.page to HideState(revealed = wordOrder(data).map { w -> w.first }.toSet())) }
    }

    fun hideAgain(page: Int) {
        _hide.update { it - page }
    }

    fun allRevealed(data: MushafPageData, s: HideState?): Boolean {
        val st = s ?: return false
        return wordOrder(data).all { (i, ayah, end) -> end || i in st.revealed || ayah in st.revealedAyahs }
    }

    /** MushafPage bilan bir xil tartib: qatorlar ketma-ket, faqat matn qatorlari. */
    private fun wordOrder(data: MushafPageData): List<Triple<Int, Int, Boolean>> {
        val out = ArrayList<Triple<Int, Int, Boolean>>()
        var i = 0
        for (l in data.lines) {
            if (l.kind != MushafLine.TEXT) continue
            for (w in l.words) {
                out.add(Triple(i, w.ayahId, w.isEnd))
                i++
            }
        }
        return out
    }

    // ------------------------------------------------------------ ko'rinish

    fun setReaderTheme(t: Int) = container.settings.setReaderTheme(t)
    fun setUseV1(v: Boolean) = container.settings.setUseV1Font(v)
    fun setKeepScreenOn(v: Boolean) = container.settings.setKeepScreenOn(v)
    fun downloadFonts() = container.mushafFonts.start()
    fun autoDownloadFonts() {
        if (container.settings.current.useV1Font) container.mushafFonts.startIfUnmetered()
    }
    fun cancelFonts() = container.mushafFonts.cancel()
    fun typeface(page: Int) = container.mushafFonts.typeface(page)

    // ------------------------------------------------------------ tinglash

    fun playPage(data: MushafPageData) {
        val first = data.ayahs.firstOrNull { it.page == data.page } ?: data.ayahs.firstOrNull() ?: return
        val last = data.ayahs.lastOrNull() ?: return
        container.audio.playRange(first.id, last.id)
    }

    fun playFrom(a: Ayah) = container.audio.playFrom(a.id)
    fun repeatAyah(a: Ayah, times: Int) = container.audio.repeatAyah(a.id, times)
    fun toggleAudio() = container.audio.toggle()
    fun stopAudio() = container.audio.stop()
    fun nextAudio() = container.audio.next()
    fun prevAudio() = container.audio.previous()
    fun setReciter(id: String) = container.settings.setReciter(id)
    fun setRepeats(ayah: Int, range: Int) = container.settings.setRepeats(ayah, range)

    companion object {
        private const val IDLE_LIMIT = 5 * 60_000L
    }
}
