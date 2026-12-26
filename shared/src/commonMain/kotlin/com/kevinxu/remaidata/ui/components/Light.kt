package com.kevinxu.remaidata.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kevinxu.remaidata.ui.theme.Mai
import com.kevinxu.remaidata.ui.theme.OnGlow
import kotlin.math.roundToInt

/*
 * Pages with light behind them. It comes from a picture: the board of the player on the main pages, the jacket on the
 * page of a song.
 */

/** What a picture casts on the page: its strongest [color], fit for text, and its [glow]. */
@Stable
internal class Light(shade: State<Color>, val glow: ImageBitmap?) {
    /** Changes frame by frame at times, so it is best read only where it is used. */
    val color by shade
}

/** The light of [shine], which changes softly to another one. Null gives none yet. */
@Composable
internal fun lightOf(shine: Shine?): Light {
    val page = Mai.palette.page
    // Neither what is reached nor what is not, on the scales.
    val gray = Mai.palette.sub
    val color = remember(shine, page) { shine?.color?.readableOn(page) }
    val shade = animateColorAsState(color ?: gray, tween(500), label = "lightColor")
    return remember(shade, shine) { Light(shade, shine?.glow) }
}

/** Lies behind a page and stays where it is while that moves. Lit from the top. */
@Composable
internal fun Glow(light: Light, modifier: Modifier = Modifier) {
    val dark = Mai.palette.dark
    // Glass has to stand out from the page also where the light no longer gets to.
    val page = lerp(if (dark) Mai.palette.page else Color(0xFFF1F2F4), light.color, if (dark) 0.03f else 0.045f)
    Box(modifier.background(page)) {
        Crossfade(light.glow, animationSpec = tween(600), label = "glow") { glow ->
            if (glow != null) Canvas(Modifier.fillMaxWidth().height(680.dp)) {
                drawImage(
                    glow,
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    alpha = if (dark) 0.5f else 0.42f,
                    filterQuality = FilterQuality.High,
                )
                drawRect(Brush.verticalGradient(0f to page.copy(alpha = 0.05f), 0.4f to page.copy(alpha = 0.35f), 0.75f to page.copy(alpha = 0.8f), 1f to page))
            }
        }
    }
}

/** The light behind a page, kept as drawn. */
private class Backlight(val drawn: GraphicsLayer) {
    var place: LayoutCoordinates? = null
}

private val LocalBacklight = compositionLocalOf<Backlight?> { null }

/** Page with a [light] behind it that stays where it is while the page scrolls. */
@Composable
internal fun LitPage(light: Light, content: @Composable () -> Unit) {
    val layer = rememberGraphicsLayer()
    val backlight = remember(layer) { Backlight(layer) }
    Box(Modifier.fillMaxSize()) {
        Glow(
            light,
            Modifier.fillMaxSize().onPlaced { backlight.place = it }.drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            },
        )
        CompositionLocalProvider(LocalBacklight provides backlight) { OnGlow(content) }
    }
}

/** Covers what scrolls below with the page itself: its color, or the part of the light that is behind this place. */
internal fun Modifier.pageBackground(fade: Dp = 12.dp): Modifier = composed {
    val backlight = LocalBacklight.current ?: return@composed background(Mai.palette.page)
    var at by remember { mutableStateOf(Offset.Zero) }
    onGloballyPositioned { here -> backlight.place?.takeIf { it.isAttached }?.let { at = it.localPositionOf(here, Offset.Zero) } }
        .drawBehind {
            // What scrolls below goes out softly, a little past the lower edge.
            val past = fade.toPx()
            val bounds = Rect(0f, 0f, size.width, size.height + past)
            drawIntoCanvas { it.saveLayer(bounds, Paint()) }
            clipRect(bottom = bounds.bottom) { translate(-at.x, -at.y) { drawLayer(backlight.drawn) } }
            drawRect(
                Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = size.height, endY = bounds.bottom),
                size = bounds.size,
                blendMode = BlendMode.DstIn,
            )
            drawIntoCanvas { it.restore() }
        }
}
