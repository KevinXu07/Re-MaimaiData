package com.kevinxu.remaidata.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = this.clickable(
    interactionSource = remember { MutableInteractionSource() },
    indication = null,
    onClick = onClick,
)

/**
 * One-shot entrance: fades in and rises a few dp. [index] staggers siblings so lists cascade in.
 */
@Composable
fun Modifier.enterAnimation(index: Int = 0, stepMillis: Int = 45, maxDelayMillis: Int = 360): Modifier {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay((index * stepMillis).coerceAtMost(maxDelayMillis).toLong())
        progress.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
    }
    val rise = with(LocalDensity.current) { 18.dp.toPx() }
    return this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * rise
    }
}
