package com.kevinxu.remaidata.ui.main

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.ui.components.Glow
import com.kevinxu.remaidata.ui.home.HomePage
import com.kevinxu.remaidata.ui.home.boardLight
import com.kevinxu.remaidata.ui.settings.DataUpdateDialog
import com.kevinxu.remaidata.ui.settings.SettingsPage
import com.kevinxu.remaidata.ui.songs.FilterSheet
import com.kevinxu.remaidata.ui.songs.SongBrowserState
import com.kevinxu.remaidata.ui.songs.SongsPage
import com.kevinxu.remaidata.ui.theme.Mai
import com.kevinxu.remaidata.ui.theme.OnGlow
import com.kevinxu.remaidata.ui.tools.ToolsPage
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.nav.core.LocalNavTransitionScope
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage

@Composable
fun MainScreen() {
    val graph = LocalAppGraph.current
    val pagerState = rememberPagerState(pageCount = { Tab.entries.size })
    val tabs = rememberTabState(pagerState)
    val browser = remember { SongBrowserState() }
    val pendingUpdate by graph.pendingDataUpdate.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()
    // Also when it stops: a touch can hold it up on its way to the selected page.
    LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress) { tabs.sync() }

    // System back on a non-first tab returns to the first tab instead of leaving the app.
    val backEnabled by remember { derivedStateOf { tabs.selected != Tab.Home } }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = backEnabled,
        onBackCompleted = { tabs.select(Tab.Home) },
    )

    // All pages are kept once they have been put together: doing that on the way to one of them takes a long frame.
    // Only the next one is there from the start, and the others follow one by one when the app is open.
    var kept by remember { mutableIntStateOf(if (graph.opened.isCompleted) Tab.entries.size - 1 else 1) }
    LaunchedEffect(Unit) {
        graph.opened.await()
        while (kept < Tab.entries.size - 1) {
            delay(400)
            kept++
        }
    }

    val backdrop = if (hasSystemBottomBar) null else rememberPageBackdrop()
    if (hasSystemBottomBar) LinkSystemBar(tabs)

    Scaffold(
        bottomBar = {
            if (hasSystemBottomBar) {
                Spacer(Modifier.height(systemBarHeight()))
            } else {
                BottomBar(backdrop, tabs.selected, tabs::nearness, tabs::select)
            }
        },
    ) { inner ->
        val light = boardLight()
        Box(Modifier.fillMaxSize().then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)) {
            Glow(light, Modifier.fillMaxSize())
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize().imePadding(),
                flingBehavior = PagerDefaults.flingBehavior(state = pagerState, snapAnimationSpec = PagerNavigationSpringSpec),
                pageNestedScrollConnection = PagerDefaults.pageNestedScrollConnection(pagerState, Orientation.Horizontal),
                beyondViewportPageCount = kept,
                verticalAlignment = Alignment.Top,
            ) { page ->
                val bottom = inner.calculateBottomPadding()
                OnGlow {
                    when (Tab.entries[page]) {
                        Tab.Home -> HomePage(light.color, bottom)
                        Tab.Songs -> SongsPage(bottom, browser)
                        Tab.Tools -> ToolsPage(light.color, bottom)
                        Tab.Settings -> SettingsPage(bottom)
                    }
                }
            }
        }
        FilterSheet(
            show = browser.showFilter,
            filter = browser.filter,
            hasScores = player != null,
            onChange = { transform -> browser.filter = transform(browser.filter) },
            onDismiss = { browser.showFilter = false },
        )
        DataUpdateDialog(pendingUpdate) { graph.pendingDataUpdate.value = null }
    }
}

@Composable
private fun LinkSystemBar(tabs: TabState) {
    val bar = LocalSystemBar.current
    val transition = LocalNavTransitionScope.current
    val selected = tabs.selected
    SideEffect { bar.selected = selected }
    DisposableEffect(bar, tabs, transition) {
        bar.onSelect = tabs::select
        bar.covered = { transition.relativeDepth }
        onDispose { bar.covered = { 1f } }
    }
}

/** What the bar blurs, or null where the system cannot run shaders (Android 12 and older). */
@Composable
private fun rememberPageBackdrop(): LayerBackdrop? {
    if (!remember { isRuntimeShaderSupported() }) return null
    val page = Mai.palette.page
    return rememberLayerBackdrop {
        drawRect(page)
        drawContent()
    }
}

@Stable
private class TabState(val pagerState: PagerState, private val scope: CoroutineScope) {
    var selected by mutableStateOf(Tab.entries[pagerState.currentPage])
        private set
    private var job: Job? = null
    private val moving: Boolean get() = job?.isActive == true

    fun select(tab: Tab) {
        if (tab == selected && (moving || pagerState.currentPage == tab.ordinal)) return
        selected = tab
        job?.cancel()
        job = scope.launch { pagerState.springAnimateToPage(tab.ordinal) }
    }

    /** Follows the pager, except while it passes other pages on the way to the selected one. */
    fun sync() {
        if (!moving) selected = Tab.entries[pagerState.currentPage]
    }

    /** 1 on the page itself, 0 from a full page away. */
    fun nearness(tab: Tab): Float =
        (1f - abs(pagerState.currentPage + pagerState.currentPageOffsetFraction - tab.ordinal)).coerceIn(0f, 1f)
}

@Composable
private fun rememberTabState(pagerState: PagerState): TabState {
    val scope = rememberCoroutineScope()
    return remember(pagerState) {
        // It was between two pages if another screen came up on the way from one to the other.
        pagerState.requestScrollToPage(pagerState.currentPage)
        TabState(pagerState, scope)
    }
}
