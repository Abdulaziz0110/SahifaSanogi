package uz.abdulaziz.quronsanoq.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Mushaf ruhidagi palitra: chuqur zumrad, eski oltin, iliq qog'oz.
private val Emerald900 = Color(0xFF0B3D33)
private val Emerald700 = Color(0xFF0F5B4E)
private val Emerald500 = Color(0xFF1F7A66)
private val Emerald200 = Color(0xFF8FD3BF)
private val Emerald100 = Color(0xFFCDEDE3)
private val Gold600 = Color(0xFFB08A22)
private val Gold300 = Color(0xFFE6C56A)
private val Gold100 = Color(0xFFF6E7BC)
private val Paper = Color(0xFFFBF7EE)
private val PaperDeep = Color(0xFFF3ECDD)
private val Ink = Color(0xFF1B1A17)
private val InkSoft = Color(0xFF5E5A50)
private val Night = Color(0xFF0C1412)
private val NightSurface = Color(0xFF131E1B)
private val NightHigh = Color(0xFF1B2925)

private val LightColors = lightColorScheme(
    primary = Emerald700,
    onPrimary = Color.White,
    primaryContainer = Emerald100,
    onPrimaryContainer = Emerald900,
    secondary = Emerald500,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDEFE8),
    onSecondaryContainer = Emerald900,
    tertiary = Gold600,
    onTertiary = Color.White,
    tertiaryContainer = Gold100,
    onTertiaryContainer = Color(0xFF3D2E00),
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = PaperDeep,
    onSurfaceVariant = InkSoft,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFFCF5),
    surfaceContainer = Color(0xFFF7F1E4),
    surfaceContainerHigh = PaperDeep,
    surfaceContainerHighest = Color(0xFFECE3D0),
    outline = Color(0xFFB9B09C),
    outlineVariant = Color(0xFFDDD4C1),
    error = Color(0xFFB3261E)
)

private val DarkColors = darkColorScheme(
    primary = Emerald200,
    onPrimary = Emerald900,
    primaryContainer = Color(0xFF1C4A40),
    onPrimaryContainer = Emerald100,
    secondary = Color(0xFF9FCFC0),
    onSecondary = Emerald900,
    secondaryContainer = Color(0xFF203A34),
    onSecondaryContainer = Emerald100,
    tertiary = Gold300,
    onTertiary = Color(0xFF3D2E00),
    tertiaryContainer = Color(0xFF4A3B10),
    onTertiaryContainer = Gold100,
    background = Night,
    onBackground = Color(0xFFE7E3D8),
    surface = Night,
    onSurface = Color(0xFFE7E3D8),
    surfaceVariant = NightHigh,
    onSurfaceVariant = Color(0xFFB7B2A5),
    surfaceContainerLowest = Color(0xFF09100E),
    surfaceContainerLow = Color(0xFF111A17),
    surfaceContainer = NightSurface,
    surfaceContainerHigh = NightHigh,
    surfaceContainerHighest = Color(0xFF24332E),
    outline = Color(0xFF6F7A75),
    outlineVariant = Color(0xFF34423D),
    error = Color(0xFFF2B8B5)
)

/** Sanoq foiziga qarab ishlatiladigan ranglar (betlar to'ri, juz xaritasi). */
@Immutable
data class ProgressPalette(
    val none: Color,
    val low: Color,
    val mid: Color,
    val high: Color,
    val done: Color,
    val onDone: Color,
    val onOther: Color
)

private val LightProgress = ProgressPalette(
    none = Color(0xFFEFE8D8),
    low = Color(0xFFF2D4C4),
    mid = Color(0xFFF3E0A6),
    high = Color(0xFFBFE3CF),
    done = Emerald700,
    onDone = Color.White,
    onOther = Ink
)

private val DarkProgress = ProgressPalette(
    none = Color(0xFF1E2A26),
    low = Color(0xFF4A2B22),
    mid = Color(0xFF4A3E1A),
    high = Color(0xFF1F4A3B),
    done = Emerald200,
    onDone = Emerald900,
    onOther = Color(0xFFE7E3D8)
)

val LocalProgressPalette = staticCompositionLocalOf { LightProgress }

private val AppTypography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.copy(fontWeight = FontWeight.SemiBold),
        headlineLarge = base.headlineLarge.copy(fontWeight = FontWeight.SemiBold),
        headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold)
    )
}

/** Sekundomer raqamlari uchun: teng kenglikdagi raqamlar sakramaydi. */
val TimerTextStyle = TextStyle(
    fontFamily = FontFamily.Default,
    fontWeight = FontWeight.Light,
    fontSize = 64.sp,
    letterSpacing = (-1).sp,
    fontFeatureSettings = "tnum"
)

val NumberTextStyle = TextStyle(fontFeatureSettings = "tnum")

@Composable
fun SahifaTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val palette = if (darkTheme) DarkProgress else LightProgress
    CompositionLocalProvider(LocalProgressPalette provides palette) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            content = content
        )
    }
}
