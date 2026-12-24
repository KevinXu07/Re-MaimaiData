package com.kevinxu.remaidata.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

internal actual val hasSystemBottomBar: Boolean = false

@Composable
internal actual fun SystemTabBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier) = Unit
