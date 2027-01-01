package uz.abdulaziz.quronsanoq.ui.mushaf

import android.graphics.Paint
import android.graphics.Typeface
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
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.data.mushaf.MushafLine
import uz.abdulaziz.quronsanoq.data.mushaf.MushafPageData
import uz.abdulaziz.quronsanoq.data.mushaf.QuranMeta
import uz.abdulaziz.quronsanoq.engine.MushafGeometry
import uz.abdulaziz.quronsanoq.ui.theme.PageColors
import uz.abdulaziz.quronsanoq.ui.theme.QuranFont

/**
 * Qaysi shrift bilan chiziladi:
 * - [Hafs] — ilova ichidagi KFGQPC Hafs shrifti (bosma nusxa shrifti hali yuklanmagan bo'lsa);
 * - [Print] — 1441-h. Madina mushafining shu betga tegishli asl shrifti (so'zlar bosma nusxadagidek),
 *   [basmala] — 1-bet shrifti: sura boshidagi basmala bosma nusxadagi "بِسۡمِ ٱللَّهِ" bilan chiziladi.
 */
sealed interface MushafFont {
    data object Hafs : MushafFont
    data class Print(val family: FontFamily, val basmala: FontFamily?) : MushafFont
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
    val layout: TextLayoutResult?,
    val x: Float,
    val y: Float,
    val scale: Float,
    val box: Rect,
    /** Oyat belgisi: raqam (arabcha) va doira markazi. */
    val number: String? = null,
    val markCenter: Offset = Offset.Zero
)

private class PlacedHeader(val frame: Rect, val name: TextLayoutResult, val nameAt: Offset)

private class PlacedBasmala(val parts: List<Pair<TextLayoutResult, Offset>>)

private class PageGeometry(
    val words: List<PlacedWord>,
    val headers: List<PlacedHeader>,
    val basmalas: List<PlacedBasmala>,
    /** 1–2-betlar bezakli ramkasi. */
    val ornament: Rect?,
    val lineHeight: Float,
    val markRadius: Float,
    val markText: Float,
    val markText3: Float,
    val ring: Float
)

/**
 * Bitta mushaf beti — 1441-h. Madina mushafi tartibida: 15 qator ekran eniga to'liq yoyiladi, so'zlar o'ngdan
 * chapga, oyat belgisi yashil doirada, sura sarlavhasi bezakli ramkada (Quran for Android'dagi ko'rinishga mos).
 */
@Composable
fun MushafPage(
    data: MushafPageData,
    meta: QuranMeta,
    font: MushafFont,
    colors: PageColors,
    modifier: Modifier = Modifier,
    selectedAyah: Int = 0,
    playingAyah: Int = 0,
    hide: HideState? = null,
    bookmarked: Boolean = false,
    onTap: (WordBox?) -> Unit = {},
    onLongPress: (WordBox) -> Unit = {}
) {
    val measurer = rememberTextMeasurer(cacheSize = 320)
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val w = constraints.maxWidth.toFloat()
        val hMax = if (constraints.hasBoundedHeight) constraints.maxHeight.toFloat() else w * IDEAL_RATIO
        // Yotiq ekran yoki juda past joy: bet o'z nisbatida chiziladi va suriladi
        val scroll = hMax < w * MIN_RATIO
        val pageH = if (scroll) w * IDEAL_RATIO else hMax
        val geometry = remember(data.page, font, w, pageH, meta) {
            layoutPage(measurer, data, meta, font, w, pageH, density.density, density.fontScale)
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
        Box(outer, contentAlignment = Alignment.TopCenter) {
            Canvas(pageModifier) {
                drawPage(geometry, colors, selectedAyah, playingAyah, hide, bookmarked)
            }
        }
    }
}

/** Sura nomi shrifti (quran.com, MIT): "028" — "القصص", "surah" — "سُورَةُ". */
val SurahNameFont = FontFamily(Font(R.font.sura_names))

private const val IDEAL_RATIO = 1.9f
private const val MIN_RATIO = 1.3f

/** 1441 bet shriftlarida to'liq qator eni (em) — bet o'zining o'rtacha qatoriga qarab aniqlanadi. */
private const val PRINT_LINE_EM = 16.1f

/** 1–2-betlarda qator eni (em): bosma nusxada bu betlar ≈8% yirikroq. */
private const val OPENING_LINE_EM = 14.88f

/** 1441 shriftida harflar siyohi tayanch chizig'idan ≈0.36 em yuqorida markazlashgan. */
private const val PRINT_INK_CENTER_EM = 0.36f

private fun hit(g: PageGeometry, pos: Offset): WordBox? {
    val slop = g.lineHeight * 0.08f
    val p = g.words.firstOrNull { it.box.inflate(slop).contains(pos) } ?: return null
    return WordBox(p.index, p.ayahId, p.isEnd, 0, p.box)
}

private fun median(v: List<Float>): Float {
    if (v.isEmpty()) return 0f
    val s = v.sorted()
    return s[s.size / 2]
}

private fun layoutPage(
    measurer: TextMeasurer,
    data: MushafPageData,
    meta: QuranMeta,
    font: MushafFont,
    width: Float,
    height: Float,
    density: Float,
    fontScale: Float
): PageGeometry {
    // O'lchamlar pikselda: tizimdagi "shrift o'lchami" mushaf joylashuvini buzmasligi uchun sp ga aniq aylantiriladi.
    val spDiv = density * fontScale
    val padX = (width * 0.022f).coerceAtLeast(6f * density)
    val innerL = padX
    val innerW = width - 2 * padX
    val lineH = height / 15f
    val special = data.page <= 2

    fun style(family: FontFamily, px: Float, dir: TextDirection = TextDirection.Rtl) =
        TextStyle(fontFamily = family, fontSize = (px / spDiv).spPx(), color = Color.Black, textDirection = dir)

    fun textOf(wd: uz.abdulaziz.quronsanoq.data.mushaf.MushafWord) = when {
        font is MushafFont.Print -> wd.code
        wd.isEnd && AyahMark.isNumber(wd.text) -> AyahMark.ORNAMENT
        else -> wd.text
    }

    // --- shrift o'lchami: betning o'rtacha to'liq qatori ekran eniga teng bo'ladi
    val textLines = data.lines.filter { it.kind == MushafLine.TEXT }
    val fontPx: Float
    val minGap: Float
    when (font) {
        is MushafFont.Print -> {
            val refPx = innerW / PRINT_LINE_EM
            val ref = style(font.family, refPx)
            val natural = textLines.filter { !it.centered }.map { l ->
                l.words.sumOf { measurer.measure(AnnotatedString(textOf(it)), ref, constraints = Constraints(), softWrap = false).size.width.toDouble() }.toFloat()
            }
            val k = if (natural.isEmpty()) 0.93f else (innerW / median(natural)).coerceIn(0.85f, 1.15f)
            // 1–2-betlar bosma nusxada yirikroq terilgan: qator eni ≈14.9 em (Quran for Android o'lchovi)
            fontPx = if (special) minOf(innerW / OPENING_LINE_EM, lineH * 0.56f) else minOf(refPx * k, lineH * 0.50f)
            minGap = 0f
        }
        MushafFont.Hafs -> {
            val widths = textLines.filter { !it.centered && it.width > 0 }.map { it.width.toFloat() / meta.upem }
            val em = if (widths.isEmpty()) meta.refWidth.toFloat() / meta.upem else median(widths)
            fontPx = minOf(innerW / em * 0.985f, lineH * 0.56f)
            minGap = fontPx * (meta.space.toFloat() / meta.upem) * 0.55f
        }
    }
    val family = if (font is MushafFont.Print) font.family else QuranFont
    val wordStyle = style(family, fontPx)

    // Oyat belgisi o'lchami: Quran for Android'dagidek bet enining 5% i
    val markR = minOf(width * 0.025f, lineH * 0.29f)

    // 1–2-betlar: bosma nusxadagidek o'rtada, bezakli ramka ichida
    fun slotOf(line: MushafLine): Float = if (!special) (line.line - 1).toFloat() else when (line.kind) {
        MushafLine.HEADER -> 3f
        MushafLine.BASMALA -> 4.5f
        else -> (line.line + 3).toFloat()
    }
    val ornament = if (special) Rect(innerL, lineH * 2.2f, innerL + innerW, lineH * 12.9f) else null

    val words = ArrayList<PlacedWord>(170)
    val headers = ArrayList<PlacedHeader>(2)
    val basmalas = ArrayList<PlacedBasmala>(2)
    var index = 0
    for (line in data.lines) {
        val top = slotOf(line) * lineH
        val lh = lineH
        val left = if (special) innerL + innerW * 0.045f else innerL
        val avail = if (special) innerW * 0.91f else innerW
        when (line.kind) {
            MushafLine.HEADER -> {
                val frame = if (special) {
                    Rect(innerL + innerW * 0.12f, top + lh * 0.12f, innerL + innerW * 0.88f, top + lh * 0.88f)
                } else {
                    Rect(innerL, top + lh * 0.1f, innerL + innerW, top + lh * 0.9f)
                }
                // "028 surah": chapdan o'ngga — o'ngda "سورة", chapda sura nomi (o'qilishi: سورة القصص)
                val text = line.surah.toString().padStart(3, '0') + " surah"
                val probe = measurer.measure(AnnotatedString(text), style(SurahNameFont, 100f, TextDirection.Ltr), constraints = Constraints())
                val namePx = 100f * (frame.height * 0.78f) / probe.size.height.coerceAtLeast(1)
                val name = measurer.measure(AnnotatedString(text), style(SurahNameFont, namePx, TextDirection.Ltr), constraints = Constraints())
                headers.add(PlacedHeader(frame, name, Offset(frame.center.x - name.size.width / 2f, frame.center.y - name.size.height / 2f)))
            }
            MushafLine.BASMALA -> {
                val parts = ArrayList<Pair<TextLayoutResult, Offset>>()
                if (font is MushafFont.Print && font.basmala != null && meta.basmalaCodes.isNotEmpty()) {
                    // 1-bet shriftidagi "بِسۡمِ ٱللَّهِ ٱلرَّحۡمَٰنِ ٱلرَّحِيمِ" o'z oralig'ida, o'rtada (bosma nusxada enning ≈40% i)
                    val bs = style(font.basmala, fontPx)
                    val lays = meta.basmalaCodes.map { measurer.measure(AnnotatedString(it), bs, constraints = Constraints(), softWrap = false) }
                    val sum = lays.sumOf { it.size.width }.toFloat()
                    val gap = 0f
                    var right = left + (avail + sum) / 2f
                    val baseline = top + lh * 0.5f + PRINT_INK_CENTER_EM * fontPx
                    for (lay in lays) {
                        val x = right - lay.size.width
                        parts.add(lay to Offset(x, baseline - lay.firstBaseline))
                        right = x - gap
                    }
                } else {
                    val lay = measurer.measure(AnnotatedString(meta.basmala), style(QuranFont, fontPx * if (font is MushafFont.Print) 0.8f else 1f), constraints = Constraints())
                    parts.add(lay to Offset(left + (avail - lay.size.width) / 2f, top + (lh - lay.size.height) / 2f + lh * HAFS_NUDGE))
                }
                basmalas.add(PlacedBasmala(parts))
            }
            else -> {
                val layouts = line.words.map { wd ->
                    measurer.measure(AnnotatedString(textOf(wd)), wordStyle, constraints = Constraints(), softWrap = false)
                }
                val widths = FloatArray(layouts.size) { layouts[it].size.width.toFloat() }
                val placement = MushafGeometry.place(widths, avail, line.centered || special, minGap)
                for ((k, wd) in line.words.withIndex()) {
                    val lay = layouts[k]
                    val s = placement.scale
                    val x = left + placement.left[k]
                    val wScaled = widths[k] * s
                    val y = if (font is MushafFont.Print) {
                        top + lh * 0.5f + PRINT_INK_CENTER_EM * fontPx * s - lay.firstBaseline * s
                    } else {
                        top + (lh - lay.size.height * s) / 2f + lh * HAFS_NUDGE
                    }
                    val box = Rect(x, top, x + wScaled, top + lh)
                    val number = if (wd.isEnd && AyahMark.isNumber(wd.text)) wd.text else null
                    val center = Offset(x + wScaled / 2f, top + lh * 0.52f)
                    words.add(PlacedWord(index, wd.ayahId, wd.isEnd, if (number != null) null else lay, x, y, s, box, number, center))
                    index++
                }
            }
        }
    }
    return PageGeometry(
        words, headers, basmalas, ornament, lineH, markR,
        markText = width * 0.0375f, markText3 = width * 0.03f, ring = (width * 0.003f).coerceAtLeast(density * 0.8f)
    )
}

/** Hafs shrifti qutisining pastki qismi katta (harakatlar uchun) — matnni biroz pastga tushirib ko'z bilan markazlash. */
private const val HAFS_NUDGE = 0.04f

private fun Float.spPx() = androidx.compose.ui.unit.TextUnit(this, androidx.compose.ui.unit.TextUnitType.Sp)

private val digitPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
    textAlign = Paint.Align.CENTER
    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
}
private val digitBounds = android.graphics.Rect()
private const val DIGITS = "\u0661\u0662\u0663\u0664\u0665\u0666\u0667\u0668\u0669"

private fun DrawScope.drawPage(g: PageGeometry, c: PageColors, selected: Int, playing: Int, hide: HideState?, bookmarked: Boolean) {
    drawRect(c.paper)
    g.ornament?.let { drawOpeningFrame(it, c) }
    if (bookmarked) {
        val bw = 14.dp.toPx()
        val bh = 30.dp.toPx()
        val x = size.width - 30.dp.toPx()
        val path = Path().apply {
            moveTo(x, 0f)
            lineTo(x + bw, 0f)
            lineTo(x + bw, bh)
            lineTo(x + bw / 2, bh - bw * 0.55f)
            lineTo(x, bh)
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

    for (h in g.headers) {
        drawSurahFrame(h.frame, c)
        drawText(h.name, color = c.ink, topLeft = h.nameAt)
    }
    for (b in g.basmalas) {
        for ((lay, at) in b.parts) drawText(lay, color = c.ink, topLeft = at)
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
            drawAyahMark(w.number, w.markCenter, minOf(g.markRadius, w.box.width * 0.62f), g, c)
            continue
        }
        val lay = w.layout ?: continue
        if (w.scale < 0.999f) {
            withTransform({ scale(w.scale, w.scale, pivot = Offset(w.x, w.y)) }) {
                drawText(lay, color = c.ink, topLeft = Offset(w.x, w.y))
            }
        } else {
            drawText(lay, color = c.ink, topLeft = Offset(w.x, w.y))
        }
    }
}

/** Oyat belgisi: och fonli doira, yashil halqa, ichida arabcha raqam. */
private fun DrawScope.drawAyahMark(number: String, center: Offset, r: Float, g: PageGeometry, c: PageColors) {
    drawCircle(c.markerFill, r, center)
    drawCircle(c.marker, r, center, style = Stroke(g.ring))
    drawIntoCanvas { canvas ->
        val p = digitPaint
        p.color = c.marker.toArgb()
        p.textSize = minOf(if (number.length >= 3) g.markText3 else g.markText, r * if (number.length >= 3) 0.9f else 1.15f)
        p.getTextBounds(DIGITS, 0, DIGITS.length, digitBounds)
        canvas.nativeCanvas.drawText(number, center.x, center.y - digitBounds.exactCenterY(), p)
    }
}

/**
 * Sura sarlavhasi ramkasi: ikki chiziqli to'rtburchak, o'rtada ikki uchi qayrilgan yozuv maydoni,
 * ikki chetda o'n ikki bargli gul va novdalar (Madina mushafi sarlavhasi uslubida, o'zimiz chizgan).
 */
private fun DrawScope.drawSurahFrame(f: Rect, c: PageColors) {
    val col = c.header
    val thin = (f.height * 0.018f).coerceAtLeast(1f)
    drawRect(col, f.topLeft, f.size, style = Stroke(thin * 1.6f))
    val inset = f.height * 0.085f
    val inner = Rect(f.left + inset, f.top + inset, f.right - inset, f.bottom - inset)
    drawRect(col.copy(alpha = 0.55f), inner.topLeft, inner.size, style = Stroke(thin))

    // o'rtadagi yozuv maydoni: uchlari ichkariga qayrilgan
    val endW = f.height * 1.55f
    val cl = inner.left + endW
    val cr = inner.right - endW
    val ct = inner.top + inner.height * 0.08f
    val cb = inner.bottom - inner.height * 0.08f
    val cy = inner.center.y
    val bulge = inner.height * 0.42f
    val cart = Path().apply {
        moveTo(cl, ct)
        lineTo(cr, ct)
        cubicTo(cr + bulge, ct, cr + bulge, cb, cr, cb)
        lineTo(cl, cb)
        cubicTo(cl - bulge, cb, cl - bulge, ct, cl, ct)
        close()
    }
    drawPath(cart, c.headerFill)
    drawPath(cart, col, style = Stroke(thin * 1.3f))

    // chetlardagi gullar
    for (side in 0..1) {
        val cx = if (side == 0) inner.left + endW * 0.48f else inner.right - endW * 0.48f
        val rr = inner.height * 0.36f
        val center = Offset(cx, cy)
        for (k in 0 until 12) {
            rotate(k * 30f, center) {
                val petal = Path().apply {
                    moveTo(cx, cy)
                    cubicTo(cx + rr * 0.34f, cy - rr * 0.30f, cx + rr * 0.34f, cy - rr * 0.85f, cx, cy - rr)
                    cubicTo(cx - rr * 0.34f, cy - rr * 0.85f, cx - rr * 0.34f, cy - rr * 0.30f, cx, cy)
                    close()
                }
                drawPath(petal, col.copy(alpha = if (k % 2 == 0) 0.85f else 0.45f))
            }
        }
        drawCircle(c.headerFill, rr * 0.28f, center)
        drawCircle(col, rr * 0.16f, center)
        // novdalar: guldan yozuv maydoniga
        val dir = if (side == 0) 1f else -1f
        for (sgn in listOf(-1f, 1f)) {
            val vine = Path().apply {
                moveTo(cx + dir * rr * 0.9f, cy + sgn * rr * 0.15f)
                cubicTo(
                    cx + dir * rr * 1.6f, cy + sgn * rr * 0.95f,
                    cx + dir * rr * 2.2f, cy + sgn * rr * 0.05f,
                    cx + dir * endW * 0.98f, cy + sgn * rr * 0.55f
                )
            }
            drawPath(vine, col, style = Stroke(thin * 1.4f))
            val lx = cx + dir * rr * 1.75f
            val ly = cy + sgn * rr * 0.62f
            drawOval(col.copy(alpha = 0.7f), Offset(lx - rr * 0.22f, ly - rr * 0.12f), Size(rr * 0.44f, rr * 0.24f))
        }
    }
}

/** 1–2-betlar ramkasi (bosma nusxada bezakli hoshiya): ikki chiziq va burchaklarda gulcha. */
private fun DrawScope.drawOpeningFrame(f: Rect, c: PageColors) {
    val col = c.header
    val r = CornerRadius(f.width * 0.08f)
    val thin = (size.width * 0.0025f).coerceAtLeast(1f)
    drawRoundRect(c.headerFill.copy(alpha = 0.45f), f.topLeft, f.size, r)
    drawRoundRect(col, f.topLeft, f.size, r, style = Stroke(thin * 1.8f))
    val g = f.width * 0.022f
    drawRoundRect(col.copy(alpha = 0.55f), Offset(f.left + g, f.top + g), Size(f.width - 2 * g, f.height - 2 * g), CornerRadius(f.width * 0.065f), style = Stroke(thin))
    val rr = f.width * 0.035f
    for (p in listOf(Offset(f.center.x, f.top), Offset(f.center.x, f.bottom))) {
        for (k in 0 until 8) {
            rotate(k * 45f, p) {
                drawOval(col.copy(alpha = if (k % 2 == 0) 0.9f else 0.5f), Offset(p.x - rr * 0.2f, p.y - rr), Size(rr * 0.4f, rr))
            }
        }
        drawCircle(c.paper, rr * 0.3f, p)
        drawCircle(col, rr * 0.18f, p)
    }
}
