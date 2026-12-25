package com.kevinxu.remaidata.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.kevinxu.remaidata.ui.theme.Mai
import kotlin.math.abs
import kotlin.math.roundToInt

private val ThumbSize = 20.dp

/** Picks a range on a thin line; a touch takes hold of the nearer end. */
@Composable
fun RangePicker(
    value: ClosedFloatingPointRange<Float>,
    onValueChange: (ClosedFloatingPointRange<Float>) -> Unit,
    bounds: ClosedFloatingPointRange<Float>,
    label: String,
    modifier: Modifier = Modifier,
    /** How a value is read out. */
    format: (Float) -> String = { formatDs(it.toDouble()) },
) {
    val p = Mai.palette
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onValueChange)
    var held by remember { mutableStateOf<Int?>(null) }
    val span = bounds.endInclusive - bounds.start

    fun move(end: Int, to: Float) = change(
        if (end == 0) to.coerceIn(bounds.start, current.endInclusive)..current.endInclusive
        else current.start..to.coerceIn(current.start, bounds.endInclusive),
    )

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .pointerInput(bounds) {
                val inset = ThumbSize.toPx() / 2
                fun valueAt(x: Float) = bounds.start + ((x - inset) / (size.width - inset * 2)).coerceIn(0f, 1f) * span
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val at = valueAt(down.position.x)
                    // How far the touch is to the right of both ends, if they are on the same spot.
                    val beside = if (current.start < current.endInclusive) null else
                        down.position.x - inset - (current.start - bounds.start) / span * (size.width - inset * 2)
                    var end = if (beside != null && beside < 0f || abs(at - current.start) < abs(at - current.endInclusive)) 0 else 1
                    held = end
                    val follow = { c: PointerInputChange -> c.consume(); move(end, valueAt(c.position.x)) }
                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ ->
                        // Taken hold of together, they part in the direction of the drag.
                        if (beside != null && abs(beside) <= inset * 1.5f) end = if (c.position.x < down.position.x) 0 else 1
                        held = end
                        follow(c)
                    }
                    if (drag != null) horizontalDrag(drag.id, follow)
                    held = null
                }
            }
            .drawBehind {
                val inset = ThumbSize.toPx() / 2
                fun x(v: Float) = inset + (v - bounds.start) / span * (size.width - inset * 2)
                val stroke = 4.dp.toPx()
                drawLine(p.fill, Offset(inset, center.y), Offset(size.width - inset, center.y), stroke, StrokeCap.Round)
                drawLine(p.ink, Offset(x(value.start), center.y), Offset(x(value.endInclusive), center.y), stroke)
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val track = constraints.maxWidth
        listOf(value.start, value.endInclusive).forEachIndexed { end, v ->
            val size by animateDpAsState(if (held == end) 26.dp else ThumbSize, label = "thumb")
            Box(
                Modifier
                    .offset {
                        val thumb = ThumbSize.toPx()
                        IntOffset(((v - bounds.start) / span * (track - thumb) + (thumb - size.toPx()) / 2).roundToInt(), 0)
                    }
                    .size(size)
                    .background(p.ink, CircleShape)
                    .semantics {
                        contentDescription = "$label${if (end == 0) "下限" else "上限"} ${format(v)}"
                        progressBarRangeInfo = ProgressBarRangeInfo(v, bounds)
                        setProgress { move(end, it); true }
                    },
            )
        }
    }
}
