package com.kevinxu.remaidata.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.data.model.ChartType
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.ui.theme.Mai
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ChevronForward

/** Horizontal margin shared by every page. */
val PageMargin = 20.dp

@Composable
fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = clickable(
    interactionSource = remember { MutableInteractionSource() },
    indication = null,
    onClick = onClick,
)

/** Text in the numeral face. */
@Composable
fun Num(text: String, size: TextUnit, modifier: Modifier = Modifier, color: Color = Mai.palette.ink) {
    Text(text, modifier, style = Mai.numerals(size, color), maxLines = 1, softWrap = false)
}

/** Number that rolls to its next value like a counter wheel. */
@Composable
fun RollingNum(text: String, size: TextUnit, modifier: Modifier = Modifier, color: Color = Mai.palette.ink) {
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it * 2 / 3 } + fadeIn(tween(200))) togetherWith
                (slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { -it * 2 / 3 } + fadeOut(tween(120))) using
                SizeTransform(clip = false)
        },
        contentAlignment = Alignment.CenterEnd,
        modifier = modifier,
        label = "rollingNum",
    ) { Num(it, size, color = color) }
}

/** A number with what it counts below it. */
@Composable
fun Figure(label: String, value: String) {
    Column {
        RollingNum(value, 20.sp)
        Text(label, fontSize = 12.sp, color = Mai.palette.sub, modifier = Modifier.padding(top = 2.dp))
    }
}

/** What hides the first page while the app starts. Whatever would move into place behind it is to be there already. */
class Curtain(var isDown: Boolean)

val LocalCurtain = staticCompositionLocalOf { Curtain(isDown = false) }

/** Runs up to [target], from nothing the first time. Whoever scrolls away and back, or returns to the page, finds it there. */
@Composable
fun grownTo(target: Float, millis: Int = 700): State<Float> {
    val curtain = LocalCurtain.current
    var reached by rememberSaveable { mutableFloatStateOf(if (curtain.isDown) target else 0f) }
    val value = remember { Animatable(reached) }
    LaunchedEffect(target) {
        reached = target
        if (curtain.isDown) value.snapTo(target) else value.animateTo(target, tween(millis, easing = FastOutSlowInEasing))
    }
    return value.asState()
}

/** Integer that counts to its target. */
@Composable
fun CountingNum(value: Int, size: TextUnit, modifier: Modifier = Modifier, color: Color = Mai.palette.ink) {
    val shown by grownTo(value.toFloat())
    Num(shown.roundToInt().toString(), size, modifier, color)
}

/** Pulls a large left-aligned number onto the page margin; fixed-width digits carry space on their left. */
fun Modifier.opticalStart(size: TextUnit): Modifier = offset { IntOffset(-(size.toPx() * 0.055f).roundToInt(), 0) }

/** Achievement rate with a small percent sign. */
@Composable
fun Achievement(value: Double, size: TextUnit, modifier: Modifier = Modifier, color: Color = Mai.palette.ink) {
    Text(
        text = buildAnnotatedString {
            append(formatAchievement(value).dropLast(1))
            withStyle(SpanStyle(fontSize = size * 0.62f)) { append(" %") }
        },
        modifier = modifier,
        style = Mai.numerals(size, color),
        maxLines = 1,
        softWrap = false,
    )
}

/** Constant on a solid block in its difficulty's color. */
@Composable
fun DifficultyTag(text: String, difficulty: Difficulty, modifier: Modifier = Modifier) {
    val tone = Mai.tone(difficulty)
    Box(
        modifier.widthIn(min = 38.dp).clip(RoundedCornerShape(4.dp)).background(tone.block).padding(horizontal = 6.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center,
    ) { Num(text, 13.sp, color = tone.onBlock) }
}

/** "DX" or "SD" mark that tells apart the two chart sets of a song. */
@Composable
fun TypeMark(type: ChartType, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(3.dp)).background(Mai.palette.fill).padding(horizontal = 4.dp, vertical = 1.dp)) {
        Num(if (type == ChartType.DX) "DX" else "SD", 11.sp, color = Mai.palette.sub)
    }
}

/** Tab that carries the total of the list it shows. */
@Composable
fun RowScope.TotalTab(label: String, total: Int, selected: Boolean, onClick: () -> Unit) {
    val p = Mai.palette
    val color by animateColorAsState(if (selected) p.ink else p.sub, label = "tabText")
    val edge by animateColorAsState(if (selected) p.ink else p.fill, label = "tabEdge")
    Column(
        Modifier.weight(1f).selectable(
            selected = selected,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.Tab,
            onClick = onClick,
        ),
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 15.sp, color = color, modifier = Modifier.weight(1f))
            CountingNum(total, 22.sp, color = color)
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(edge))
    }
}

/** Option in a set. Selected options are solid ink. */
@Composable
fun Choice(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = Mai.palette
    val fill by animateColorAsState(if (selected) p.ink else p.fill, tween(160), label = "choiceFill")
    val text by animateColorAsState(if (selected) p.page else p.ink, tween(160), label = "choiceText")
    Box(
        modifier
            .height(36.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(fill)
            .selectable(selected = selected, role = Role.Button, onClick = onClick)
            .padding(horizontal = 13.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, fontSize = 14.sp, color = text, maxLines = 1) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChoiceFlow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

/** Name of a main page, at the top of its list. */
@Composable
fun PageTitle(text: String) {
    Text(
        text,
        fontSize = 26.sp,
        fontWeight = FontWeight.Bold,
        color = Mai.palette.ink,
        modifier = Modifier.padding(horizontal = PageMargin).padding(top = 16.dp, bottom = 12.dp),
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: String? = null, top: Dp = 28.dp) {
    Row(
        modifier.fillMaxWidth().padding(start = PageMargin, end = PageMargin, top = top, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Mai.palette.ink, modifier = Modifier.weight(1f))
        if (trailing != null) Num(trailing, 15.sp, color = Mai.palette.sub)
    }
}

/** Side margin of the [LineItem]s below: the page's, or a smaller one inside a [Block]. */
private val LocalLineMargin = compositionLocalOf { PageMargin }

/** Solid block that holds lines belonging together. */
@Composable
fun Block(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(LocalLineMargin provides if (Mai.palette.lit) 18.dp else 16.dp) {
        Column(
            modifier.padding(horizontal = PageMargin).fillMaxWidth()
                .then(if (Mai.palette.lit) Modifier.glass() else Modifier.clip(RoundedCornerShape(10.dp)).background(Mai.palette.fill)),
            content = content,
        )
    }
}

/** Quiet heading over a [Block]. */
@Composable
fun BlockTitle(text: String, top: Dp = 22.dp) {
    Text(
        text,
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        color = Mai.palette.sub,
        modifier = Modifier.padding(horizontal = PageMargin).padding(top = top, bottom = 8.dp),
    )
}

/** Line that does something in place. [action] names it on the right and gives way to a ring while [busy]. */
@Composable
fun ActionItem(title: String, note: String, action: String, busy: Boolean, onClick: () -> Unit) {
    LineItem(title, note = note, onClick = onClick) {
        AnimatedContent(
            targetState = busy,
            transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
            contentAlignment = Alignment.CenterEnd,
            label = "action",
        ) { if (it) Ring(20.dp) else InsetLabel(action) }
    }
}

/** Looks like a small button on a [Block]; the click belongs to whatever holds it. */
@Composable
fun InsetLabel(text: String, modifier: Modifier = Modifier, color: Color = Mai.palette.ink) {
    Box(
        modifier.height(32.dp).clip(RoundedCornerShape(7.dp)).background(Mai.palette.ink.copy(alpha = 0.08f)).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = color, maxLines = 1) }
}

/** List line that switches something on or off; the whole line is the control. */
@Composable
fun ToggleItem(title: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, note: String? = null) {
    LineItem(
        title = title,
        note = note,
        modifier = modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
    ) { Switch(checked = checked, onCheckedChange = null) }
}

/** One line of a list: title and optional note on the left, anything on the right. */
@Composable
fun LineItem(
    title: String,
    modifier: Modifier = Modifier,
    note: String? = null,
    titleColor: Color = Mai.palette.ink,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 56.dp)
            .padding(horizontal = LocalLineMargin.current, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 16.sp, color = titleColor)
            if (note != null) Text(note, fontSize = 13.sp, color = Mai.palette.sub, modifier = Modifier.padding(top = 2.dp))
        }
        if (trailing != null) {
            Spacer(Modifier.width(16.dp))
            trailing()
        }
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, busy: Boolean = false) {
    val p = Mai.palette
    Box(
        modifier
            .height(50.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(p.ink)
            .clickable(enabled = !busy, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) Ring(22.dp, p.page) else Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = p.page)
    }
}

@Composable
fun QuietButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, busy: Boolean = false) {
    val p = Mai.palette
    Box(
        modifier.height(50.dp).clip(RoundedCornerShape(8.dp)).background(p.fill)
            .clickable(enabled = !busy, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { if (busy) Ring(22.dp) else Text(text, fontSize = 16.sp, color = p.ink) }
}

/** Compact button that sits next to other content. */
@Composable
fun SmallButton(onClick: () -> Unit, modifier: Modifier = Modifier, active: Boolean = false, height: Dp = 36.dp, content: @Composable RowScope.() -> Unit) {
    val p = Mai.palette
    val fill by animateColorAsState(if (active) p.ink else p.fill, tween(160), label = "smallButtonFill")
    Row(
        modifier
            .height(height)
            .widthIn(min = height)
            .clip(RoundedCornerShape(8.dp))
            .background(fill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Marks a line that opens another page. */
@Composable
fun Chevron(modifier: Modifier = Modifier) {
    // The glyph has space around it; its tip, not its box, belongs on the margin.
    Icon(MiuixIcons.ChevronForward, contentDescription = null, modifier = modifier.offset(x = 4.dp).size(16.dp), tint = Mai.palette.sub)
}

@Composable
fun TextAction(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, color: Color = Mai.palette.ink) {
    Box(modifier.heightIn(min = 44.dp).clickableNoRipple(onClick), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 15.sp, color = color, maxLines = 1)
    }
}

/** Busy indicator shaped like the cabinet's ring of eight buttons, lit one after another. */
@Composable
fun Ring(size: Dp, color: Color = Mai.palette.ink, modifier: Modifier = Modifier) {
    val head by rememberInfiniteTransition(label = "ring").animateFloat(
        initialValue = 0f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing)),
        label = "ringHead",
    )
    Canvas(modifier.size(size)) {
        val stroke = this.size.minDimension * 0.15f
        val inset = Offset(stroke / 2, stroke / 2)
        val box = Size(this.size.width - stroke, this.size.height - stroke)
        repeat(8) { i ->
            val age = ((head - i + 8f) % 8f) / 8f
            drawArc(color.copy(alpha = 1f - age * 0.85f), -90f + i * 45f + 6f, 33f, false, inset, box, style = Stroke(stroke))
        }
    }
}

@Composable
fun EmptyNote(title: String, modifier: Modifier = Modifier, message: String? = null, action: @Composable (() -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(horizontal = PageMargin, vertical = 40.dp)) {
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Mai.palette.ink)
        if (message != null) {
            Text(message, fontSize = 15.sp, lineHeight = 22.sp, color = Mai.palette.sub, modifier = Modifier.padding(top = 6.dp))
        }
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}

/** Single-line text that yields to its neighbours. */
@Composable
fun RowScope.FlexText(text: String, size: TextUnit, color: Color, weight: FontWeight? = null) {
    Text(text, fontSize = size, color = color, fontWeight = weight, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
}

/** Thin bar filled to [fraction]. */
@Composable
fun Gauge(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 4.dp, track: Color = Mai.palette.fill) {
    val filled = remember { Animatable(0f) }
    LaunchedEffect(fraction) { filled.animateTo(fraction.coerceIn(0f, 1f), tween(500, easing = FastOutSlowInEasing)) }
    Canvas(modifier.fillMaxWidth().height(height)) {
        val corner = CornerRadius(size.height / 2)
        drawRoundRect(track, cornerRadius = corner)
        if (filled.value > 0f) drawRoundRect(color, size = Size((size.width * filled.value).coerceAtLeast(size.height), size.height), cornerRadius = corner)
    }
}
