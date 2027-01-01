package uz.abdulaziz.quronsanoq.ui.mushaf

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import androidx.core.content.res.ResourcesCompat
import uz.abdulaziz.quronsanoq.R

/**
 * Oyat oxiri belgisi.
 *
 * Hafs shriftida raqamlar ("٢٥٣") bitta bezakli belgiga ligatura orqali birlashadi. Ba'zi Android
 * versiyalarida matn dvigateli raqamlarni teskari tartibda bog'laydi va "253" ikki doiraga bo'linib
 * "2" va "35" bo'lib chiqadi. Shuning uchun bezakni (U+06DD, raqamsiz) shriftdan, raqamni esa oddiy
 * shriftda o'zimiz chizamiz — natija hamma qurilmada bir xil.
 */
object AyahMark {
    const val ORNAMENT = "\u06DD"
    private val NUMBER = Regex("[\u0660-\u0669]{1,3}")

    fun isNumber(text: String): Boolean = text.isNotEmpty() && text.length <= 3 && text.all { it in '\u0660'..'\u0669' }

    /** Matndagi oyat raqamlarini inline belgiga aylantiradi (id: ayah1..ayah3, muqobil matn — raqamning o'zi). */
    fun annotate(text: String): AnnotatedString = buildAnnotatedString {
        var last = 0
        for (m in NUMBER.findAll(text)) {
            append(text.substring(last, m.range.first))
            appendInlineContent("ayah${m.value.length}", m.value)
            last = m.range.last + 1
        }
        append(text.substring(last))
    }

    private val ornamentPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val digitPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val bounds = android.graphics.Rect()
    private val digitBounds = android.graphics.Rect()

    /**
     * Bezakni [originX]/[baseline] nuqtasiga (shrift qanday chizsa, xuddi shunday) va uning markaziga raqamni chizadi.
     */
    fun DrawScope.drawMark(digits: String, typeface: Typeface?, textSizePx: Float, originX: Float, baseline: Float, color: Color) {
        val argb = color.toArgb()
        drawIntoCanvas { canvas ->
            val o = ornamentPaint
            o.typeface = typeface
            o.textSize = textSizePx
            o.color = argb
            canvas.nativeCanvas.drawText(ORNAMENT, originX, baseline, o)
            o.getTextBounds(ORNAMENT, 0, 1, bounds)
            if (bounds.isEmpty || digits.isEmpty()) return@drawIntoCanvas
            val cx = originX + bounds.exactCenterX()
            val cy = baseline + bounds.exactCenterY()
            val d = digitPaint
            d.typeface = Typeface.DEFAULT
            d.color = argb
            d.textSize = bounds.height() * if (digits.length >= 3) 0.42f else 0.46f
            d.getTextBounds(digits, 0, digits.length, digitBounds)
            val maxW = bounds.width() * 0.56f
            if (digitBounds.width() > maxW && digitBounds.width() > 0) {
                d.textSize = d.textSize * maxW / digitBounds.width()
                d.getTextBounds(digits, 0, digits.length, digitBounds)
            }
            canvas.nativeCanvas.drawText(digits, cx - digitBounds.exactCenterX(), cy - digitBounds.exactCenterY(), d)
        }
    }

    /** Bezakni [box] ichiga sig'diradi (inline matn uchun). */
    fun DrawScope.drawMarkInBox(digits: String, typeface: Typeface?, box: Rect, color: Color) {
        val probe = ornamentPaint
        probe.typeface = typeface
        probe.textSize = 100f
        probe.getTextBounds(ORNAMENT, 0, 1, bounds)
        if (bounds.isEmpty) return
        val scale = minOf(box.width / bounds.width(), box.height / bounds.height())
        val size = 100f * scale
        // 100px dagi chegaralarni masshtablab, bezak siyohini qutining markaziga qo'yamiz
        val originX = box.center.x - bounds.exactCenterX() * scale
        val baseline = box.center.y - bounds.exactCenterY() * scale
        drawMark(digits, typeface, size, originX, baseline, color)
    }
}

@Composable
fun rememberHafsTypeface(): Typeface? {
    val context = LocalContext.current
    return remember {
        try {
            ResourcesCompat.getFont(context, R.font.quran_hafs)
        } catch (e: Exception) {
            null
        }
    }
}

/** Oyat matni: raqamlar bezak ichida, hamma qurilmada to'g'ri tartibda. */
@Composable
fun QuranText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip
) {
    val typeface = rememberHafsTypeface()
    val annotated = remember(text) { AyahMark.annotate(text) }
    val inline = remember(color, typeface) {
        (1..3).associate { n ->
            "ayah$n" to InlineTextContent(Placeholder(0.82.em, 1.0.em, PlaceholderVerticalAlign.TextCenter)) { digits ->
                Canvas(Modifier.fillMaxSize()) {
                    with(AyahMark) { drawMarkInBox(digits, typeface, Rect(Offset.Zero, size), color) }
                }
            }
        }
    }
    Text(
        annotated, style = style, color = color, modifier = modifier, textAlign = textAlign,
        maxLines = maxLines, overflow = overflow, inlineContent = inline
    )
}
