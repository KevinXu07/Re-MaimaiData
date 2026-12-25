package com.kevinxu.remaidata.ui.main

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import com.kevinxu.remaidata.ui.components.isWide
import kotlin.math.roundToInt

/** Whether the system has a bottom bar of its own that floats like ours: the Liquid Glass one of iOS 26 and later. */
internal expect val hasSystemBottomBar: Boolean

/** The bar itself. It lies above everything Compose draws, except for dialogs in windows of their own. */
@Composable
internal expect fun SystemTabBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier)

/** Links the main screen with the system's bottom bar, which stays outside of it to be spared its transitions. */
@Stable
class SystemBarState {
    internal var selected by mutableStateOf(Tab.Home)
    internal var onSelect: (Tab) -> Unit = {}

    /** How far other screens cover the main one, from 0 to 1. */
    internal var covered: () -> Float by mutableStateOf({ 1f })
}

val LocalSystemBar = staticCompositionLocalOf { SystemBarState() }

/** Room the bar takes at the bottom of the screen. */
@Composable
internal fun systemBarHeight() = 49.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

/** Rises once the app has [opened] and sinks as soon as another screen comes in, whether by itself or by a finger. */
@Composable
fun SystemBottomBar(state: SystemBarState, opened: Boolean, modifier: Modifier = Modifier) {
    val risen by animateFloatAsState(if (opened) 1f else 0f, spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow))
    // It takes every touch within its bounds. What is drawn of it gets no wider than this, and the rest is the page's.
    val width = if (isWide()) Modifier.width(420.dp) else Modifier.fillMaxWidth()
    SystemTabBar(
        selected = state.selected,
        onSelect = { state.onSelect(it) },
        modifier = modifier.layout { measurable, constraints ->
            val bar = measurable.measure(constraints)
            layout(bar.width, bar.height) {
                val hidden = maxOf(1f - risen, (state.covered() / 0.4f).coerceIn(0f, 1f))
                bar.place(0, (hidden * (bar.height + 24.dp.toPx())).roundToInt())
            }
        }.then(width).height(systemBarHeight()),
    )
}
