package uz.abdulaziz.quronsanoq.ui.kit

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import uz.abdulaziz.quronsanoq.R
import uz.abdulaziz.quronsanoq.engine.HifzStatus
import uz.abdulaziz.quronsanoq.ui.theme.Sahifa

// ---------------------------------------------------------------- ikonka va bosish

@Composable
fun SIcon(@DrawableRes res: Int, modifier: Modifier = Modifier, tint: Color = Sahifa.colors.ink, size: Dp = 24.dp, contentDescription: String? = null) {
    Icon(painterResource(res), contentDescription = contentDescription, tint = tint, modifier = modifier.size(size))
}

/** Bosilganda sal kichrayish — yagona harakat effekti. */
@Composable
fun pressScale(interaction: MutableInteractionSource): Float {
    val pressed by interaction.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) 0.96f else 1f, tween(110), label = "press")
    return s
}

// ---------------------------------------------------------------- tugmalar

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    container: Color = Sahifa.colors.cover,
    content: Color = Sahifa.colors.onCover
) {
    val interaction = remember { MutableInteractionSource() }
    val s = pressScale(interaction)
    val bg = if (enabled) container else Sahifa.colors.line
    val fg = if (enabled) content else Sahifa.colors.inkSoft
    Row(
        modifier = modifier
            .scale(s)
            .heightIn(min = 56.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            SIcon(icon, tint = fg, size = 22.dp)
            Spacer(Modifier.width(10.dp))
        }
        FitText(text, Sahifa.type.button, fg, minScale = 0.7f)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    color: Color = Sahifa.colors.ink
) {
    val interaction = remember { MutableInteractionSource() }
    val s = pressScale(interaction)
    val fg = if (enabled) color else Sahifa.colors.inkSoft
    Row(
        modifier = modifier
            .scale(s)
            .heightIn(min = 52.dp)
            .clip(CircleShape)
            .border(1.5.dp, Sahifa.colors.line, CircleShape)
            .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            SIcon(icon, tint = fg, size = 20.dp)
            Spacer(Modifier.width(8.dp))
        }
        FitText(text, Sahifa.type.button, fg, minScale = 0.7f)
    }
}

@Composable
fun TextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Sahifa.colors.accent, enabled: Boolean = true) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = Sahifa.type.button, color = if (enabled) color else Sahifa.colors.inkSoft)
    }
}

@Composable
fun IconAction(
    @DrawableRes res: Int,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Sahifa.colors.ink,
    background: Color = Color.Transparent,
    size: Dp = 48.dp,
    iconSize: Dp = 24.dp,
    enabled: Boolean = true
) {
    val interaction = remember { MutableInteractionSource() }
    val s = pressScale(interaction)
    Box(
        modifier = modifier
            .scale(s)
            .size(size)
            .clip(CircleShape)
            .background(background)
            .clickable(interactionSource = interaction, indication = androidx.compose.material3.ripple(), enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        SIcon(res, tint = if (enabled) tint else tint.copy(alpha = 0.4f), size = iconSize, contentDescription = contentDescription)
    }
}

// ---------------------------------------------------------------- karta va qator

@Composable
fun SCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    color: Color = Sahifa.colors.card,
    border: Boolean = true,
    padding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val base = modifier
        .clip(shape)
        .background(color)
        .let { if (border) it.border(1.dp, Sahifa.colors.line, shape) else it }
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
        .padding(padding)
    Column(base, content = content)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    titleStyle: TextStyle = Sahifa.type.name,
    titleColor: Color = Sahifa.colors.ink,
    minHeight: Dp = 62.dp,
    maxTitleLines: Int = 2
) {
    val clickMod = if (onClick != null || onLongClick != null) {
        Modifier.combinedClickable(onClick = { onClick?.invoke() }, onLongClick = onLongClick)
    } else {
        Modifier
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .then(clickMod)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            leading()
            Spacer(Modifier.width(14.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = titleStyle, color = titleColor, maxLines = maxTitleLines, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, style = Sahifa.type.label, color = Sahifa.colors.inkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
fun SDivider(modifier: Modifier = Modifier, inset: Dp = 0.dp) {
    Box(
        modifier
            .padding(start = inset)
            .fillMaxWidth()
            .height(1.dp)
            .background(Sahifa.colors.line)
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 18.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text, style = Sahifa.type.heading, color = Sahifa.colors.ink, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) TextAction(action, onAction)
    }
}

// ---------------------------------------------------------------- sarlavhalar

/** Yashil muqova sarlavhasi: asosiy rang katta joyni egallaydi. */
/**
 * Bir marta (yoki [key] o'zgarganda) fonda yuklanadigan qiymat. produceState'ga o'xshaydi:
 * yangi qiymat kelguncha eskisi ko'rinib turadi.
 */
@Composable
fun <T> rememberLoaded(initial: T, key: Any?, load: suspend () -> T): State<T> {
    val state = remember { mutableStateOf(initial) }
    LaunchedEffect(key) { state.value = load() }
    return state
}

/**
 * Sig'magan matn kesilmaydi — shrifti bosqichma-bosqich kichrayadi (eng kamida [minScale]).
 * Sarlavha, tanlagich va katta sonlar uchun (kichik ekran va katta yozuvda).
 */
@Composable
fun FitText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = 1,
    minScale: Float = 0.7f,
    textAlign: TextAlign? = null
) {
    var scale by remember(text, style) { mutableFloatStateOf(1f) }
    var ready by remember(text, style) { mutableStateOf(false) }
    val scaled = style.copy(
        fontSize = style.fontSize * scale,
        lineHeight = if (style.lineHeight.isSpecified) style.lineHeight * scale else style.lineHeight
    )
    Text(
        text,
        style = scaled,
        color = color,
        maxLines = maxLines,
        softWrap = maxLines > 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign,
        modifier = modifier.drawWithContent { if (ready) drawContent() },
        onTextLayout = { r ->
            if (r.hasVisualOverflow && scale > minScale) {
                scale = (scale * 0.9f).coerceAtLeast(minScale)
            } else {
                ready = true
            }
        }
    )
}

@Composable
fun CoverHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottom: (@Composable ColumnScope.() -> Unit)? = null
) {
    val c = Sahifa.colors
    Column(
        modifier
            .fillMaxWidth()
            .background(c.cover)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(bottom = if (bottom != null) 16.dp else 12.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 6.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                FitText(title, Sahifa.type.title, c.onCover, minScale = 0.62f)
                if (subtitle != null) {
                    Text(subtitle, style = Sahifa.type.label, color = c.goldBright, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            actions()
        }
        if (bottom != null) {
            Spacer(Modifier.height(10.dp))
            bottom()
        }
    }
}

/** Ichki ekranlar sarlavhasi: varaq rangida, orqaga tugmasi bilan. */
@Composable
fun PaperTopBar(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    background: Color = Sahifa.colors.paper,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val c = Sahifa.colors
    Row(
        modifier
            .fillMaxWidth()
            .background(background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .heightIn(min = 64.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconAction(R.drawable.ic_back, stringResource(R.string.cd_back), onBack)
        } else {
            Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
            FitText(title, Sahifa.type.heading.copy(fontSize = 21.sp), c.ink, minScale = 0.75f)
            if (subtitle != null) Text(subtitle, style = Sahifa.type.small, color = c.inkSoft, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        actions()
    }
}

// ---------------------------------------------------------------- shakllar: yulduz va lenta

/** 8 qirrali yulduz (rub' al-hizb ۞) ichida raqam — sura raqami uchun. */
@Composable
fun StarBadge(number: Int, modifier: Modifier = Modifier, size: Dp = 44.dp, color: Color = Sahifa.colors.gold, textColor: Color = Sahifa.colors.ink) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val r = this.size.minDimension / 2f
            val path = starPath(center, r * 0.98f, r * 0.80f)
            drawPath(path, color, style = Stroke(width = 1.6.dp.toPx()))
        }
        Text(
            number.toString(),
            style = Sahifa.type.label.copy(fontFamily = uz.abdulaziz.quronsanoq.ui.theme.SerifFont, fontSize = if (number >= 100) 13.sp else 15.sp),
            color = textColor
        )
    }
}

fun starPath(center: Offset, outer: Float, inner: Float, points: Int = 8): Path {
    val p = Path()
    val n = points * 2
    for (i in 0 until n) {
        val r = if (i % 2 == 0) outer else inner
        val a = -PI / 2 + i * PI / points
        val x = center.x + (r * cos(a)).toFloat()
        val y = center.y + (r * sin(a)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    return p
}

/** Xatcho'p lenta: pastida V kesik. */
class RibbonShape(private val notch: Float = 0.28f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val p = Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width, size.height)
            lineTo(size.width / 2f, size.height * (1f - notch))
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(p)
    }
}

@Composable
fun Ribbon(modifier: Modifier = Modifier, color: Color = Sahifa.colors.ribbon, width: Dp = 14.dp, height: Dp = 22.dp) {
    Box(modifier.size(width, height).background(color, RibbonShape()))
}

// ---------------------------------------------------------------- foiz

@Composable
fun LinearMeter(
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color = Sahifa.colors.accent,
    track: Color = Sahifa.colors.line,
    height: Dp = 8.dp
) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(450), label = "meter")
    Canvas(modifier.fillMaxWidth().height(height)) {
        val h = this.size.height
        drawLine(track, Offset(h / 2, h / 2), Offset(this.size.width - h / 2, h / 2), strokeWidth = h, cap = StrokeCap.Round)
        if (f > 0f) {
            val end = h / 2 + (this.size.width - h) * f
            drawLine(color, Offset(h / 2, h / 2), Offset(end, h / 2), strokeWidth = h, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun RingMeter(
    fraction: Float,
    modifier: Modifier = Modifier,
    stroke: Dp = 10.dp,
    color: Color = Sahifa.colors.goldBright,
    track: Color = Sahifa.colors.coverDeep,
    content: @Composable BoxScope.() -> Unit
) {
    val f by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(600), label = "ring")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val w = stroke.toPx()
            val d = this.size.minDimension - w
            val tl = Offset((this.size.width - d) / 2, (this.size.height - d) / 2)
            drawArc(track, 0f, 360f, false, tl, Size(d, d), style = Stroke(w))
            if (f > 0f) drawArc(color, -90f, 360f * f, false, tl, Size(d, d), style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

// ---------------------------------------------------------------- tanlovlar

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, onCover: Boolean = false) {
    val c = Sahifa.colors
    val track = if (onCover) c.coverDeep else c.cardAlt
    Row(
        modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(track)
            .padding(4.dp)
    ) {
        options.forEachIndexed { i, label ->
            val sel = i == selected
            val bg = when {
                sel && onCover -> c.goldBright
                sel -> c.card
                else -> Color.Transparent
            }
            val fg = when {
                sel && onCover -> c.coverDeep
                sel -> c.ink
                onCover -> c.onCoverSoft
                else -> c.inkSoft
            }
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 44.dp)
                    .clip(CircleShape)
                    .background(bg)
                    .clickable(role = Role.Tab) { onSelect(i) },
                contentAlignment = Alignment.Center
            ) {
                FitText(
                    label, Sahifa.type.label.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), fg,
                    Modifier.padding(horizontal = 6.dp), minScale = 0.72f
                )
            }
        }
    }
}

@Composable
fun SChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, @DrawableRes icon: Int? = null) {
    val c = Sahifa.colors
    Row(
        modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(if (selected) c.cover else c.card)
            .border(1.dp, if (selected) c.cover else c.line, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            SIcon(icon, tint = if (selected) c.goldBright else c.inkSoft, size = 18.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = Sahifa.type.label, color = if (selected) c.onCover else c.ink, maxLines = 1)
    }
}

@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onCover: Boolean = false,
    focusRequester: FocusRequester? = null,
    onSearch: (() -> Unit)? = null
) {
    val c = Sahifa.colors
    val bg = if (onCover) c.coverDeep else c.card
    val fg = if (onCover) c.onCover else c.ink
    val hint = if (onCover) c.onCoverSoft else c.inkSoft
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .clip(CircleShape)
            .background(bg)
            .let { if (onCover) it else it.border(1.dp, c.line, CircleShape) }
            .padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SIcon(R.drawable.ic_search, tint = hint, size = 22.dp)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (value.isEmpty()) FitText(placeholder, Sahifa.type.body, hint, minScale = 0.8f)
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = Sahifa.type.body.copy(color = fg),
                cursorBrush = SolidColor(if (onCover) c.goldBright else c.accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
                modifier = Modifier.fillMaxWidth().let { m -> if (focusRequester != null) m.focusRequester(focusRequester) else m }
            )
        }
        if (value.isNotEmpty()) {
            IconAction(R.drawable.ic_close, stringResource(R.string.cd_clear), { onValueChange("") }, tint = hint, size = 44.dp, iconSize = 20.dp)
        }
    }
}

// ---------------------------------------------------------------- holatlar

@Composable
fun EmptyState(
    @DrawableRes icon: Int,
    title: String,
    modifier: Modifier = Modifier,
    text: String? = null,
    action: String? = null,
    onAction: (() -> Unit)? = null
) {
    val c = Sahifa.colors
    Column(modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(72.dp).clip(CircleShape).background(c.goldTint), contentAlignment = Alignment.Center) {
            SIcon(icon, tint = c.gold, size = 34.dp)
        }
        Spacer(Modifier.height(16.dp))
        Text(title, style = Sahifa.type.name, color = c.ink, textAlign = TextAlign.Center)
        if (text != null) {
            Spacer(Modifier.height(6.dp))
            Text(text, style = Sahifa.type.body, color = c.inkSoft, textAlign = TextAlign.Center)
        }
        if (action != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            PrimaryButton(action, onAction)
        }
    }
}

/** Yodlash holati: belgi + so'z (faqat rang emas). */
@Composable
fun StatusTag(status: HifzStatus, weak: Boolean, modifier: Modifier = Modifier) {
    val c = Sahifa.colors
    val (icon, label, fg, bg) = when {
        status == HifzStatus.MEMORIZED && weak -> Quad(R.drawable.ic_warning, R.string.hifz_status_weak, c.weak, c.weakTint)
        status == HifzStatus.MEMORIZED -> Quad(R.drawable.ic_check_circle, R.string.hifz_status_memorized, c.done, c.doneTint)
        status == HifzStatus.LEARNING -> Quad(R.drawable.ic_hourglass, R.string.hifz_status_learning, c.learning, c.learningTint)
        else -> Quad(R.drawable.ic_minus, R.string.hifz_status_none, c.inkSoft, c.cardAlt)
    }
    Pill(stringResource(label), fg, bg, icon, modifier)
}

private data class Quad(val icon: Int, val label: Int, val fg: Color, val bg: Color)

@Composable
fun Pill(text: String, color: Color, background: Color, @DrawableRes icon: Int? = null, modifier: Modifier = Modifier, maxLines: Int = 1) {
    // Bir qatorli — kapsula; uzun matn (manba) bir necha qatorga o'raladi, burchagi yumshoq to'rtburchak
    val shape = if (maxLines > 1) RoundedCornerShape(12.dp) else CircleShape
    Row(
        modifier.clip(shape).background(background).padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            SIcon(icon, tint = color, size = 16.dp)
            Spacer(Modifier.width(5.dp))
        }
        if (maxLines == 1) {
            FitText(text, Sahifa.type.small.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color, minScale = 0.75f)
        } else {
            Text(
                text, style = Sahifa.type.small.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold), color = color,
                maxLines = maxLines, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun Stepper(
    value: Int,
    onChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
    step: Int = 1,
    format: (Int) -> String = { it.toString() }
) {
    val c = Sahifa.colors
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        IconAction(R.drawable.ic_minus, stringResource(R.string.cd_less), { onChange((value - step).coerceIn(range)) }, background = c.cardAlt, size = 44.dp, iconSize = 20.dp, enabled = value > range.first)
        Text(
            format(value),
            style = Sahifa.type.name.copy(fontFamily = uz.abdulaziz.quronsanoq.ui.theme.SerifFont),
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(64.dp)
        )
        IconAction(R.drawable.ic_plus, stringResource(R.string.cd_more), { onChange((value + step).coerceIn(range)) }, background = c.cardAlt, size = 44.dp, iconSize = 20.dp, enabled = value < range.last)
    }
}

@Composable
fun SSwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, subtitle: String? = null) {
    val c = Sahifa.colors
    SRow(
        title = title,
        subtitle = subtitle,
        modifier = modifier,
        onClick = { onChange(!checked) },
        titleStyle = Sahifa.type.bodyStrong,
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = onChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = c.onCover, checkedTrackColor = c.cover, checkedBorderColor = c.cover,
                    uncheckedThumbColor = c.inkSoft, uncheckedTrackColor = c.cardAlt, uncheckedBorderColor = c.line
                )
            )
        }
    )
}

// ---------------------------------------------------------------- varaq, oyna, xabar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SahifaSheet(onDismiss: () -> Unit, skipPartial: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val c = Sahifa.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = skipPartial),
        containerColor = c.card,
        contentColor = c.ink,
        scrimColor = Color.Black.copy(alpha = 0.45f),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(Modifier.padding(top = 10.dp, bottom = 6.dp).size(40.dp, 5.dp).clip(CircleShape).background(c.line))
        }
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 16.dp), content = content)
    }
}

@Composable
fun SahifaDialog(
    title: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    text: String? = null,
    dismiss: String? = null,
    danger: Boolean = false,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    val c = Sahifa.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        containerColor = c.card,
        titleContentColor = c.ink,
        textContentColor = c.inkSoft,
        shape = RoundedCornerShape(24.dp),
        title = { Text(title, style = Sahifa.type.heading) },
        text = if (text != null || content != null) {
            {
                Column {
                    if (text != null) Text(text, style = Sahifa.type.body, color = c.inkSoft)
                    if (content != null) {
                        if (text != null) Spacer(Modifier.height(12.dp))
                        content()
                    }
                }
            }
        } else {
            null
        },
        confirmButton = { TextAction(confirm, onConfirm, color = if (danger) c.error else c.accent) },
        dismissButton = if (dismiss != null) {
            { TextAction(dismiss, onDismiss, color = c.inkSoft) }
        } else {
            null
        }
    )
}

@Composable
fun SnackHost(state: SnackbarHostState, modifier: Modifier = Modifier) {
    val c = Sahifa.colors
    SnackbarHost(state, modifier) { data ->
        Snackbar(
            modifier = Modifier.padding(horizontal = 12.dp),
            containerColor = c.coverDeep,
            contentColor = c.onCover,
            actionContentColor = c.goldBright,
            shape = RoundedCornerShape(16.dp),
            action = data.visuals.actionLabel?.let { label ->
                { TextAction(label, { data.performAction() }, color = c.goldBright) }
            }
        ) {
            Text(data.visuals.message, style = Sahifa.type.label, color = c.onCover)
        }
    }
}

/** Katta son va ostida izoh (statistika, hifz). */
@Composable
fun NumberTile(value: String, label: String, modifier: Modifier = Modifier, color: Color = Sahifa.colors.ink) {
    Column(modifier) {
        FitText(value, Sahifa.type.number, color, minScale = 0.6f)
        Text(label, style = Sahifa.type.small, color = Sahifa.colors.inkSoft, maxLines = 2)
    }
}

@Composable
fun SurfaceBox(modifier: Modifier = Modifier, color: Color = Sahifa.colors.card, content: @Composable BoxScope.() -> Unit) {
    Surface(modifier, color = color, shape = RoundedCornerShape(20.dp), border = BorderStroke(1.dp, Sahifa.colors.line)) {
        Box(content = content)
    }
}
