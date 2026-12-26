package com.kevinxu.remaidata.ui.components

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.asPainter
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.kevinxu.remaidata.platform.readable
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/*
 * Reads from a picture what light it gives off.
 */

/** [color] is the strongest one of the picture, null if that is all black, white and gray; [glow] is the picture without any detail. */
@Immutable
internal class Shine(val color: Color?, val glow: ImageBitmap)

/** Draws a picture, whichever kind it is, over all of the canvas. */
internal typealias Drawing = DrawScope.() -> Unit

/** The picture at [url], fetched at about this size. */
internal suspend fun picture(url: String, width: Int, height: Int, context: PlatformContext): Drawing? {
    val request = ImageRequest.Builder(context).data(url).size(width, height).readable().build()
    val painter = (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.asPainter(context) ?: return null
    return { with(painter) { draw(size) } }
}

/**
 * Looks at the picture at this size, which can be a small one. The strongest color tints all the light by [hold], and
 * more so where the picture has little color. It has to have a share of [prevailing] in it for that.
 */
internal fun Drawing.shine(width: Int, height: Int, hold: Float, prevailing: Float = 0f): Shine {
    val pixels = drawn(width, height, this).toPixelMap()
    val accent = pixels.strongest()
    return Shine(accent?.color, glowOf(pixels.cells(accent?.takeIf { it.share >= prevailing }?.color, hold)))
}

/** The color most of the vivid pixels have, and which [share] of all pixels that is. */
private class Accent(val color: Color, val share: Float)

private fun drawn(width: Int, height: Int, drawing: Drawing): ImageBitmap = ImageBitmap(width, height).also {
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(width.toFloat(), height.toFloat()), drawing)
}

private const val COLUMNS = 4
private const val ROWS = 3

/** The average colour of each part, row by row. */
private fun PixelMap.cells(prevailing: Color?, hold: Float): List<Color> = List(ROWS * COLUMNS) { cell ->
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
    if (prevailing == null) vivid else lerp(vivid, prevailing, hold + 0.5f * (1f - average.saturation))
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

/** A color with less than this share of the picture is not even a detail. */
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
