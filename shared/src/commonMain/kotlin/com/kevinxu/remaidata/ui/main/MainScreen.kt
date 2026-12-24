package com.kevinxu.remaidata.ui.main

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.ui.scores.ScoresPage
import com.kevinxu.remaidata.ui.settings.DataUpdateDialog
import com.kevinxu.remaidata.ui.settings.SettingsPage
import com.kevinxu.remaidata.ui.songs.SongBrowserState
import com.kevinxu.remaidata.ui.songs.SongsPage
import com.kevinxu.remaidata.ui.tools.ToolsPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Music
import top.yukonga.miuix.kmp.icon.extended.Settings
import top.yukonga.miuix.kmp.icon.extended.ContactsCircle
import top.yukonga.miuix.kmp.icon.extended.Tune
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage

private data class Tab(val label: String, val icon: ImageVector)

private val Tabs = listOf(
    Tab("曲库", MiuixIcons.Music),
    Tab("成绩", MiuixIcons.ContactsCircle),
    Tab("工具", MiuixIcons.Tune),
    Tab("设置", MiuixIcons.Settings),
)

@Composable
fun MainScreen() {
    val pagerState = rememberPagerState(pageCount = { Tabs.size })
    val tabs = rememberTabState(pagerState)
    LaunchedEffect(pagerState.currentPage) { tabs.sync() }

    // System back on a non-first tab returns to the first tab instead of leaving the app.
    val backEnabled by remember { derivedStateOf { tabs.selected != 0 } }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = backEnabled,
        onBackCompleted = { tabs.select(0) },
    )

    val graph = LocalAppGraph.current
    val pendingUpdate by graph.pendingDataUpdate.collectAsStateWithLifecycle()

    // Shadows don't show on dark backgrounds, so the bar needs a lighter fill to stand out from the cards.
    val colors = MiuixTheme.colorScheme
    val barColor = if (colors.surface.luminance() < 0.5f) colors.surfaceContainerHighest else colors.surfaceContainer

    Scaffold(
        bottomBar = {
            FloatingNavigationBar(color = barColor) {
                Tabs.forEachIndexed { index, tab ->
                    FloatingNavigationBarItem(
                        selected = tabs.selected == index,
                        onClick = { tabs.select(index) },
                        icon = tab.icon,
                        label = tab.label,
                    )
                }
            }
        },
    ) { inner ->
        Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
            MainPager(pagerState, inner)
        }
        DataUpdateDialog(pendingUpdate) { graph.pendingDataUpdate.value = null }
    }
}

@Composable
private fun MainPager(pagerState: PagerState, inner: PaddingValues) {
    val bottom = inner.calculateBottomPadding()
    val songBrowser = remember { SongBrowserState() }
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize(),
        flingBehavior = PagerDefaults.flingBehavior(state = pagerState, snapAnimationSpec = PagerNavigationSpringSpec),
        pageNestedScrollConnection = PagerDefaults.pageNestedScrollConnection(pagerState, Orientation.Horizontal),
        beyondViewportPageCount = 1,
        verticalAlignment = Alignment.Top,
    ) { page ->
        when (page) {
            0 -> SongsPage(bottomInset = bottom, state = songBrowser)
            1 -> ScoresPage(bottomInset = bottom)
            2 -> ToolsPage(bottomInset = bottom)
            else -> SettingsPage(bottomInset = bottom)
        }
    }
}

@Stable
private class TabState(val pagerState: PagerState, private val scope: CoroutineScope) {
    var selected by mutableIntStateOf(pagerState.currentPage)
        private set
    private var job: Job? = null
    private var animating = false

    fun select(index: Int) {
        if (index == selected) return
        selected = index
        job?.cancel()
        animating = true
        job = scope.launch {
            try {
                pagerState.springAnimateToPage(index)
            } finally {
                animating = false
            }
        }
    }

    fun sync() {
        if (!animating) selected = pagerState.currentPage
    }
}

@Composable
private fun rememberTabState(pagerState: PagerState): TabState {
    val scope = rememberCoroutineScope()
    return remember(pagerState) { TabState(pagerState, scope) }
}
