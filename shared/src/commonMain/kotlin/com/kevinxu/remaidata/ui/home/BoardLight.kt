package com.kevinxu.remaidata.ui.home

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.compose.asPainter
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Look
import com.kevinxu.remaidata.data.model.Outfit
import com.kevinxu.remaidata.platform.readable
import com.kevinxu.remaidata.resources.Res
import com.kevinxu.remaidata.resources.look_board
import com.kevinxu.remaidata.ui.theme.Mai
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.getDrawableResourceBytes
import org.jetbrains.compose.resources.getSystemResourceEnvironment
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * The upper screen lights what is around it: the main pages take their colours from the board the player has chosen.
 */

/** What the board casts on the page: its strongest [color], fit for text, and [glow], the board without any detail. */
@Immutable
internal class BoardLight(val color: Color, val glow: ImageBitmap?)

@Composable
internal fun boardLight(): BoardLight {
    val page = Mai.palette.page
    // Neither what is reached nor what is not, on the scales.
    val gray = Mai.palette.sub
    val context = LocalPlatformContext.current
    val settings by LocalAppGraph.current.settings.settings.collectAsStateWithLifecycle()
    val board = settings.outfit.orElse(gameOutfit()).orElse(Outfit.Default).board!!
    // Coming back to the page finds the light on. After a change of boards the old one shines until the new one does.
    val shine by produceState(shines[board] ?: shines.values.lastOrNull(), board) { value = shine(board, context) ?: value }
    val color = remember(shine, page) { shine?.color?.readableOn(page) }
    return BoardLight(animateColorAsState(color ?: gray, tween(500), label = "boardColor").value, shine?.glow)
}

/** Lies behind all main pages and stays where it is while they move. Lit from the top. */
@Composable
internal fun Glow(light: BoardLight, modifier: Modifier = Modifier) {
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

/** What can be told from a board alone; [color] is null for one that is all black, white and gray. */
private class Shine(val color: Color?, val glow: ImageBitmap)

/** The color most of the vivid pixels have, and which [share] of all pixels that is. */
private class Accent(val color: Color, val share: Float)

/** By id of the board. Only touched on the main thread. */
private val shines = LinkedHashMap<Int, Shine>()

/** Boards are read at a tenth of their size. */
private const val SAMPLE_WIDTH = 108
private const val SAMPLE_HEIGHT = 45

/** Has to be called on the main thread, and does the work elsewhere. */
private suspend fun shine(board: Int, context: PlatformContext): Shine? = shines[board] ?: shineOf(board, context)?.also { shines[board] = it }

/** Reads the light of [board] ahead of time. */
internal suspend fun warmUpLight(board: Int, context: PlatformContext) {
    shine(board, context)
}

private suspend fun shineOf(board: Int, context: PlatformContext): Shine? = withContext(Dispatchers.Default) {
    val pixels = boardPicture(board, context)?.sampled()?.toPixelMap() ?: return@withContext null
    val accent = pixels.strongest()
    Shine(accent?.color, glowOf(pixels.cells(accent?.takeIf { it.share >= PREVAILING }?.color)))
}

/** Draws a picture, whichever kind it is, over all of the canvas. */
private typealias Drawing = DrawScope.() -> Unit

@OptIn(ExperimentalResourceApi::class)
private suspend fun boardPicture(board: Int, context: PlatformContext): Drawing? {
    if (board == Outfit.Default.board) {
        val own = getDrawableResourceBytes(getSystemResourceEnvironment(), Res.drawable.look_board).decodeToImageBitmap()
        return { drawImage(own, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Medium) }
    }
    val request = ImageRequest.Builder(context).data(Look.Board.url(board)).size(SAMPLE_WIDTH, SAMPLE_HEIGHT).readable().build()
    val painter = (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.asPainter(context) ?: return null
    return { with(painter) { draw(size) } }
}

private fun Drawing.sampled(): ImageBitmap = drawn(SAMPLE_WIDTH, SAMPLE_HEIGHT, this)

private fun drawn(width: Int, height: Int, drawing: Drawing): ImageBitmap = ImageBitmap(width, height).also {
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(width.toFloat(), height.toFloat()), drawing)
}

private const val COLUMNS = 4
private const val ROWS = 3

/** The average colour of each part, row by row. */
private fun PixelMap.cells(prevailing: Color?): List<Color> = List(ROWS * COLUMNS) { cell ->
    val row = cell / COLUMNS
    val column = cell % COLUMNS
    var r = 0f
    var g = 0f
    var b = 0f
    var n = 0
    for (y in row * height / ROWS until (row + 1) * height / ROWS) for (x in column * width / COLUMNS until (column + 1) * width / COLUMNS) {
        val c = this[x, y]
        r += c.red
        g += c.green
        b += c.blue
        n++
    }
    val average = Color(r / n, g / n, b / n).hsl()
    // Averages turn out dull.
    val vivid = Color.hsl(average.hue, (average.saturation * 1.3f).coerceAtMost(1f), average.lightness.coerceIn(0.35f, 0.8f))
    // Parts with hardly any colour would look like dirt between the others.
    if (prevailing == null) vivid else lerp(vivid, prevailing, 0.3f + 0.5f * (1f - average.saturation))
}

/** Every point takes from all [cells], the nearest ones most, so that nothing of the cells is left to see. */
private fun glowOf(cells: List<Color>): ImageBitmap = drawn(48, 32) {
    val width = size.width.toInt()
    val height = size.height.toInt()
    for (y in 0 until height) for (x in 0 until width) {
        val column = (x + 0.5f) / width * COLUMNS - 0.5f
        val row = (y + 0.5f) / height * ROWS - 0.5f
        var r = 0f
        var g = 0f
        var b = 0f
        var total = 0f
        cells.forEachIndexed { cell, color ->
            val dx = column - cell % COLUMNS
            val dy = row - cell / COLUMNS
            val weight = exp(-(dx * dx + dy * dy) / 0.6f)
            r += color.red * weight
            g += color.green * weight
            b += color.blue * weight
            total += weight
        }
        drawRect(Color(r / total, g / total, b / total), topLeft = Offset(x.toFloat(), y.toFloat()), size = Size(1f, 1f))
    }
}

private class Hsl(val hue: Float, val saturation: Float, val lightness: Float)

private fun Color.hsl(): Hsl {
    val high = max(red, max(green, blue))
    val low = min(red, min(green, blue))
    val range = high - low
    val lightness = (high + low) / 2
    if (range == 0f) return Hsl(0f, 0f, lightness)
    val sixths = when (high) {
        red -> (green - blue) / range + (if (green < blue) 6f else 0f)
        green -> (blue - red) / range + 2f
        else -> (red - green) / range + 4f
    }
    // Rounding can take either just past its end, where [Color.hsl] refuses them.
    return Hsl((sixths * 60f).coerceIn(0f, 360f), (range / (1f - abs(2f * lightness - 1f)).coerceAtLeast(0.001f)).coerceIn(0f, 1f), lightness)
}

/** How many hues are told apart. */
private const val HUES = 24

/** From this share on a color sets the tone of the whole board. Below it, it is a detail, though a good one to mark things with. */
private const val PREVAILING = 0.02f
private const val NOTICEABLE = 0.001f

private fun PixelMap.strongest(): Accent? {
    val weights = FloatArray(HUES)
    val hues = FloatArray(HUES)
    val saturations = FloatArray(HUES)
    for (y in 0 until height) for (x in 0 until width) {
        val c = this[x, y].hsl()
        val weight = c.saturation * (1f - abs(2f * c.lightness - 1f))
        if (weight < 0.25f) continue
        val bin = (c.hue / 360f * HUES).toInt().coerceAtMost(HUES - 1)
        weights[bin] += weight
        hues[bin] += c.hue * weight
        saturations[bin] += c.saturation * weight
    }
    val best = weights.indices.maxBy { weights[it] + (weights[(it + 1) % HUES] + weights[(it + HUES - 1) % HUES]) / 2 }
    val share = weights[best] / (width * height)
    if (share < NOTICEABLE) return null
    return Accent(Color.hsl((hues[best] / weights[best]).coerceIn(0f, 360f), (saturations[best] / weights[best]).coerceIn(0f, 1f), 0.5f), share)
}

/** The same hue, light or dark enough to be read as text on [page]. */
internal fun Color.readableOn(page: Color): Color {
    val c = hsl()
    val dark = page.luminance() < 0.5f
    val enough = if (dark) 6f else 3.2f
    val steps = generateSequence(0.55f) { if (dark) it + 0.02f else it - 0.02f }.takeWhile { it in 0.1f..0.95f }
    val candidates = steps.map { Color.hsl(c.hue, c.saturation.coerceAtMost(0.85f), it) }
    return candidates.firstOrNull { contrast(it, page) >= enough } ?: candidates.last()
}

internal fun contrast(a: Color, b: Color): Float {
    val one = a.luminance() + 0.05f
    val other = b.luminance() + 0.05f
    return max(one, other) / min(one, other)
}
