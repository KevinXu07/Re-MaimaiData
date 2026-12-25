package com.kevinxu.remaidata.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.kevinxu.remaidata.ui.theme.Mai
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingToolbarDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.highlight.Highlight
import top.yukonga.miuix.kmp.blur.textureBlur

/** The main pages, in bar order. */
internal enum class Tab(val title: String) { Home("主页"), Songs("曲库"), Tools("工具"), Settings("设置") }

/**
 * MiuiX's floating bar over the page, frosted with what [backdrop] has behind it, or solid without one.
 * [nearness] tells how close the pager is to a page, 0 to 1, so icons fill and empty along with a swipe
 * instead of switching at the end of it.
 */
@Composable
internal fun BottomBar(backdrop: LayerBackdrop?, selected: Tab, nearness: (Tab) -> Float, onSelect: (Tab) -> Unit) {
    val p = Mai.palette
    val glass = remember(p.sheet) { listOf(BlendColorEntry(p.sheet.copy(alpha = if (p.dark) 0.68f else 0.72f))) }
    FloatingNavigationBar(
        modifier = if (backdrop != null) {
            Modifier.textureBlur(
                backdrop = backdrop,
                shape = BarShape,
                blurRadius = 25f,
                colors = BlurDefaults.blurColors(blendColors = glass),
                highlight = if (p.dark) Highlight.GlassStrokeMiddleDark else Highlight.GlassStrokeMiddleLight,
            )
        } else {
            Modifier
        },
        color = if (backdrop != null) Color.Transparent else p.sheet,
        cornerRadius = BarCorner,
    ) {
        Tab.entries.forEach { tab ->
            val near = nearness(tab)
            val color = lerp(p.sub, p.ink, near)
            Column(
                Modifier.size(width = 58.dp, height = BarHeight).selectable(
                    selected = tab == selected,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    role = Role.Tab,
                    onClick = { onSelect(tab) },
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                TabIcon(tab, near, color)
                Text(tab.title, fontSize = 10.sp, fontWeight = FontWeight.Medium, color = color, maxLines = 1, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}

private val BarHeight = 56.dp
private val BarCorner = FloatingToolbarDefaults.CornerRadius
private val BarShape = RoundedCornerShape(BarCorner)

/** Icon that is an outline at [fill] 0 and solid at 1, on a 24-unit grid. */
@Composable
private fun TabIcon(tab: Tab, fill: Float, color: Color) {
    Canvas(Modifier.size(24.dp)) {
        scale(size.width / 24f, pivot = Offset.Zero) {
            when (tab) {
                Tab.Home -> house(fill, color)
                Tab.Songs -> disc(fill, color)
                Tab.Tools -> tiles(fill, color)
                Tab.Settings -> sliders(fill, color)
            }
        }
    }
}

private const val LINE = 1.8f

private val House = Path().apply {
    moveTo(12f, 3.9f)
    lineTo(20.1f, 10.5f)
    lineTo(20.1f, 18.1f)
    quadraticTo(20.1f, 20.1f, 18.1f, 20.1f)
    lineTo(5.9f, 20.1f)
    quadraticTo(3.9f, 20.1f, 3.9f, 18.1f)
    lineTo(3.9f, 10.5f)
    close()
}

/** The same with a slot for the doorstep. */
private val SolidHouse = Path().apply {
    fillType = PathFillType.EvenOdd
    addPath(House)
    addRoundRect(RoundRect(8.6f, 15.3f, 15.4f, 15.3f + LINE, CornerRadius(LINE / 2)))
}

/** A house with a line for the doorstep, which the walls leave out once they are solid. */
private fun DrawScope.house(fill: Float, color: Color) {
    drawPath(House, color, style = Stroke(LINE, join = StrokeJoin.Round))
    drawPath(SolidHouse, color, alpha = fill)
    val y = 15.3f + LINE / 2
    drawLine(color, Offset(9.5f, y), Offset(14.5f, y), LINE, StrokeCap.Round, alpha = 1f - fill)
}

/** A record: the outer ring thickens inward until only the hole is left. */
private fun DrawScope.disc(fill: Float, color: Color) {
    val center = Offset(12f, 12f)
    val outer = 9.6f
    val hole = 2.4f
    val width = lerp(LINE, outer - hole, fill)
    drawCircle(color, outer - width / 2, center, style = Stroke(width))
    drawCircle(color, hole + LINE / 2, center, alpha = 1f - fill, style = Stroke(LINE))
}

/** Four tiles, two by two. */
private fun DrawScope.tiles(fill: Float, color: Color) {
    for (x in listOf(3f, 13f)) for (y in listOf(3f, 13f)) {
        val topLeft = Offset(x + LINE / 2, y + LINE / 2)
        val box = Size(8f - LINE, 8f - LINE)
        drawRoundRect(color, topLeft, box, CornerRadius(1.6f), style = Stroke(LINE))
        drawRoundRect(color, topLeft, box, CornerRadius(1.6f), alpha = fill)
    }
}

private fun DrawScope.sliders(fill: Float, color: Color) {
    val knob = 3.4f
    listOf(7f to 15.5f, 17f to 8.5f).forEach { (y, x) ->
        drawLine(color, Offset(3f, y), Offset(x - knob, y), LINE, StrokeCap.Round)
        drawLine(color, Offset(x + knob, y), Offset(21f, y), LINE, StrokeCap.Round)
        drawCircle(color, knob - LINE / 2, Offset(x, y), style = Stroke(LINE))
        drawCircle(color, knob - LINE / 2, Offset(x, y), alpha = fill)
    }
}
