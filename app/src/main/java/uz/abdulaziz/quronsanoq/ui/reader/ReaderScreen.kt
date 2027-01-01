package uz.abdulaziz.quronsanoq.ui.reader

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uz.abdulaziz.quronsanoq.LocalSnackbar
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.ui.kit.rememberLoaded
import uz.abdulaziz.quronsanoq.ui.mushaf.QuranText
import uz.abdulaziz.quronsanoq.audio.AudioStatus
import uz.abdulaziz.quronsanoq.data.mushaf.Ayah
import uz.abdulaziz.quronsanoq.data.mushaf.FontPackState
import uz.abdulaziz.quronsanoq.data.mushaf.MushafPageData
import uz.abdulaziz.quronsanoq.engine.HifzStatus
import uz.abdulaziz.quronsanoq.ui.components.appViewModel
import uz.abdulaziz.quronsanoq.ui.mushaf.HideState
import uz.abdulaziz.quronsanoq.ui.mushaf.MushafFont
import uz.abdulaziz.quronsanoq.ui.mushaf.MushafPage
import uz.abdulaziz.quronsanoq.ui.theme.PageColors
import uz.abdulaziz.quronsanoq.ui.theme.QuranFont
import uz.abdulaziz.quronsanoq.ui.theme.Sahifa
import uz.abdulaziz.quronsanoq.ui.theme.SerifFont
import uz.abdulaziz.quronsanoq.ui.theme.pageColors

@Composable
fun ReaderScreen(initialPage: Int, initialAyah: Int, startHidden: Boolean, onBack: () -> Unit) {
    val vm = appViewModel(key = "reader-$initialPage-$initialAyah-$startHidden") { ReaderViewModel(it, initialPage, startHidden) }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val audio by vm.audio.collectAsStateWithLifecycle()
    val hideMode by vm.hideMode.collectAsStateWithLifecycle()
    val hide by vm.hide.collectAsStateWithLifecycle()
    val fontPack by vm.fontPack.collectAsStateWithLifecycle()
    val settings = ui.settings
    val meta = ui.meta
    val colors = pageColors(settings?.readerTheme ?: 0, Sahifa.colors)
    val pager = rememberPagerState(initialPage = vm.startPage - 1) { 604 }
    // Quran for Android'dagidek: bet to'liq ekranda, tugmalar bir bosishda chiqadi. Birinchi ochilishda
    // tugmalar bir necha soniya ko'rinib turadi (qayerdaligini bilish uchun), keyin o'zi yashirinadi.
    var overlay by rememberSaveable { mutableStateOf(true) }
    var touched by remember { mutableStateOf(false) }
    var showFontBanner by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        vm.autoDownloadFonts()
        kotlinx.coroutines.delay(3500)
        if (!touched && !hideMode) overlay = false
    }
    var translation by rememberSaveable { mutableStateOf(false) }
    var highlight by rememberSaveable { mutableIntStateOf(initialAyah) }
    var sheetAyah by remember { mutableStateOf<Ayah?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showHifz by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    val undo = stringResource(R.string.action_undo)
    val msgPageSaved = stringResource(R.string.bookmark_page_saved)
    val msgRemoved = stringResource(R.string.bookmark_removed)
    val msgSaved = stringResource(R.string.saved)

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> vm.onResume()
                Lifecycle.Event.ON_PAUSE -> vm.onPause()
                else -> Unit
            }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    val view = LocalView.current
    DisposableEffect(settings?.keepScreenOn) {
        view.keepScreenOn = settings?.keepScreenOn ?: true
        onDispose { view.keepScreenOn = false }
    }
    val activity = LocalContext.current as? Activity
    DisposableEffect(overlay, colors.dark) {
        val window = activity?.window
        val ctrl = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        ctrl?.isAppearanceLightStatusBars = !colors.dark
        ctrl?.isAppearanceLightNavigationBars = !colors.dark
        if (overlay) {
            ctrl?.show(WindowInsetsCompat.Type.systemBars())
        } else {
            ctrl?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            ctrl?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            ctrl?.show(WindowInsetsCompat.Type.systemBars())
            ctrl?.isAppearanceLightStatusBars = false
        }
    }
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.collect { vm.onPageVisible(it + 1) }
    }
    // Tinglanayotgan oyat boshqa betga o'tsa, mushaf ham o'sha betga o'tadi.
    LaunchedEffect(audio.ayahId, audio.active) {
        if (!audio.active || audio.ayahId <= 0) return@LaunchedEffect
        val a = vm.ayah(audio.ayahId) ?: return@LaunchedEffect
        if (a.page != pager.currentPage + 1 && !pager.isScrollInProgress) pager.animateScrollToPage(a.page - 1)
    }

    val currentPage = pager.currentPage + 1
    val showMessage: (String, (suspend () -> Unit)?) -> Unit = { msg, undoAction ->
        scope.launch {
            val r = snackbar.showSnackbar(msg, if (undoAction != null) undo else null, duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) undoAction?.invoke()
        }
    }

    Box(Modifier.fillMaxSize().background(colors.paper)) {
        if (settings != null && meta != null) {
            HorizontalPager(
                state = pager,
                reverseLayout = true,
                beyondViewportPageCount = 1,
                key = { it },
                modifier = Modifier.fillMaxSize()
            ) { index ->
                val p = index + 1
                val data by rememberLoaded<MushafPageData?>(null, p) { vm.page(p) }
                val pageData = data
                Column(Modifier.fillMaxSize().padding(WindowInsets.statusBars.asPaddingValues()).padding(WindowInsets.navigationBars.asPaddingValues())) {
                    PageLabels(pageData, ui, colors)
                    if (!translation && showFontBanner && fontPack !is FontPackState.Installed && settings.useV1Font) {
                        FontBanner(fontPack, colors, onDownload = vm::downloadFonts, onLater = { showFontBanner = false })
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (pageData == null) return@Box
                        if (translation) {
                            TranslationPage(pageData, ui, colors, highlight, onAyah = { a ->
                                highlight = a.id
                                sheetAyah = a
                            })
                        } else {
                            val usePrint = settings.useV1Font && fontPack is FontPackState.Installed
                            val family = remember(p, usePrint) { if (usePrint) vm.typeface(p)?.let { FontFamily(it) } else null }
                            val basmalaFamily = remember(usePrint) { if (usePrint) vm.typeface(1)?.let { FontFamily(it) } else null }
                            MushafPage(
                                data = pageData,
                                meta = meta,
                                font = family?.let { MushafFont.Print(it, basmalaFamily) } ?: MushafFont.Hafs,
                                colors = colors,
                                modifier = Modifier.fillMaxSize(),
                                selectedAyah = highlight,
                                playingAyah = if (audio.active) audio.ayahId else 0,
                                hide = if (hideMode) hide[p] ?: HideState() else null,
                                bookmarked = p in ui.bookmarkedPages,
                                onTap = { box ->
                                    touched = true
                                    vm.interact()
                                    val hs = hide[p] ?: HideState()
                                    if (hideMode && box != null && !box.isEnd && box.index !in hs.revealed && box.ayahId !in hs.revealedAyahs) {
                                        vm.revealWord(p, box.index)
                                    } else {
                                        if (highlight != 0) highlight = 0 else overlay = !overlay
                                    }
                                },
                                onLongPress = { box ->
                                    vm.interact()
                                    if (hideMode) {
                                        vm.revealAyah(p, box.ayahId)
                                    } else {
                                        highlight = box.ayahId
                                        scope.launch { sheetAyah = vm.ayah(box.ayahId) }
                                    }
                                }
                            )
                        }
                    }
                    Text(
                        p.toString(),
                        style = Sahifa.type.label.copy(fontFamily = SerifFont),
                        color = colors.soft,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            overlay, Modifier.align(Alignment.TopCenter),
            enter = slideInVertically { -it } + fadeIn(), exit = slideOutVertically { -it } + fadeOut()
        ) {
            ReaderTopBar(
                ui = ui, page = currentPage, colors = colors, translation = translation, hideMode = hideMode,
                bookmarked = currentPage in ui.bookmarkedPages,
                onBack = onBack,
                onTranslation = { translation = !translation },
                onHide = { vm.setHideMode(!hideMode) },
                onBookmark = {
                    vm.togglePageBookmark(currentPage) { saved, undoAction -> showMessage(if (saved) msgPageSaved else msgRemoved, undoAction) }
                },
                onSettings = { showSettings = true }
            )
        }

        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
            AnimatedVisibility(audio.active || audio.status == AudioStatus.ERROR, enter = fadeIn(), exit = fadeOut()) {
                AudioBar(audio, ui, onToggle = vm::toggleAudio, onNext = vm::nextAudio, onPrev = vm::prevAudio, onStop = vm::stopAudio)
            }
            val pageData by rememberLoaded<MushafPageData?>(null, currentPage) { vm.page(currentPage) }
            if (hideMode && !translation) {
                val data = pageData
                if (data != null) {
                    HidePanel(
                        data = data,
                        state = hide[currentPage],
                        allRevealed = vm.allRevealed(data, hide[currentPage]),
                        onNextWord = { vm.revealNext(data) },
                        onNextAyah = { vm.revealNextAyah(data) },
                        onAll = { vm.revealAll(data) },
                        onAgain = { vm.hideAgain(currentPage) },
                        onClose = { vm.setHideMode(false) },
                        onRate = { r ->
                            vm.rate(currentPage, r) { undoAction -> showMessage(msgSaved, undoAction) }
                            vm.hideAgain(currentPage)
                        }
                    )
                }
            } else {
                AnimatedVisibility(overlay, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
                    ReaderBottomBar(
                        page = currentPage,
                        ui = ui,
                        colors = colors,
                        onRead = { vm.readPage(currentPage) },
                        onPlay = { pageData?.let { vm.playPage(it) } },
                        onHifz = { showHifz = true },
                        onSeek = { target -> scope.launch { pager.scrollToPage(target - 1) } }
                    )
                }
            }
        }
    }

    sheetAyah?.let { a ->
        AyahSheet(
            ayah = a,
            ui = ui,
            onDismiss = {
                sheetAyah = null
                highlight = 0
            },
            onSave = { note ->
                vm.saveAyah(a, note)
                showMessage(msgSaved, null)
            },
            onDelete = {
                vm.deleteAyahBookmark(a) { undoAction -> showMessage(msgRemoved, undoAction) }
            },
            onPlay = {
                vm.playFrom(a)
                sheetAyah = null
            },
            onRepeat = { times ->
                vm.repeatAyah(a, times)
                sheetAyah = null
            },
            onTest = {
                sheetAyah = null
                vm.setHideMode(true)
            }
        )
    }
    if (showSettings && settings != null) {
        ReaderSettingsSheet(
            settings = settings,
            fontPack = fontPack,
            onDismiss = { showSettings = false },
            onTheme = vm::setReaderTheme,
            onUseV1 = vm::setUseV1,
            onKeepOn = vm::setKeepScreenOn,
            onDownload = vm::downloadFonts,
            onCancel = vm::cancelFonts,
            onReciter = vm::setReciter,
            onRepeats = vm::setRepeats
        )
    }
    if (showHifz) {
        val current = ui.hifz[currentPage]
        HifzStatusSheet(
            page = currentPage,
            status = current?.status ?: HifzStatus.NONE,
            weak = current?.weak ?: false,
            onDismiss = { showHifz = false },
            onStatus = { st ->
                vm.setHifz(currentPage, st) { undoAction -> showMessage(msgSaved, undoAction) }
                showHifz = false
            },
            onTest = {
                showHifz = false
                vm.setHideMode(true)
            }
        )
    }
}

@Composable
private fun PageLabels(data: MushafPageData?, ui: ReaderUi, colors: PageColors) {
    // Quran for Android'dagidek: chapda sura nomi, o'ngda juz — mayda, xira
    Row(Modifier.fillMaxWidth().height(30.dp).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        if (data == null) return@Row
        val names = data.surahIds.mapNotNull { ui.surahs.getOrNull(it - 1)?.nameUz }
        Text(
            if (names.isEmpty()) "" else stringResource(R.string.surah_of, names.joinToString(" · ")),
            style = Sahifa.type.small, color = colors.soft, maxLines = 1, modifier = Modifier.weight(1f)
        )
        Text(stringResource(R.string.juz_n, data.juz), style = Sahifa.type.small, color = colors.soft, maxLines = 1)
    }
}

@Composable
internal fun FontBanner(state: FontPackState, colors: PageColors, onDownload: () -> Unit, onLater: () -> Unit) {
    // Matn to'liq enda, tugmalar alohida qatorda — kichik ekran va katta yozuvda ham sinmaydi
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            .background(colors.markerFill, androidx.compose.foundation.shape.RoundedCornerShape(14.dp))
            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 2.dp)
    ) {
        val fraction = when (state) {
            is FontPackState.Downloading -> state.fraction
            is FontPackState.Installing -> state.fraction
            else -> null
        }
        if (fraction != null) {
            Text(
                stringResource(R.string.font_banner_progress, (fraction * 100).toInt()),
                style = Sahifa.type.label, color = colors.ink, modifier = Modifier.padding(end = 8.dp)
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                uz.abdulaziz.quronsanoq.ui.kit.LinearMeter(fraction, Modifier.weight(1f).padding(end = 4.dp), color = colors.marker)
                uz.abdulaziz.quronsanoq.ui.kit.TextAction(stringResource(R.string.font_banner_hide), onLater, color = colors.soft)
            }
        } else {
            val failed = state as? FontPackState.Failed
            Text(stringResource(R.string.font_banner_title), style = Sahifa.type.label, color = colors.ink)
            Text(
                stringResource(
                    when (failed?.reason) {
                        FontPackState.Reason.NETWORK -> R.string.font_pack_fail_network
                        FontPackState.Reason.CHECKSUM -> R.string.font_pack_fail_checksum
                        FontPackState.Reason.STORAGE -> R.string.font_pack_fail_storage
                        null -> R.string.font_banner_sub
                    }
                ),
                style = Sahifa.type.small, color = colors.soft, modifier = Modifier.padding(top = 2.dp, end = 8.dp)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                uz.abdulaziz.quronsanoq.ui.kit.TextAction(stringResource(R.string.font_banner_later), onLater, color = colors.soft)
                uz.abdulaziz.quronsanoq.ui.kit.TextAction(
                    stringResource(if (failed != null) R.string.action_retry else R.string.font_pack_download),
                    onDownload, color = colors.marker
                )
            }
        }
    }
}

@Composable
private fun TranslationPage(data: MushafPageData, ui: ReaderUi, colors: PageColors, highlight: Int, onAyah: (Ayah) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 140.dp)) {
        items(data.ayahs.filter { it.page == data.page || it.pageEnd == data.page }, key = { it.id }) { a ->
            val bg = if (a.id == highlight) colors.highlight else colors.paper
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(bg)
                    .clickable { onAyah(a) }
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                val sName = ui.surahs.getOrNull(a.surah - 1)?.nameUz ?: ""
                Text(stringResource(R.string.ayah_ref, sName, a.surah, a.ayah), style = Sahifa.type.small, color = colors.soft)
                Spacer(Modifier.height(6.dp))
                QuranText(
                    a.text,
                    Sahifa.type.body.copy(fontFamily = QuranFont, fontSize = 25.sp, lineHeight = 46.sp, textDirection = TextDirection.Rtl),
                    colors.ink, Modifier.fillMaxWidth(), textAlign = TextAlign.Right
                )
                Spacer(Modifier.height(8.dp))
                Text(a.uz, style = Sahifa.type.body, color = colors.ink)
            }
        }
    }
}
