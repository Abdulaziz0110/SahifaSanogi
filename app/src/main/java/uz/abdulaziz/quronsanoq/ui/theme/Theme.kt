package uz.abdulaziz.quronsanoq.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import uz.abdulaziz.quronsanoq.R

/** Matn: Manrope. Sarlavha va raqamlar: Literata. Ikkala shrift ham tabular raqamli qilib yasalgan (tools/gen_fonts.py). */
val TextFont = FontFamily(
    Font(R.font.sahifa_text, FontWeight.Normal),
    Font(R.font.sahifa_text_medium, FontWeight.Medium),
    Font(R.font.sahifa_text_medium, FontWeight.SemiBold),
    Font(R.font.sahifa_text_bold, FontWeight.Bold)
)

val SerifFont = FontFamily(
    Font(R.font.sahifa_serif, FontWeight.Normal),
    Font(R.font.sahifa_serif, FontWeight.Medium),
    Font(R.font.sahifa_serif_bold, FontWeight.SemiBold),
    Font(R.font.sahifa_serif_bold, FontWeight.Bold)
)

/** KFGQPC Uthmanic Script HAFS — mushaf matni. */
val QuranFont = FontFamily(Font(R.font.quran_hafs, FontWeight.Normal))

/** Amiri — duolar (hadisdagi matn, tinish belgilari bilan). */
val DuaFont = FontFamily(Font(R.font.dua_amiri, FontWeight.Normal))

@Immutable
data class SahifaType(
    val display: TextStyle,
    val number: TextStyle,
    val title: TextStyle,
    val heading: TextStyle,
    val name: TextStyle,
    val body: TextStyle,
    val bodyStrong: TextStyle,
    val label: TextStyle,
    val small: TextStyle,
    val button: TextStyle
)

private val trim = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

fun sahifaType(scale: Float = 1f) = SahifaType(
    display = TextStyle(fontFamily = SerifFont, fontWeight = FontWeight.Bold, fontSize = (44 * scale).sp, lineHeight = (50 * scale).sp),
    number = TextStyle(fontFamily = SerifFont, fontWeight = FontWeight.Bold, fontSize = (30 * scale).sp, lineHeight = (36 * scale).sp),
    title = TextStyle(fontFamily = SerifFont, fontWeight = FontWeight.Bold, fontSize = (26 * scale).sp, lineHeight = (32 * scale).sp),
    heading = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Bold, fontSize = (20 * scale).sp, lineHeight = (26 * scale).sp),
    name = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Bold, fontSize = (18 * scale).sp, lineHeight = (24 * scale).sp),
    body = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Normal, fontSize = (17 * scale).sp, lineHeight = (25 * scale).sp, lineHeightStyle = trim),
    bodyStrong = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.SemiBold, fontSize = (17 * scale).sp, lineHeight = (25 * scale).sp),
    label = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Medium, fontSize = (15 * scale).sp, lineHeight = (20 * scale).sp),
    small = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Medium, fontSize = (13 * scale).sp, lineHeight = (18 * scale).sp),
    button = TextStyle(fontFamily = TextFont, fontWeight = FontWeight.Bold, fontSize = (17 * scale).sp, lineHeight = (22 * scale).sp)
)

val LocalPalette = staticCompositionLocalOf { LightPalette }
val LocalType = staticCompositionLocalOf { sahifaType() }

object Sahifa {
    val colors: Palette
        @Composable get() = LocalPalette.current
    val type: SahifaType
        @Composable get() = LocalType.current
}

/** @param mode 0 — tizim, 1 — yorug', 2 — qorong'i. */
@Composable
fun SahifaTheme(mode: Int = 0, content: @Composable () -> Unit) {
    val dark = when (mode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val p = if (dark) DarkPalette else LightPalette
    val scheme = if (dark) {
        darkColorScheme(
            primary = p.accent, onPrimary = p.onAccent, primaryContainer = p.accentTint, onPrimaryContainer = p.ink,
            secondary = p.gold, onSecondary = p.coverDeep, secondaryContainer = p.goldTint, onSecondaryContainer = p.ink,
            tertiary = p.ribbon, onTertiary = p.onRibbon, background = p.paper, onBackground = p.ink,
            surface = p.card, onSurface = p.ink, surfaceVariant = p.cardAlt, onSurfaceVariant = p.inkSoft,
            surfaceContainer = p.card, surfaceContainerHigh = p.cardAlt, surfaceContainerHighest = p.cardAlt,
            surfaceContainerLow = p.card, surfaceContainerLowest = p.paper,
            outline = p.line, outlineVariant = p.line, error = p.error, onError = Color.Black,
            inverseSurface = p.ink, inverseOnSurface = p.paper, scrim = Color.Black
        )
    } else {
        lightColorScheme(
            primary = p.accent, onPrimary = p.onAccent, primaryContainer = p.accentTint, onPrimaryContainer = p.ink,
            secondary = p.gold, onSecondary = Color.White, secondaryContainer = p.goldTint, onSecondaryContainer = p.ink,
            tertiary = p.ribbon, onTertiary = p.onRibbon, background = p.paper, onBackground = p.ink,
            surface = p.card, onSurface = p.ink, surfaceVariant = p.cardAlt, onSurfaceVariant = p.inkSoft,
            surfaceContainer = p.card, surfaceContainerHigh = p.cardAlt, surfaceContainerHighest = p.cardAlt,
            surfaceContainerLow = p.card, surfaceContainerLowest = p.paper,
            outline = p.line, outlineVariant = p.line, error = p.error, onError = Color.White,
            inverseSurface = p.coverDeep, inverseOnSurface = p.onCover, scrim = Color.Black
        )
    }
    val t = sahifaType()
    val typography = Typography(
        displayLarge = t.display, displayMedium = t.display, displaySmall = t.number,
        headlineLarge = t.title, headlineMedium = t.title, headlineSmall = t.heading,
        titleLarge = t.heading, titleMedium = t.name, titleSmall = t.bodyStrong,
        bodyLarge = t.body, bodyMedium = t.body, bodySmall = t.label,
        labelLarge = t.button, labelMedium = t.label, labelSmall = t.small
    )
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(20.dp), extraLarge = RoundedCornerShape(28.dp)
    )
    MaterialTheme(colorScheme = scheme, typography = typography, shapes = shapes) {
        CompositionLocalProvider(LocalPalette provides p, LocalType provides t, content = content)
    }
}

/** O'quvchi (mushaf beti) ranglari: 0 — oq varaq, 1 — sepiya, 2 — tungi. */
@Immutable
data class PageColors(
    val paper: Color,
    val ink: Color,
    val frame: Color,
    val highlight: Color,
    val playing: Color,
    val test: Color,
    val soft: Color,
    val dark: Boolean,
    /** Oyat belgisi halqasi va raqami, ichki foni. */
    val marker: Color,
    val markerFill: Color,
    /** Sura sarlavhasi ramkasi va yozuv maydoni foni. */
    val header: Color,
    val headerFill: Color
)

fun pageColors(readerTheme: Int, p: Palette): PageColors = when {
    readerTheme == 2 || (readerTheme == 0 && p.isDark) -> PageColors(
        paper = DarkPalette.pagePaper, ink = DarkPalette.pageInk, frame = DarkPalette.pageFrame,
        highlight = DarkPalette.pageHighlight, playing = Color(0xFF1F4A3C), test = DarkPalette.pageTest,
        soft = DarkPalette.inkSoft, dark = true,
        marker = Color(0xFF6CC4A4), markerFill = Color(0xFF14302A), header = Color(0xFF6CC4A4), headerFill = Color(0xFF122A24)
    )
    readerTheme == 1 -> PageColors(
        paper = Color(0xFFF4EAD2), ink = Color(0xFF33281A), frame = Color(0xFF9C7526),
        highlight = Color(0xFFE9D08C), playing = Color(0xFFCFE3D3), test = Color(0xFFE2D3B0),
        soft = Color(0xFF65563E), dark = false,
        marker = Color(0xFF2C6A4E), markerFill = Color(0xFFEBE6CC), header = Color(0xFF2C6A4E), headerFill = Color(0xFFEDE3C4)
    )
    else -> PageColors(
        paper = LightPalette.pagePaper, ink = LightPalette.pageInk, frame = LightPalette.pageFrame,
        highlight = LightPalette.pageHighlight, playing = Color(0xFFD3EAD9), test = LightPalette.pageTest,
        soft = LightPalette.inkSoft, dark = false,
        marker = Color(0xFF1B6B55), markerFill = Color(0xFFE6F2EC), header = Color(0xFF1B6B55), headerFill = Color(0xFFF1F6F0)
    )
}
