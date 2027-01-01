package uz.abdulaziz.quronsanoq.ui.reader

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.ui.mushaf.QuranText
import uz.abdulaziz.quronsanoq.audio.AudioState
import uz.abdulaziz.quronsanoq.audio.AudioStatus
import uz.abdulaziz.quronsanoq.data.AppSettings
import uz.abdulaziz.quronsanoq.data.mushaf.Ayah
import uz.abdulaziz.quronsanoq.data.mushaf.FontPackState
import uz.abdulaziz.quronsanoq.data.mushaf.MushafPageData
import uz.abdulaziz.quronsanoq.engine.AudioPlan
import uz.abdulaziz.quronsanoq.engine.HifzRating
import uz.abdulaziz.quronsanoq.engine.HifzStatus
import uz.abdulaziz.quronsanoq.ui.kit.FitText
import uz.abdulaziz.quronsanoq.ui.kit.IconAction
import uz.abdulaziz.quronsanoq.ui.kit.LinearMeter
import uz.abdulaziz.quronsanoq.ui.kit.PrimaryButton
import uz.abdulaziz.quronsanoq.ui.kit.Ribbon
import uz.abdulaziz.quronsanoq.ui.kit.SChip
import uz.abdulaziz.quronsanoq.ui.kit.SDivider
import uz.abdulaziz.quronsanoq.ui.kit.SIcon
import uz.abdulaziz.quronsanoq.ui.kit.SRow
import uz.abdulaziz.quronsanoq.ui.kit.SSwitchRow
import uz.abdulaziz.quronsanoq.ui.kit.SahifaSheet
import uz.abdulaziz.quronsanoq.ui.kit.SecondaryButton
import uz.abdulaziz.quronsanoq.ui.kit.Segmented
import uz.abdulaziz.quronsanoq.ui.kit.StatusTag
import uz.abdulaziz.quronsanoq.ui.kit.Stepper
import uz.abdulaziz.quronsanoq.ui.kit.TextAction
import uz.abdulaziz.quronsanoq.ui.mushaf.HideState
import uz.abdulaziz.quronsanoq.ui.theme.PageColors
import uz.abdulaziz.quronsanoq.ui.theme.QuranFont
import uz.abdulaziz.quronsanoq.ui.theme.Sahifa

@Composable
fun ReaderTopBar(
    ui: ReaderUi,
    page: Int,
    colors: PageColors,
    translation: Boolean,
    hideMode: Boolean,
    bookmarked: Boolean,
    onBack: () -> Unit,
    onTranslation: () -> Unit,
    onHide: () -> Unit,
    onBookmark: () -> Unit,
    onSettings: () -> Unit
) {
    val c = Sahifa.colors
    val bar = if (colors.dark) c.coverDeep else c.cover
    Column(Modifier.fillMaxWidth().background(bar).windowInsetsPadding(WindowInsets.statusBars)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconAction(R.drawable.ic_back, stringResource(R.string.cd_back), onBack, tint = c.onCover)
            BoxWithConstraints(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                val count = ui.counts[page] ?: 0
                val target = ui.settings?.targetCount ?: 20
                // Tor joyda (kichik ekran, katta yozuv) "O'qildi:" so'zisiz qisqa shakl
                val countText = if (maxWidth < 120.dp) {
                    stringResource(R.string.reader_count_short, count, target)
                } else {
                    stringResource(R.string.reader_count, count, target)
                }
                Column {
                    FitText(stringResource(R.string.page_n, page), Sahifa.type.name, c.onCover, minScale = 0.7f)
                    FitText(countText, Sahifa.type.small, c.goldBright, minScale = 0.75f)
                }
            }
            IconAction(R.drawable.ic_translate, stringResource(R.string.reader_translation), onTranslation, tint = if (translation) c.goldBright else c.onCover)
            IconAction(if (hideMode) R.drawable.ic_eye_off else R.drawable.ic_eye, stringResource(R.string.reader_hide), onHide, tint = if (hideMode) c.goldBright else c.onCover)
            IconAction(if (bookmarked) R.drawable.ic_bookmark_on else R.drawable.ic_bookmark, stringResource(R.string.reader_bookmark), onBookmark, tint = if (bookmarked) c.ribbon else c.onCover)
            IconAction(R.drawable.ic_sliders, stringResource(R.string.reader_settings), onSettings, tint = c.onCover)
        }
    }
}

@Composable
fun ReaderBottomBar(
    page: Int,
    ui: ReaderUi,
    colors: PageColors,
    onRead: () -> Unit,
    onPlay: () -> Unit,
    onHifz: () -> Unit,
    onSeek: (Int) -> Unit
) {
    val c = Sahifa.colors
    val bar = if (colors.dark) c.coverDeep else c.cover
    var drag by remember(page) { mutableFloatStateOf(page.toFloat()) }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
            .background(bar)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        // Mushafda betlar o'ngdan chapga: slayder ham shunday.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Slider(
                value = drag,
                onValueChange = { drag = it },
                onValueChangeFinished = { onSeek(drag.toInt().coerceIn(1, 604)) },
                valueRange = 1f..604f,
                colors = SliderDefaults.colors(thumbColor = c.goldBright, activeTrackColor = c.goldBright, inactiveTrackColor = c.onCoverSoft.copy(alpha = 0.35f))
            )
        }
        val hp = ui.hifz[page]
        val status: @Composable () -> Unit = {
            Box(Modifier.clip(CircleShape).clickable(onClick = onHifz)) {
                StatusTag(hp?.status ?: HifzStatus.NONE, hp?.weak ?: false)
            }
        }
        val listen: @Composable () -> Unit = {
            IconAction(R.drawable.ic_headphones, stringResource(R.string.reader_listen), onPlay, tint = c.onCover, background = c.coverDeep)
        }
        val read: @Composable (Modifier) -> Unit = { m ->
            PrimaryButton(
                text = stringResource(R.string.reader_read_plus),
                onClick = onRead,
                modifier = m,
                icon = R.drawable.ic_check,
                container = c.goldBright,
                content = c.coverDeep
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth < 340.dp) {
                // Tor ekran: holat va tinglash tepada, asosiy tugma butun eniga — hech biri qisilmaydi
                Column {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { status() }
                        listen()
                    }
                    Spacer(Modifier.height(8.dp))
                    read(Modifier.fillMaxWidth())
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) { status() }
                    Spacer(Modifier.width(8.dp))
                    listen()
                    Spacer(Modifier.width(10.dp))
                    read(Modifier)
                }
            }
        }
    }
}

@Composable
fun AudioBar(audio: AudioState, ui: ReaderUi, onToggle: () -> Unit, onNext: () -> Unit, onPrev: () -> Unit, onStop: () -> Unit) {
    val c = Sahifa.colors
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(c.coverDeep)
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            val name = ui.surahs.getOrNull(audio.surah - 1)?.nameUz ?: ""
            val title = when {
                audio.status == AudioStatus.ERROR && audio.offline -> stringResource(R.string.audio_offline)
                audio.status == AudioStatus.ERROR -> stringResource(R.string.audio_error)
                audio.ayah == 0 -> stringResource(R.string.audio_basmala, name)
                else -> stringResource(R.string.ayah_ref, name, audio.surah, audio.ayah)
            }
            Text(title, style = Sahifa.type.label.copy(fontWeight = FontWeight.Bold), color = c.onCover, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = buildString {
                append(AudioPlan.reciter(audio.reciterId).nameUz)
                if (audio.ayahRepeat > 1) append(" · ").append(audio.repeat).append('/').append(audio.ayahRepeat)
                if (audio.rangeRepeat > 1) append(" · ↻").append(audio.round).append('/').append(audio.rangeRepeat)
            }
            Text(
                if (audio.status == AudioStatus.LOADING) stringResource(R.string.audio_loading) else sub,
                style = Sahifa.type.small, color = c.onCoverSoft, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
        }
        IconAction(R.drawable.ic_prev, stringResource(R.string.audio_prev), onPrev, tint = c.onCover, size = 44.dp)
        IconAction(
            if (audio.status == AudioStatus.PLAYING || audio.status == AudioStatus.LOADING) R.drawable.ic_pause else R.drawable.ic_play,
            stringResource(R.string.audio_play), onToggle, tint = c.coverDeep, background = c.goldBright, size = 48.dp
        )
        IconAction(R.drawable.ic_next, stringResource(R.string.audio_next), onNext, tint = c.onCover, size = 44.dp)
        IconAction(R.drawable.ic_stop, stringResource(R.string.audio_stop), onStop, tint = c.onCoverSoft, size = 44.dp)
    }
}

@Composable
fun HidePanel(
    data: MushafPageData,
    state: HideState?,
    allRevealed: Boolean,
    onNextWord: () -> Unit,
    onNextAyah: () -> Unit,
    onAll: () -> Unit,
    onAgain: () -> Unit,
    onClose: () -> Unit,
    onRate: (HifzRating) -> Unit
) {
    val c = Sahifa.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
            .background(c.card)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        val total = data.lines.sumOf { l -> l.words.count { !it.isEnd } }
        val shown = if (state == null) 0 else {
            var i = 0
            var n = 0
            for (l in data.lines) {
                if (l.kind != 0) continue
                for (w in l.words) {
                    if (!w.isEnd && (i in state.revealed || w.ayahId in state.revealedAyahs)) n++
                    i++
                }
            }
            n
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            SIcon(R.drawable.ic_eye_off, tint = c.accent, size = 22.dp)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.hide_title), style = Sahifa.type.name, color = c.ink, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.hide_progress, shown, total), style = Sahifa.type.label, color = c.inkSoft)
            IconAction(R.drawable.ic_close, stringResource(R.string.action_close), onClose, tint = c.inkSoft, size = 44.dp)
        }
        LinearMeter(if (total > 0) shown.toFloat() / total else 0f, Modifier.padding(vertical = 8.dp))
        if (!allRevealed) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PrimaryButton(stringResource(R.string.hide_next_word), onNextWord, Modifier.weight(1f), icon = R.drawable.ic_tap)
                SecondaryButton(stringResource(R.string.hide_next_ayah), onNextAyah)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextAction(stringResource(R.string.hide_show_all), onAll, color = c.inkSoft)
            }
        } else {
            Text(stringResource(R.string.hide_rate_q), style = Sahifa.type.bodyStrong, color = c.ink, modifier = Modifier.padding(bottom = 8.dp))
            RatingRow(onRate)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextAction(stringResource(R.string.hide_again), onAgain, color = c.inkSoft)
            }
        }
    }
}

@Composable
fun RatingRow(onRate: (HifzRating) -> Unit) {
    val c = Sahifa.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        RateButton(stringResource(R.string.rate_easy), R.drawable.ic_sparkle, c.done, c.doneTint, Modifier.weight(1f)) { onRate(HifzRating.EASY) }
        RateButton(stringResource(R.string.rate_good), R.drawable.ic_check_circle, c.accent, c.accentTint, Modifier.weight(1f)) { onRate(HifzRating.GOOD) }
        RateButton(stringResource(R.string.rate_hard), R.drawable.ic_warning, c.weak, c.weakTint, Modifier.weight(1f)) { onRate(HifzRating.HARD) }
        RateButton(stringResource(R.string.rate_forgot), R.drawable.ic_undo, c.error, c.ribbonTint, Modifier.weight(1f)) { onRate(HifzRating.FORGOT) }
    }
}

@Composable
private fun RateButton(label: String, icon: Int, fg: androidx.compose.ui.graphics.Color, bg: androidx.compose.ui.graphics.Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier
            .heightIn(min = 64.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        SIcon(icon, tint = fg, size = 22.dp)
        Spacer(Modifier.height(4.dp))
        Text(label, style = Sahifa.type.small.copy(fontWeight = FontWeight.Bold), color = fg, maxLines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AyahSheet(
    ayah: Ayah,
    ui: ReaderUi,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
    onDelete: () -> Unit,
    onPlay: () -> Unit,
    onRepeat: (Int) -> Unit,
    onTest: () -> Unit
) {
    val c = Sahifa.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val existing = ui.ayahBookmarks[ui.ayahKey(ayah.surah, ayah.ayah)]
    val name = ui.surahs.getOrNull(ayah.surah - 1)?.nameUz ?: ""
    var note by rememberSaveable(ayah.id) { mutableStateOf(existing?.note ?: "") }
    var editing by rememberSaveable(ayah.id) { mutableStateOf(false) }
    var repeatOpen by rememberSaveable(ayah.id) { mutableStateOf(false) }
    val ref = stringResource(R.string.ayah_ref, name, ayah.surah, ayah.ayah)
    val shareText = "${ayah.text}\n\n${ayah.uz}\n\n$ref"
    val copiedMsg = stringResource(R.string.copied)
    val shareTitle = stringResource(R.string.action_share)

    SahifaSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(ref, style = Sahifa.type.heading, color = c.ink)
                    Text(stringResource(R.string.page_juz, ayah.page, ayah.juz), style = Sahifa.type.label, color = c.inkSoft)
                }
                if (existing != null) Ribbon(width = 16.dp, height = 28.dp)
            }
            Spacer(Modifier.height(12.dp))
            QuranText(
                ayah.text,
                Sahifa.type.body.copy(fontFamily = QuranFont, fontSize = 26.sp, lineHeight = 48.sp, textDirection = TextDirection.Rtl),
                c.ink, Modifier.fillMaxWidth(), textAlign = TextAlign.Right
            )
            Spacer(Modifier.height(10.dp))
            Text(ayah.uz, style = Sahifa.type.body, color = c.ink)
            Text(stringResource(R.string.translation_credit), style = Sahifa.type.small, color = c.inkSoft, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(14.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SChip(
                    stringResource(if (existing != null) R.string.action_saved else R.string.action_save),
                    selected = existing != null,
                    icon = if (existing != null) R.drawable.ic_bookmark_on else R.drawable.ic_bookmark,
                    onClick = { if (existing != null) onDelete() else onSave(note) }
                )
                SChip(stringResource(R.string.action_note), selected = editing, icon = R.drawable.ic_note, onClick = { editing = !editing })
                SChip(stringResource(R.string.reader_listen), selected = false, icon = R.drawable.ic_play, onClick = onPlay)
                SChip(stringResource(R.string.action_repeat), selected = repeatOpen, icon = R.drawable.ic_repeat, onClick = { repeatOpen = !repeatOpen })
                SChip(stringResource(R.string.action_copy), selected = false, icon = R.drawable.ic_copy, onClick = {
                    clipboard.setText(AnnotatedString(shareText))
                    android.widget.Toast.makeText(context, copiedMsg, android.widget.Toast.LENGTH_SHORT).show()
                })
                SChip(shareTitle, selected = false, icon = R.drawable.ic_share, onClick = {
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareText)
                    context.startActivity(Intent.createChooser(send, shareTitle))
                })
                SChip(stringResource(R.string.reader_hide), selected = false, icon = R.drawable.ic_eye_off, onClick = onTest)
            }
            if (repeatOpen) {
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.repeat_times_q), style = Sahifa.type.bodyStrong, color = c.ink)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (n in listOf(3, 5, 7, 10)) SChip(stringResource(R.string.times_n, n), selected = false, onClick = { onRepeat(n) })
                }
            }
            if (editing) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(500) },
                    label = { Text(stringResource(R.string.note_label)) },
                    minLines = 2,
                    textStyle = Sahifa.type.body,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = c.accent, focusedLabelColor = c.accent, cursorColor = c.accent)
                )
                Spacer(Modifier.height(8.dp))
                PrimaryButton(stringResource(R.string.action_save), {
                    onSave(note)
                    editing = false
                }, Modifier.fillMaxWidth(), icon = R.drawable.ic_check)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun ReaderSettingsSheet(
    settings: AppSettings,
    fontPack: FontPackState,
    onDismiss: () -> Unit,
    onTheme: (Int) -> Unit,
    onUseV1: (Boolean) -> Unit,
    onKeepOn: (Boolean) -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onReciter: (String) -> Unit,
    onRepeats: (Int, Int) -> Unit
) {
    val c = Sahifa.colors
    var reciters by rememberSaveable { mutableStateOf(false) }
    SahifaSheet(onDismiss) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(stringResource(R.string.reader_settings), style = Sahifa.type.heading, color = c.ink, modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(12.dp))
            Segmented(
                listOf(stringResource(R.string.reader_theme_day), stringResource(R.string.reader_theme_sepia), stringResource(R.string.reader_theme_night)),
                settings.readerTheme, onTheme, Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(8.dp))
            FontPackBlock(fontPack, settings.useV1Font, onUseV1, onDownload, onCancel)
            SDivider()
            SSwitchRow(stringResource(R.string.reader_keep_on), settings.keepScreenOn, onKeepOn)
            SDivider()
            SRow(
                title = stringResource(R.string.reciter),
                subtitle = AudioPlan.reciter(settings.reciterId).nameUz,
                titleStyle = Sahifa.type.bodyStrong,
                trailing = { SIcon(if (reciters) R.drawable.ic_chevron_down else R.drawable.ic_chevron, tint = c.inkSoft) },
                onClick = { reciters = !reciters }
            )
            if (reciters) {
                for (r in AudioPlan.RECITERS) {
                    SRow(
                        title = r.nameUz,
                        subtitle = r.note.ifBlank { null },
                        titleStyle = Sahifa.type.body,
                        minHeight = 54.dp,
                        leading = {
                            SIcon(if (r.id == settings.reciterId) R.drawable.ic_check_circle else R.drawable.ic_headphones, tint = if (r.id == settings.reciterId) c.accent else c.inkSoft)
                        },
                        onClick = { onReciter(r.id) }
                    )
                }
            }
            SDivider()
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.repeat_ayah), style = Sahifa.type.bodyStrong, color = c.ink)
                    Text(stringResource(R.string.repeat_ayah_sub), style = Sahifa.type.small, color = c.inkSoft)
                }
                Stepper(settings.ayahRepeat, { onRepeats(it, settings.rangeRepeat) }, 1..20)
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.repeat_range), style = Sahifa.type.bodyStrong, color = c.ink)
                    Text(stringResource(R.string.repeat_range_sub), style = Sahifa.type.small, color = c.inkSoft)
                }
                Stepper(settings.rangeRepeat, { onRepeats(settings.ayahRepeat, it) }, 1..20)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
fun FontPackBlock(state: FontPackState, useV1: Boolean, onUseV1: (Boolean) -> Unit, onDownload: () -> Unit, onCancel: () -> Unit) {
    val c = Sahifa.colors
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Text(stringResource(R.string.font_pack_title), style = Sahifa.type.bodyStrong, color = c.ink)
        Text(stringResource(R.string.font_pack_sub), style = Sahifa.type.small, color = c.inkSoft)
        Spacer(Modifier.height(10.dp))
        when (state) {
            FontPackState.NotInstalled -> PrimaryButton(stringResource(R.string.font_pack_download), onDownload, Modifier.fillMaxWidth(), icon = R.drawable.ic_download)
            is FontPackState.Downloading -> {
                val pct = (state.fraction * 100).toInt()
                Text(
                    if (state.total > 0) stringResource(R.string.font_pack_downloading, pct, state.done / 1_000_000, state.total / 1_000_000) else stringResource(R.string.font_pack_connecting),
                    style = Sahifa.type.label, color = c.ink
                )
                LinearMeter(state.fraction, Modifier.padding(vertical = 8.dp))
                TextAction(stringResource(R.string.action_stop), onCancel, color = c.inkSoft)
            }
            is FontPackState.Installing -> {
                Text(stringResource(R.string.font_pack_installing, (state.fraction * 100).toInt()), style = Sahifa.type.label, color = c.ink)
                LinearMeter(state.fraction, Modifier.padding(vertical = 8.dp))
            }
            FontPackState.Installed -> SSwitchRow(stringResource(R.string.font_pack_use), useV1, onUseV1, Modifier.padding(horizontal = 0.dp))
            is FontPackState.Failed -> {
                Text(
                    stringResource(
                        when (state.reason) {
                            FontPackState.Reason.NETWORK -> R.string.font_pack_fail_network
                            FontPackState.Reason.CHECKSUM -> R.string.font_pack_fail_checksum
                            FontPackState.Reason.STORAGE -> R.string.font_pack_fail_storage
                        }
                    ),
                    style = Sahifa.type.label, color = c.error
                )
                Spacer(Modifier.height(8.dp))
                PrimaryButton(stringResource(R.string.action_retry), onDownload, Modifier.fillMaxWidth(), icon = R.drawable.ic_download)
            }
        }
    }
}

@Composable
fun HifzStatusSheet(page: Int, status: HifzStatus, weak: Boolean, onDismiss: () -> Unit, onStatus: (HifzStatus) -> Unit, onTest: () -> Unit) {
    val c = Sahifa.colors
    SahifaSheet(onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.hifz_page_title, page), style = Sahifa.type.heading, color = c.ink, modifier = Modifier.weight(1f))
                StatusTag(status, weak)
            }
            Spacer(Modifier.height(14.dp))
            val options = listOf(HifzStatus.NONE to R.string.hifz_status_none, HifzStatus.LEARNING to R.string.hifz_status_learning, HifzStatus.MEMORIZED to R.string.hifz_status_memorized)
            Segmented(options.map { stringResource(it.second) }, options.indexOfFirst { it.first == status }, { onStatus(options[it].first) })
            Spacer(Modifier.height(14.dp))
            SecondaryButton(stringResource(R.string.hifz_test_page), onTest, Modifier.fillMaxWidth(), icon = R.drawable.ic_eye_off)
            Spacer(Modifier.height(8.dp))
        }
    }
}
