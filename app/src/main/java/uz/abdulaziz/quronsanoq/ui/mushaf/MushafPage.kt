package uz.abdulaziz.quronsanoq.ui.mushaf

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import uz.abdulaziz.quronsanoq.data.mushaf.MushafLine
import uz.abdulaziz.quronsanoq.data.mushaf.MushafPageData
import uz.abdulaziz.quronsanoq.data.mushaf.QuranMeta
import uz.abdulaziz.quronsanoq.engine.MushafGeometry
import uz.abdulaziz.quronsanoq.ui.kit.starPath
import uz.abdulaziz.quronsanoq.ui.theme.PageColors
import uz.abdulaziz.quronsanoq.ui.theme.QuranFont

/** Qaysi shrift bilan chiziladi: ichidagi KFGQPC Hafs yoki shu betning QCF V1 shrifti (bosma mushafdagidek). */
sealed interface MushafFont {
    data object Hafs : MushafFont
    data class V1(val family: FontFamily) : MushafFont
}

/** Yodlash sinovi: yashirilgan so'zlar va ochilganlari (bet ichidagi so'z tartib raqami). */
@Immutable
data class HideState(val revealed: Set<Int> = emptySet(), val revealedAyahs: Set<Int> = emptySet())

@Immutable
data class WordBox(val index: Int, val ayahId: Int, val isEnd: Boolean, val line: Int, val rect: Rect)

private class PlacedWord(
    val index: Int,
    val ayahId: Int,
    val isEnd: Boolean,
    val layout: TextLayoutResult,
    val x: Float,
    val y: Float,
    val scale: Float,
    val box: Rect,
    /** Hafs rejimida oyat raqami: bezak shriftdan, raqam alohida chiziladi (AyahMark). */
    val number: String? = null,
    val fontPx: Float = 0f
)

private class PlacedExtra(val layout: TextLayoutResult, val x: Float, val y: Float, val band: Rect?, val header: Boolean)

private class PageGeometry(
    val words: List<PlacedWord>,
    val extras: List<PlacedExtra>,
    val frame: Rect,
    val lineHeight: Float
)

/** Bitta mushaf beti: 15 qator, o'ngdan chapga, so'zlar orasi teng taqsimlangan (asl mushafdagidek). */
@Composable
fun MushafPage(
    data: MushafPageData,
    meta: QuranMeta,
    font: MushafFont,
    colors: PageColors,
    surahNameAr: (Int) -> String,
    modifier: Modifier = Modifier,
    selectedAyah: Int = 0,
    playingAyah: Int = 0,
    hide: HideState? = null,
    bookmarked: Boolean = false,
    onTap: (WordBox?) -> Unit = {},
    onLongPress: (WordBox) -> Unit = {}
) {
    val measurer = rememberTextMeasurer(cacheSize = 256)
    val density = LocalDensity.current
    val hafsTypeface = rememberHafsTypeface()
    BoxWithConstraints(modifier) {
        val w = constraints.maxWidth.toFloat()
        val hMax = if (constraints.hasBoundedHeight) constraints.maxHeight.toFloat() else w * IDEAL_RATIO
        val ideal = w * IDEAL_RATIO
        val scroll = hMax < w * MIN_RATIO
        val pageH = when {
            scroll -> ideal
            hMax >= ideal -> ideal
            else -> hMax
        }
        val geometry = remember(data.page, font, w, pageH, meta) {
            layoutPage(measurer, data, meta, font, w, pageH, density.density, density.fontScale, surahNameAr)
        }
        val tap = rememberUpdatedState(onTap)
        val long = rememberUpdatedState(onLongPress)
        val pageModifier = Modifier
            .fillMaxWidth()
            .height(with(density) { pageH.toDp() })
            .pointerInput(geometry) {
                detectTapGestures(
                    onTap = { pos -> tap.value(hit(geometry, pos)) },
                    onLongPress = { pos -> hit(geometry, pos)?.let { long.value(it) } }
                )
            }
        val outer = if (scroll) Modifier.fillMaxSize().verticalScroll(rememberScrollState()) else Modifier.fillMaxSize()
        Box(outer, contentAlignment = Alignment.Center) {
            Canvas(pageModifier) {
                drawPage(geometry, colors, selectedAyah, playingAyah, hide, bookmarked, hafsTypeface)
            }
        }
    }
}

private const val IDEAL_RATIO = 1.58f
private const val MIN_RATIO = 1.22f

/** V1 bet shriftlarida to'liq qatordagi so'zlar eni ≈ 14.2 em; oraliqlar bilan 15.6 em ga sig'diriladi. */
private const val V1_REF_EM = 15.6f

private fun hit(g: PageGeometry, pos: Offset): WordBox? {
    val slop = g.lineHeight * 0.08f
    val p = g.words.firstOrNull { it.box.inflate(slop).contains(pos) } ?: return null
    return WordBox(p.index, p.ayahId, p.isEnd, 0, p.box)
}

private fun layoutPage(
    measurer: TextMeasurer,
    data: MushafPageData,
    meta: QuranMeta,
    font: MushafFont,
    width: Float,
    height: Float,
    density: Float,
    fontScale: Float,
    surahNameAr: (Int) -> String
): PageGeometry {
    // O'lchamlar pikselda hisoblanadi: tizimdagi "shrift o'lchami" mushaf joylashuvini buzmasligi uchun sp ga aniq aylantiriladi.
    val spDiv = density * fontScale
    val padX = (width * 0.035f).coerceAtLeast(10f * density)
    val padY = (height * 0.028f).coerceAtLeast(10f * density)
    val frame = Rect(padX * 0.45f, padY * 0.45f, width - padX * 0.45f, height - padY * 0.45f)
    val innerL = padX + 4f * density
    val innerR = width - padX - 4f * density
    val innerW = innerR - innerL
    val innerT = padY + 2f * density
    val innerH = height - 2 * padY - 4f * density
    val lineH = innerH / 15f

    val refEm = when (font) {
        MushafFont.Hafs -> meta.refWidth.toFloat() / meta.upem
        is MushafFont.V1 -> V1_REF_EM
    }
    val fontPx = minOf(innerW / refEm, lineH * if (font is MushafFont.V1) 0.62f else 0.56f)
    val hafsPx = minOf(innerW / (meta.refWidth.toFloat() / meta.upem), lineH * 0.56f)
    val family = when (font) {
        MushafFont.Hafs -> QuranFont
        is MushafFont.V1 -> font.family
    }
    val style = TextStyle(fontFamily = family, fontSize = (fontPx / spDiv).spPx(), color = Color.Black, textDirection = TextDirection.Rtl)
    val hafsStyle = TextStyle(fontFamily = QuranFont, fontSize = (hafsPx / spDiv).spPx(), color = Color.Black, textDirection = TextDirection.Rtl)
    val minGap = fontPx * if (font is MushafFont.V1) 0.12f else (meta.space.toFloat() / meta.upem) * 0.55f

    val special = data.page <= 2
    val lines = data.lines
    // 1–2-betlar: 8 qator, sahifa o'rtasida, kengroq oraliq.
    val specialLineH = lineH * 1.32f
    val specialTop = innerT + (innerH - specialLineH * lines.size) / 2f
    val specialW = innerW * 0.78f
    val specialL = innerL + (innerW - specialW) / 2f

    val words = ArrayList<PlacedWord>(160)
    val extras = ArrayList<PlacedExtra>(4)
    var index = 0
    for ((i, line) in lines.withIndex()) {
        val top = if (special) specialTop + i * specialLineH else innerT + (line.line - 1) * lineH
        val lh = if (special) specialLineH else lineH
        val left = if (special) specialL else innerL
        val avail = if (special) specialW else innerW
        when (line.kind) {
            MushafLine.HEADER -> {
                val text = "سورة " + surahNameAr(line.surah)
                val layout = measurer.measure(AnnotatedString(text), hafsStyle.copy(fontSize = (hafsPx * 0.92f / spDiv).spPx()), constraints = Constraints())
                val band = Rect(left, top + lh * 0.08f, left + avail, top + lh * 0.92f)
                extras.add(PlacedExtra(layout, left + (avail - layout.size.width) / 2f, top + (lh - layout.size.height) / 2f, band, true))
            }
            MushafLine.BASMALA -> {
                val layout = measurer.measure(AnnotatedString(meta.basmala), hafsStyle, constraints = Constraints())
                extras.add(PlacedExtra(layout, left + (avail - layout.size.width) / 2f, top + (lh - layout.size.height) / 2f, null, false))
            }
            else -> {
                val layouts = line.words.map { wd ->
                    val text = when {
                        font is MushafFont.V1 -> wd.code
                        // Raqamsiz bezak o'lchanadi, raqam chizishda ustiga qo'yiladi (AyahMark izohiga qarang)
                        wd.isEnd && AyahMark.isNumber(wd.text) -> AyahMark.ORNAMENT
                        else -> wd.text
                    }
                    measurer.measure(AnnotatedString(text), style, constraints = Constraints(), softWrap = false)
                }
                val widths = FloatArray(layouts.size) { layouts[it].size.width.toFloat() }
                val placement = MushafGeometry.place(widths, avail, line.centered || special, minGap)
                for ((k, wd) in line.words.withIndex()) {
                    val lay = layouts[k]
                    val x = left + placement.left[k]
                    val wScaled = widths[k] * placement.scale
                    val y = top + (lh - lay.size.height * placement.scale) / 2f + lh * BASELINE_NUDGE
                    val box = Rect(x, top, x + wScaled, top + lh)
                    val number = if (font is MushafFont.Hafs && wd.isEnd && AyahMark.isNumber(wd.text)) wd.text else null
                    words.add(PlacedWord(index, wd.ayahId, wd.isEnd, lay, x, y, placement.scale, box, number, fontPx))
                    index++
                }
            }
        }
    }
    return PageGeometry(words, extras, frame, lineH)
}

/** Shrift qutisining pastki qismi katta (harakatlar uchun) — matnni biroz pastga tushirib ko'z bilan markazlash. */
private const val BASELINE_NUDGE = 0.04f

private fun Float.spPx() = androidx.compose.ui.unit.TextUnit(this, androidx.compose.ui.unit.TextUnitType.Sp)

private fun DrawScope.drawPage(g: PageGeometry, c: PageColors, selected: Int, playing: Int, hide: HideState?, bookmarked: Boolean, typeface: android.graphics.Typeface?) {
    drawRect(c.paper)
    // ramka: ikki chiziq, burchaklarda yulduzcha
    val f = g.frame
    val gap = 4.dp.toPx()
    drawRoundRect(c.frame, f.topLeft, f.size, CornerRadius(6.dp.toPx()), style = Stroke(1.4.dp.toPx()))
    drawRoundRect(
        c.frame.copy(alpha = 0.55f), Offset(f.left + gap, f.top + gap), Size(f.width - 2 * gap, f.height - 2 * gap),
        CornerRadius(4.dp.toPx()), style = Stroke(0.7.dp.toPx())
    )
    val sr = 5.dp.toPx()
    for (p in listOf(f.topLeft, Offset(f.right, f.top), Offset(f.left, f.bottom), Offset(f.right, f.bottom))) {
        drawPath(starPath(p, sr, sr * 0.55f), c.paper)
        drawPath(starPath(p, sr, sr * 0.55f), c.frame, style = Stroke(1.dp.toPx()))
    }
    if (bookmarked) {
        val bw = 14.dp.toPx()
        val bh = 30.dp.toPx()
        val x = f.right - 28.dp.toPx()
        val path = Path().apply {
            moveTo(x, f.top - 2.dp.toPx())
            lineTo(x + bw, f.top - 2.dp.toPx())
            lineTo(x + bw, f.top + bh)
            lineTo(x + bw / 2, f.top + bh - bw * 0.55f)
            lineTo(x, f.top + bh)
            close()
        }
        drawPath(path, Color(0xFFA3222E))
    }

    // oyatni belgilash (tanlangan / tinglanayotgan) — har qatorda bitta tekis fon
    if (selected != 0 || playing != 0) {
        val groups = g.words.filter { it.ayahId == selected || it.ayahId == playing }.groupBy { it.ayahId to it.box.top }
        for ((key, list) in groups) {
            val l = list.minOf { it.box.left } - 3.dp.toPx()
            val r = list.maxOf { it.box.right } + 3.dp.toPx()
            val t = list.first().box.top + g.lineHeight * 0.06f
            val b = list.first().box.bottom - g.lineHeight * 0.04f
            val col = if (key.first == playing) c.playing else c.highlight
            drawRoundRect(col, Offset(l, t), Size(r - l, b - t), CornerRadius(8.dp.toPx()))
        }
    }

    for (e in g.extras) {
        if (e.band != null) drawHeaderBand(e.band, c)
        drawText(e.layout, color = c.ink, topLeft = Offset(e.x, e.y))
    }

    for (w in g.words) {
        val hidden = hide != null && !w.isEnd && w.index !in hide.revealed && w.ayahId !in hide.revealedAyahs
        if (hidden) {
            val hb = w.box
            val inset = g.lineHeight * 0.24f
            drawRoundRect(c.test, Offset(hb.left + 1.dp.toPx(), hb.top + inset), Size(hb.width - 2.dp.toPx(), hb.height - 2 * inset), CornerRadius(6.dp.toPx()))
            continue
        }
        if (w.number != null) {
            // bezak shrift qanday chizsa shunday (o'sha boshlanish nuqtasi va tayanch chizig'i), raqam markazda
            with(AyahMark) {
                drawMark(w.number, typeface, w.fontPx * w.scale, w.x, w.y + w.layout.firstBaseline * w.scale, c.ink)
            }
            continue
        }
        if (w.scale < 0.999f) {
            withTransform({ scale(w.scale, w.scale, pivot = Offset(w.x, w.y)) }) {
                drawText(w.layout, color = c.ink, topLeft = Offset(w.x, w.y))
            }
        } else {
            drawText(w.layout, color = c.ink, topLeft = Offset(w.x, w.y))
        }
    }
}

private fun DrawScope.drawHeaderBand(band: Rect, c: PageColors) {
    val r = CornerRadius(band.height / 2f)
    drawRoundRect(c.frame.copy(alpha = if (c.dark) 0.16f else 0.10f), band.topLeft, band.size, r)
    drawRoundRect(c.frame, band.topLeft, band.size, r, style = Stroke(1.2.dp.toPx()))
    val inset = 3.dp.toPx()
    drawRoundRect(
        c.frame.copy(alpha = 0.6f), Offset(band.left + inset, band.top + inset), Size(band.width - 2 * inset, band.height - 2 * inset),
        CornerRadius((band.height - 2 * inset) / 2f), style = Stroke(0.6.dp.toPx())
    )
    val sr = band.height * 0.22f
    val cy = band.center.y
    for (x in listOf(band.left + band.height * 0.62f, band.right - band.height * 0.62f)) {
        drawPath(starPath(Offset(x, cy), sr, sr * 0.5f), c.frame)
    }
}
