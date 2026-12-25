package com.kevinxu.remaidata.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.ui.theme.Mai
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.roundToInt

/*
 * Sheets of glass for pages with colour behind them, and the scale that everything measured is shown on.
 */

val PaneGap = 12.dp
val PaneShape = RoundedCornerShape(18.dp)

/** Turns this into a sheet of glass, whose edge is caught by the light from above. */
@Composable
fun Modifier.glass(): Modifier {
    val dark = Mai.palette.dark
    val edge = Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) 0.14f else 0.95f), Color.White.copy(alpha = if (dark) 0.04f else 0.5f)))
    return clip(PaneShape).background(Color.White.copy(alpha = if (dark) 0.07f else 0.62f)).border(1.dp, edge, PaneShape)
}

/** Lets what scrolls out at the top dissolve in the light instead of being cut off. */
fun Modifier.fadingTop(): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    val end = 18.dp.toPx()
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), endY = end), size = size.copy(height = end), blendMode = BlendMode.DstIn)
}

/** The same to both sides, for what rolls past in the middle of a page and not from one edge of the screen to the other. */
fun Modifier.fadingSides(): Modifier = graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    val part = 48.dp.toPx() / size.width
    val fade = Brush.horizontalGradient(0f to Color.Transparent, part to Color.Black, 1f - part to Color.Black, 1f to Color.Transparent)
    drawRect(fade, blendMode = BlendMode.DstIn)
}

/** Sheet of glass that is a button as a whole. */
@Composable
fun Pane(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .glass()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        // Matters where the sheet is taller than its content, next to others.
        verticalArrangement = Arrangement.SpaceBetween,
        content = content,
    )
}

/** What a pane leads to. */
@Composable
fun PaneHeading(title: String, note: String? = null) {
    val p = Mai.palette
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Chevron()
        }
        if (note != null) Text(note, fontSize = 13.sp, lineHeight = 18.sp, color = p.sub, modifier = Modifier.padding(top = 2.dp))
    }
}

/** Two panes of the same size next to each other. */
@Composable
fun SideBySide(modifier: Modifier = Modifier, first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    Row(modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(PaneGap)) {
        first(Modifier.weight(1f).fillMaxHeight())
        second(Modifier.weight(1f).fillMaxHeight())
    }
}

/** A row of [count] jackets. Null [songs] are still being worked out and leave their places marked. */
@Composable
fun JacketRow(songs: List<Song>?, count: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) { index ->
            val slot = Modifier.weight(1f).aspectRatio(1f)
            val song = songs?.getOrNull(index)
            when {
                song != null -> SongCover(song, slot)
                songs == null -> Box(slot.clip(RoundedCornerShape(6.dp)).background(Mai.palette.ink.copy(alpha = 0.06f)))
                else -> Spacer(slot)
            }
        }
    }
}

/**
 * A scale with the player on it: full ink up to [at], where a longer mark in [color] stands, and on to [reach] in that
 * colour for what is close at hand. Both go from 0 to 1.
 */
@Composable
fun Ruler(at: Float, color: Color, modifier: Modifier = Modifier, reach: Float = at, marks: Int = 50) {
    val ink = Mai.palette.ink
    val here by grownTo(at, 800)
    val there by grownTo(reach, 900)
    Canvas(modifier.fillMaxWidth().height(18.dp)) {
        val thin = 2.dp.toPx()
        val step = (size.width - thin) / marks
        val me = (here * marks).roundToInt()
        val near = (there * marks).roundToInt()
        for (i in 0..marks) {
            val height = if (i == me) size.height else size.height * 0.55f
            val width = if (i == me) thin * 1.75f else thin
            drawRoundRect(
                when {
                    i in me..maxOf(me, near) -> color
                    i < me -> ink
                    else -> ink.copy(alpha = 0.15f)
                },
                topLeft = Offset((i * step - (width - thin) / 2).coerceIn(0f, size.width - width), size.height - height),
                size = Size(width, height),
                cornerRadius = CornerRadius(width / 2),
            )
        }
    }
}
