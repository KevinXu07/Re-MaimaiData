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
import androidx.compose.runtime.CompositionLocalProvider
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
import com.kevinxu.remaidata.ui.components.Curtain
import com.kevinxu.remaidata.ui.components.LocalCurtain
import com.kevinxu.remaidata.ui.theme.Mai
import kotlin.math.pow
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.imageResource

/** Size of the icon, the same as on the system launch screens (`splash_icon` on Android, `SplashIcon` on iOS). */
private val IconSize = 96.dp

/** The opaque part of the icon file and the roundness of its corners, as fractions of the whole and of that part. */
private const val WINDOW = 164f / 192f
private const val CORNER = 0.183f

/*
 * The timeline in milliseconds. The icon draws back like something about to jump, then grows ever faster until
 * its edges shoot off the screen. The content grows along with it but slows down, so that it has reached its
 * place when the edges are gone and nothing moves after that.
 */
private const val GROW_FROM = 220f
private const val LAND_FROM = 560f
private const val END = 680f

/** How small the icon gets before it grows. */
private const val DRAWN_BACK = 0.76f

/**
 * Starts on the app icon, where the system's launch screen leaves off. Once [ready], the icon becomes a window
 * onto [content] and grows until it is the whole screen.
 */
@Composable
fun Opening(ready: Boolean, onOpened: () -> Unit, content: @Composable () -> Unit) {
    var opened by rememberSaveable { mutableStateOf(false) }
    val time = remember { Animatable(if (ready && opened) END else 0f) }
    val breath = remember { Animatable(0f) }
    var done by remember { mutableStateOf(time.value == END) }
    val curtain = remember { Curtain(isDown = !done) }

    LaunchedEffect(ready) {
        if (done) {
            onOpened()
        } else if (ready) {
            // Takes its time even without a way to go, and after a quick start there is none.
            if (breath.value != 0f) breath.animateTo(0f, tween(140))
            awaitSmoothFrames()
            curtain.isDown = false
            time.animateTo(END, tween(END.toInt(), easing = LinearEasing))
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
    // A little more than enough for the window's edges to leave the screen, and its round corners on a square one.
    val fullScale = maxOf(1.1f * maxOf(screen.width, screen.height), 1.25f * minOf(screen.width, screen.height)) / icon

    val p = Mai.palette
    val hole = remember { Path() }
    Box(Modifier.fillMaxSize().background(if (ready) p.page else p.fill), contentAlignment = Alignment.Center) {
        if (ready) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val scale = lerp(0.86f, 1f, LandEasing.transform(fraction(time.value, LAND_FROM, END)))
                    scaleX = scale
                    scaleY = scale
                },
            ) { CompositionLocalProvider(LocalCurtain provides curtain, content) }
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
                drawRoundRect(p.page, window.topLeft, window.size, corner, alpha = 1f - fraction(growth(time.value), 0.36f, 0.6f))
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
                    alpha = 1f - fraction(growth(time.value), 0.08f, 0.38f)
                },
            )
        }
    }
}

private val GrowEasing = CubicBezierEasing(0.7f, 0f, 0.9f, 0.35f)
private val LandEasing = CubicBezierEasing(0.2f, 0.5f, 0.4f, 1f)

private fun growth(time: Float): Float = GrowEasing.transform(fraction(time, GROW_FROM, END))

/** How far [value] is on its way from [start] to [end]. */
private fun fraction(value: Float, start: Float, end: Float): Float = ((value - start) / (end - start)).coerceIn(0f, 1f)

/** Growth is exponential, or it would look slower the larger the icon gets. */
private fun iconScale(time: Float, full: Float): Float =
    if (time < GROW_FROM) {
        lerp(1f, DRAWN_BACK, FastOutSlowInEasing.transform(time / GROW_FROM))
    } else {
        DRAWN_BACK * (full / DRAWN_BACK).pow(growth(time))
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
