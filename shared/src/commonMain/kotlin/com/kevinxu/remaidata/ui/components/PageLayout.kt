package com.kevinxu.remaidata.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp

/*
 * How pages use the width of the screen. Phones held upright get one column from margin to margin; tablets,
 * foldables and phones held sideways get several, or one of a width that stays easy to read.
 */

/** Widest a form gets; its fields would only move away from their labels. */
val FormWidth = 520.dp

/** Widest a page of single lines gets. */
val ReadingWidth = 640.dp

/** Widest a page of two columns gets. */
val BoardWidth = 1000.dp

/** Room for a page beside what the system needs: the camera cutout, or navigation buttons on the side. */
@Composable
fun pageWidth(): Dp {
    val direction = LocalLayoutDirection.current
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    return LocalWindowInfo.current.containerDpSize.width - safe.calculateStartPadding(direction) - safe.calculateEndPadding(direction)
}

/** Whether two things fit side by side. */
@Composable
fun isWide(): Boolean = pageWidth() >= 700.dp

/** How many columns of list rows fit, each about as wide as on a phone. */
@Composable
fun rowColumns(): Int = (pageWidth() / 350.dp).toInt().coerceAtLeast(1)

/**
 * What a page leaves free at its sides: the system's share, and evenly whatever goes beyond [maxWidth]. Lists
 * take it as content padding, so that they still scroll from anywhere on the screen.
 */
@Composable
fun pagePadding(maxWidth: Dp = Dp.Infinity, bottom: Dp = 0.dp, top: Dp = 0.dp): PaddingValues {
    val direction = LocalLayoutDirection.current
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val spare = ((pageWidth() - maxWidth) / 2).coerceAtLeast(0.dp)
    return PaddingValues(
        start = safe.calculateStartPadding(direction) + spare,
        end = safe.calculateEndPadding(direction) + spare,
        top = top,
        bottom = bottom,
    )
}
