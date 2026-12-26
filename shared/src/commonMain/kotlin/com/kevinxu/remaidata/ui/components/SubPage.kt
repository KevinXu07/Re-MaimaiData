package com.kevinxu.remaidata.ui.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.theme.Mai
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

/** Page opened on top of the main tabs: a fixed bar with the title, and a list below it. */
@Composable
fun SubPage(
    title: String,
    titleAlpha: () -> Float = { 1f },
    listState: LazyListState = rememberLazyListState(),
    maxWidth: Dp = ReadingWidth,
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    SubPageFrame(title, titleAlpha, actions) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f).imePadding().overScrollVertical(),
            contentPadding = pagePadding(maxWidth, subPageBottom()),
            content = content,
        )
    }
}

/** The bar of a [SubPage], for pages that are more than one list. */
@Composable
fun SubPageFrame(
    title: String,
    titleAlpha: () -> Float = { 1f },
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        contentWindowInsets = WindowInsets(0),
        containerColor = if (Mai.palette.lit) Color.Transparent else MiuixTheme.colorScheme.surface,
    ) {
        Column(Modifier.fillMaxSize().dismissKeyboardOnTap()) {
            PageBar(title, titleAlpha, actions)
            content()
        }
    }
}

/** Space below the last line of a [SubPage]. */
@Composable
fun subPageBottom(): Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp

@Composable
private fun PageBar(title: String, titleAlpha: () -> Float, actions: @Composable RowScope.() -> Unit) {
    val navigator = LocalNavigator.current
    // The page passes below the bar where they do not have the same color.
    val above = if (Mai.palette.lit) Modifier.zIndex(1f).pageBackground(fade = 8.dp) else Modifier
    Row(
        above.fillMaxWidth().padding(pagePadding()).statusBarsPadding().height(52.dp).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = { navigator.pop() }) {
            Icon(MiuixIcons.Back, contentDescription = "返回", tint = Mai.palette.ink)
        }
        Text(
            title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Mai.palette.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 6.dp).graphicsLayer { alpha = titleAlpha() },
        )
        actions()
    }
}

/** Tapping empty space hides the keyboard; the iOS number pad has no Done key. */
@Composable
fun Modifier.dismissKeyboardOnTap(): Modifier {
    val focus = LocalFocusManager.current
    return pointerInput(focus) { detectTapGestures(onTap = { focus.clearFocus() }) }
}
