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
import com.kevinxu.remaidata.ui.home.HomePage
import com.kevinxu.remaidata.ui.scores.ScoresPage
import com.kevinxu.remaidata.ui.settings.DataUpdateDialog
import com.kevinxu.remaidata.ui.settings.SettingsPage
import com.kevinxu.remaidata.ui.songs.FilterSheet
import com.kevinxu.remaidata.ui.songs.SongBrowserState
import com.kevinxu.remaidata.ui.songs.SongsPage
import com.kevinxu.remaidata.ui.theme.Mai
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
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
    LaunchedEffect(pagerState.currentPage) { tabs.sync() }

    // System back on a non-first tab returns to the first tab instead of leaving the app.
    val backEnabled by remember { derivedStateOf { tabs.selected != Tab.Home } }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = backEnabled,
        onBackCompleted = { tabs.select(Tab.Home) },
    )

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
        Box(Modifier.fillMaxSize().then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier).imePadding()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                flingBehavior = PagerDefaults.flingBehavior(state = pagerState, snapAnimationSpec = PagerNavigationSpringSpec),
                pageNestedScrollConnection = PagerDefaults.pageNestedScrollConnection(pagerState, Orientation.Horizontal),
                beyondViewportPageCount = 1,
                verticalAlignment = Alignment.Top,
            ) { page ->
                val bottom = inner.calculateBottomPadding()
                when (Tab.entries[page]) {
                    Tab.Home -> HomePage(
                        bottomInset = bottom,
                        onSearch = { tabs.select(Tab.Songs, onArrived = browser.searchField::requestFocus) },
                        onScores = { tabs.select(Tab.Scores) },
                    )
                    Tab.Songs -> SongsPage(bottom, browser)
                    Tab.Scores -> ScoresPage(bottom)
                    Tab.Settings -> SettingsPage(bottom)
                }
            }
        }
        FilterSheet(
            show = browser.showFilter,
            filter = browser.filter,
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
    private var animating = false

    /** [onArrived] runs once the page has come to rest, unless something else is selected before that. */
    fun select(tab: Tab, onArrived: () -> Unit = {}) {
        if (tab == selected) return
        selected = tab
        job?.cancel()
        animating = true
        job = scope.launch {
            try {
                pagerState.springAnimateToPage(tab.ordinal)
            } finally {
                animating = false
            }
            onArrived()
        }
    }

    fun sync() {
        if (!animating) selected = Tab.entries[pagerState.currentPage]
    }

    /** 1 on the page itself, 0 from a full page away. */
    fun nearness(tab: Tab): Float =
        (1f - abs(pagerState.currentPage + pagerState.currentPageOffsetFraction - tab.ordinal)).coerceIn(0f, 1f)
}

@Composable
private fun rememberTabState(pagerState: PagerState): TabState {
    val scope = rememberCoroutineScope()
    return remember(pagerState) { TabState(pagerState, scope) }
}
