package uz.abdulaziz.quronsanoq.ui.hifz

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import kotlin.random.Random
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import uz.abdulaziz.quronsanoq.AppContainer
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.ui.mushaf.QuranText
import uz.abdulaziz.quronsanoq.data.mushaf.Ayah
import uz.abdulaziz.quronsanoq.data.mushaf.Surah
import uz.abdulaziz.quronsanoq.engine.HifzStatus
import uz.abdulaziz.quronsanoq.engine.Quiz
import uz.abdulaziz.quronsanoq.engine.QuizAyah
import uz.abdulaziz.quronsanoq.engine.QuranLayout
import uz.abdulaziz.quronsanoq.ui.components.appViewModel
import uz.abdulaziz.quronsanoq.ui.kit.EmptyState
import uz.abdulaziz.quronsanoq.ui.kit.PaperTopBar
import uz.abdulaziz.quronsanoq.ui.kit.PrimaryButton
import uz.abdulaziz.quronsanoq.ui.kit.SCard
import uz.abdulaziz.quronsanoq.ui.kit.SIcon
import uz.abdulaziz.quronsanoq.ui.kit.SecondaryButton
import uz.abdulaziz.quronsanoq.ui.kit.Segmented
import uz.abdulaziz.quronsanoq.ui.kit.TextAction
import uz.abdulaziz.quronsanoq.ui.theme.QuranFont
import uz.abdulaziz.quronsanoq.ui.theme.Sahifa

data class QuizUi(
    val loading: Boolean = true,
    val mode: Int = 0,
    val pool: Int = 0,
    val poolSize: Int = 0,
    val ayah: Ayah? = null,
    val hint: String = "",
    val answer: String = "",
    val revealed: Boolean = false,
    val options: List<Int> = emptyList(),
    val chosen: Int = 0,
    val correct: Int = 0,
    val answered: Int = 0,
    val surahs: List<Surah> = emptyList()
)

class QuizViewModel(private val container: AppContainer) : ViewModel() {

    private val _ui = MutableStateFlow(QuizUi())
    val ui: StateFlow<QuizUi> = _ui.asStateFlow()
    private val rnd = Random(System.nanoTime())
    private var poolList: List<QuizAyah> = emptyList()
    private val recent = ArrayDeque<Int>()

    init {
        viewModelScope.launch {
            _ui.update { it.copy(surahs = container.quranDb.surahs()) }
            setPool(0)
        }
    }

    /** 0 — yodlangan betlar, 1 — 30-juz, 2 — butun Qur'on. */
    fun setPool(pool: Int) {
        viewModelScope.launch {
            val index = container.quranDb.ayahIndex()
            val memorized = if (pool == 0) {
                container.hifz.pages.first().filterValues { it.status == HifzStatus.MEMORIZED }.keys
            } else {
                emptySet()
            }
            val juz30 = QuranLayout.pageRangeOfJuz(30)
            poolList = index.filter { a ->
                when (pool) {
                    0 -> a.page in memorized
                    1 -> a.page in juz30
                    else -> true
                }
            }.map { QuizAyah(it.id, it.surah, it.ayah, it.page) }
            _ui.update { it.copy(loading = false, pool = pool, poolSize = poolList.size, correct = 0, answered = 0) }
            next()
        }
    }

    fun setMode(mode: Int) {
        _ui.update { it.copy(mode = mode) }
        next()
    }

    fun next() {
        viewModelScope.launch {
            val q = Quiz.pick(poolList, recent, rnd)
            if (q == null) {
                _ui.update { it.copy(ayah = null) }
                return@launch
            }
            recent.addLast(q.id)
            while (recent.size > 30) recent.removeAt(0)
            // Shu oyat va (qisqa bo'lsa) shu suradagi keyingi 1-2 oyat — javobda davomi ko'rinsin
            val run = container.quranDb.ayahRange(q.id, q.id + 2).filter { it.surah == q.surah }
            val a = run.firstOrNull() ?: return@launch
            val words = a.textNoNumber.split(' ').filter { it.isNotBlank() }
            val hint = words.take(Quiz.hintWords(words.size)).joinToString(" ")
            val take = Quiz.continuationCount(run.map { r -> r.textNoNumber.split(' ').count { w -> w.isNotBlank() } })
            val answer = run.take(take.coerceAtLeast(1)).joinToString(" ") { it.text }
            val sq = Quiz.surahQuestion(q, poolList.map { it.surah }.distinct(), rnd)
            _ui.update { it.copy(ayah = a, hint = hint, answer = answer, revealed = false, options = sq.options, chosen = 0) }
        }
    }

    fun reveal() = _ui.update { it.copy(revealed = true) }

    fun selfGrade(knew: Boolean) {
        _ui.update { it.copy(correct = it.correct + if (knew) 1 else 0, answered = it.answered + 1) }
        next()
    }

    fun choose(surah: Int) {
        val s = _ui.value
        if (s.chosen != 0 || s.ayah == null) return
        val ok = surah == s.ayah.surah
        _ui.update { it.copy(chosen = surah, correct = it.correct + if (ok) 1 else 0, answered = it.answered + 1) }
    }
}

@Composable
fun QuizScreen(onBack: () -> Unit, openMap: () -> Unit, openReader: (page: Int, ayah: Int) -> Unit) {
    val vm = appViewModel { QuizViewModel(it) }
    val s by vm.ui.collectAsStateWithLifecycle()
    val c = Sahifa.colors
    Column(Modifier.fillMaxSize()) {
        PaperTopBar(
            title = stringResource(R.string.quiz_title),
            subtitle = stringResource(R.string.quiz_score, s.correct, s.answered),
            onBack = onBack
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Segmented(listOf(stringResource(R.string.quiz_mode_continue), stringResource(R.string.quiz_mode_surah)), s.mode, vm::setMode)
            Spacer(Modifier.height(10.dp))
            Segmented(
                listOf(stringResource(R.string.quiz_pool_memorized), stringResource(R.string.quiz_pool_juz30), stringResource(R.string.quiz_pool_all)),
                s.pool, vm::setPool
            )
            Spacer(Modifier.height(16.dp))
            val a = s.ayah
            if (!s.loading && a == null) {
                EmptyState(
                    R.drawable.ic_hifz, stringResource(R.string.quiz_empty_title), text = stringResource(R.string.quiz_empty_text),
                    action = stringResource(R.string.hifz_map), onAction = openMap
                )
                return@Column
            }
            if (a == null) return@Column
            val surahName = s.surahs.getOrNull(a.surah - 1)?.nameUz ?: ""
            SCard(Modifier.fillMaxWidth()) {
                if (s.mode == 0) {
                    Text(stringResource(R.string.quiz_continue_q), style = Sahifa.type.label, color = c.inkSoft)
                    Spacer(Modifier.height(10.dp))
                    QuranText(
                        if (s.revealed) s.answer else s.hint + " …",
                        Sahifa.type.body.copy(fontFamily = QuranFont, fontSize = 27.sp, lineHeight = 50.sp, textDirection = TextDirection.Rtl),
                        c.ink, Modifier.fillMaxWidth(), textAlign = TextAlign.Right
                    )
                    if (s.revealed) {
                        Spacer(Modifier.height(10.dp))
                        Text(stringResource(R.string.search_ayah_ref, a.surah, a.ayah, a.page) + " · " + surahName, style = Sahifa.type.label, color = c.accent)
                    }
                } else {
                    Text(stringResource(R.string.quiz_surah_q), style = Sahifa.type.label, color = c.inkSoft)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        a.textNoNumber,
                        style = Sahifa.type.body.copy(fontFamily = QuranFont, fontSize = 25.sp, lineHeight = 46.sp, textDirection = TextDirection.Rtl),
                        color = c.ink, textAlign = TextAlign.Right, modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            if (s.mode == 0) {
                if (!s.revealed) {
                    PrimaryButton(stringResource(R.string.quiz_reveal), vm::reveal, Modifier.fillMaxWidth(), icon = R.drawable.ic_eye)
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrimaryButton(stringResource(R.string.quiz_knew), { vm.selfGrade(true) }, Modifier.weight(1f), icon = R.drawable.ic_check)
                        SecondaryButton(stringResource(R.string.quiz_didnt), { vm.selfGrade(false) }, Modifier.weight(1f), icon = R.drawable.ic_undo)
                    }
                    TextAction(stringResource(R.string.action_open_in_mushaf), { openReader(a.page, a.id) }, Modifier.align(Alignment.CenterHorizontally))
                }
            } else {
                for (opt in s.options) {
                    val name = s.surahs.getOrNull(opt - 1)?.nameUz ?: opt.toString()
                    val isAnswer = opt == a.surah
                    val chosen = s.chosen != 0
                    val bg = when {
                        chosen && isAnswer -> c.doneTint
                        chosen && opt == s.chosen -> c.ribbonTint
                        else -> c.card
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .heightIn(min = 58.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(bg)
                            .border(1.dp, c.line, RoundedCornerShape(16.dp))
                            .clickable(enabled = !chosen) { vm.choose(opt) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.surah_num_name, opt, name), style = Sahifa.type.bodyStrong, color = c.ink, modifier = Modifier.weight(1f))
                        if (chosen && isAnswer) {
                            SIcon(R.drawable.ic_check_circle, tint = c.done)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.quiz_right), style = Sahifa.type.small, color = c.done)
                        } else if (chosen && opt == s.chosen) {
                            SIcon(R.drawable.ic_close, tint = c.error)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.quiz_wrong), style = Sahifa.type.small, color = c.error)
                        }
                    }
                }
                if (s.chosen != 0) {
                    Spacer(Modifier.height(8.dp))
                    PrimaryButton(stringResource(R.string.action_next), vm::next, Modifier.fillMaxWidth(), icon = R.drawable.ic_forward)
                }
            }
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.quiz_pool_size, s.poolSize), style = Sahifa.type.small, color = c.inkSoft)
            Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars).height(12.dp))
        }
    }
}
