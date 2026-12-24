package com.kevinxu.remaidata.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.rememberPullToRefreshState
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.TopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * Standard page: MIUI-style collapsing large title + a lazy list wired to the bar's scroll behavior
 * with elastic overscroll.
 *
 * @param bottomInset extra bottom space (e.g. the floating navigation bar on main tabs).
 * @param showBack shows a back arrow that pops the navigator.
 */
@Composable
fun ListPage(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String = "",
    showBack: Boolean = false,
    bottomInset: Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
    listState: LazyListState = rememberLazyListState(),
    scrollBehavior: ScrollBehavior = MiuixScrollBehavior(),
    actions: @Composable RowScope.() -> Unit = {},
    barBottomContent: @Composable () -> Unit = {},
    overlay: @Composable () -> Unit = {},
    isRefreshing: Boolean? = null,
    onRefresh: () -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val focusManager = LocalFocusManager.current
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = title,
                subtitle = subtitle,
                scrollBehavior = scrollBehavior,
                navigationIcon = { if (showBack) BackButton() },
                actions = actions,
                bottomContent = barBottomContent,
            )
        },
    ) { inner ->
        val padding = PaddingValues(top = inner.calculateTopPadding(), bottom = bottomInset + 16.dp)
        val list = @Composable {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxHeight()
                    .imePadding() // keeps the focused field above the keyboard
                    .scrollEndHaptic()
                    .overScrollVertical()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                contentPadding = padding,
                content = content,
            )
        }
        // Tapping empty space dismisses the keyboard (the iOS number pad has no Done key).
        Box(Modifier.fillMaxSize().pointerInput(focusManager) { detectTapGestures(onTap = { focusManager.clearFocus() }) }) {
            if (isRefreshing != null) {
                PullToRefresh(
                    isRefreshing = isRefreshing,
                    onRefresh = onRefresh,
                    pullToRefreshState = rememberPullToRefreshState(),
                    topAppBarScrollBehavior = scrollBehavior,
                    contentPadding = PaddingValues(top = inner.calculateTopPadding()),
                    refreshTexts = listOf("下拉同步", "松开同步", "正在同步…", "同步完成"),
                ) { list() }
            } else {
                list()
            }
            overlay()
        }
    }
}

@Composable
fun BackButton() {
    val navigator = LocalNavigator.current
    IconButton(
        modifier = Modifier.padding(start = 16.dp),
        onClick = { navigator.pop() },
    ) {
        Icon(
            imageVector = MiuixIcons.Back,
            contentDescription = "返回",
            tint = MiuixTheme.colorScheme.onBackground,
        )
    }
}

/** Grouped card with an optional small section title above it — the MIUI settings look. */
fun LazyListScope.section(
    key: String,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    item(key = key) {
        if (title != null) SmallTitle(text = title)
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp),
            content = content,
        )
    }
}
