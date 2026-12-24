package com.kevinxu.remaidata.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.kevinxu.remaidata.resources.Res
import com.kevinxu.remaidata.resources.app_icon
import com.kevinxu.remaidata.ui.theme.Mai
import kotlin.math.pow
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.imageResource

/** Size of the icon, the same as on the system launch screens (`splash_icon` on Android, `SplashIcon` on iOS). */
private val IconSize = 96.dp

/** The opaque part of the icon file and the roundness of its corners, as fractions of the whole and of that part. */
private const val WINDOW = 164f / 192f
private const val CORNER = 0.183f

/** The icon draws back to this size before it opens; that takes the first [DRAW_BACK] of the time. */
private const val DRAWN_BACK = 0.86f
private const val DRAW_BACK = 0.22f

/**
 * Starts on the app icon, where the system's launch screen leaves off. Once [ready], the icon becomes a window
 * onto [content] and grows until it is the whole screen.
 */
@Composable
fun Opening(ready: Boolean, onOpened: () -> Unit, content: @Composable () -> Unit) {
    var opened by rememberSaveable { mutableStateOf(false) }
    val time = remember { Animatable(if (ready && opened) 1f else 0f) }
    val breath = remember { Animatable(0f) }
    var done by remember { mutableStateOf(time.value == 1f) }

    LaunchedEffect(ready) {
        if (done) {
            onOpened()
        } else if (ready) {
            breath.animateTo(0f, tween(140))
            awaitSmoothFrames()
            time.animateTo(1f, tween(920, easing = LinearEasing))
            opened = true
            done = true
            onOpened()
        } else {
            // Usually over before this starts. It only shows that a slow start is still going on.
            delay(700)
            breath.animateTo(1f, infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse))
        }
    }

    val screen = LocalWindowInfo.current.containerSize
    val icon = with(LocalDensity.current) { IconSize.toPx() } * WINDOW
    // A little more than enough for the window's edges and round corners to leave the screen.
    val fullScale = 1.1f * maxOf(screen.width, screen.height) / icon

    val p = Mai.palette
    val hole = remember { Path() }
    Box(Modifier.fillMaxSize().background(if (ready) p.page else p.fill), contentAlignment = Alignment.Center) {
        if (ready) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val scale = lerp(0.86f, 1f, opening(time.value))
                    scaleX = scale
                    scaleY = scale
                },
            ) { content() }
        }
        if (ready && !done) {
            // A cover with a hole rather than a clip on the content: everything is drawn once before the hole
            // grows, so nothing has to be drawn for the first time halfway through.
            Canvas(Modifier.fillMaxSize()) {
                hole.rewind()
                hole.fillType = PathFillType.EvenOdd
                hole.addRect(Rect(Offset.Zero, size))
                val side = icon * iconScale(time.value, fullScale)
                val window = Rect(center, side / 2)
                val corner = CornerRadius(side * CORNER)
                hole.addRoundRect(RoundRect(window, corner))
                // The icon dissolves into a blank page first, or the text behind it would show through its picture.
                drawRoundRect(p.page, window.topLeft, window.size, corner, alpha = 1f - fraction(opening(time.value), 0.3f, 0.6f))
                drawPath(hole, p.fill)
            }
        }
        if (!done) {
            Image(
                bitmap = imageResource(Res.drawable.app_icon),
                contentDescription = null,
                filterQuality = FilterQuality.High,
                modifier = Modifier.size(IconSize).graphicsLayer {
                    val scale = iconScale(time.value, fullScale) * (1f + 0.05f * breath.value)
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - fraction(opening(time.value), 0.1f, 0.45f)
                },
            )
        }
    }
}

private val OpeningEasing = CubicBezierEasing(0.45f, 0f, 0.3f, 1f)

/** Progress of the growing part alone. */
private fun opening(time: Float): Float = OpeningEasing.transform(((time - DRAW_BACK) / (1f - DRAW_BACK)).coerceIn(0f, 1f))

/** How far [value] is on its way from [start] to [end]. */
private fun fraction(value: Float, start: Float, end: Float): Float = ((value - start) / (end - start)).coerceIn(0f, 1f)

/** Growth is exponential, so that it looks equally fast at every size. */
private fun iconScale(time: Float, full: Float): Float =
    if (time < DRAW_BACK) {
        lerp(1f, DRAWN_BACK, FastOutSlowInEasing.transform(time / DRAW_BACK))
    } else {
        DRAWN_BACK * (full / DRAWN_BACK).pow(opening(time))
    }

/** Composing and drawing the content for the first time takes long frames; they should pass while nothing moves. */
private suspend fun awaitSmoothFrames() {
    var last = withFrameNanos { it }
    var smooth = 0
    var frames = 0
    while (smooth < 5 && frames++ < 30) {
        val now = withFrameNanos { it }
        smooth = if (now - last < 25_000_000) smooth + 1 else 0
        last = now
    }
}
