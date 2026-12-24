package com.kevinxu.remaidata.ui.main

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.ui.components.Num
import com.kevinxu.remaidata.ui.components.PageMargin
import com.kevinxu.remaidata.ui.components.Ring
import com.kevinxu.remaidata.ui.components.TextAction
import com.kevinxu.remaidata.ui.components.clickableNoRipple
import com.kevinxu.remaidata.ui.scores.ScoresPage
import com.kevinxu.remaidata.ui.scores.rememberSyncAction
import com.kevinxu.remaidata.ui.settings.DataUpdateDialog
import com.kevinxu.remaidata.ui.settings.SettingsPage
import com.kevinxu.remaidata.ui.songs.FilterSheet
import com.kevinxu.remaidata.ui.songs.SongBrowserState
import com.kevinxu.remaidata.ui.songs.SongsPage
import com.kevinxu.remaidata.ui.theme.Mai
import com.kevinxu.remaidata.ui.tools.ToolsPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.springAnimateToPage
import kotlin.math.abs
import kotlin.math.roundToInt

private const val SONGS = 0
private const val SCORES = 1
private const val TOOLS = 2
private const val SETTINGS = 3
private val TabTitles = listOf("曲库", "成绩", "工具", "设置")

@Composable
fun MainScreen() {
    val graph = LocalAppGraph.current
    val pagerState = rememberPagerState(pageCount = { TabTitles.size })
    val tabs = rememberTabState(pagerState)
    val browser = remember { SongBrowserState() }
    val pendingUpdate by graph.pendingDataUpdate.collectAsStateWithLifecycle()
    LaunchedEffect(pagerState.currentPage) { tabs.sync() }

    // System back on a non-first tab returns to the first tab instead of leaving the app.
    val backEnabled by remember { derivedStateOf { tabs.selected != 0 } }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = backEnabled,
        onBackCompleted = { tabs.select(0) },
    )

    Scaffold(bottomBar = { WordBar(tabs, browser) }) { inner ->
        Box(Modifier.fillMaxSize().imePadding()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                flingBehavior = PagerDefaults.flingBehavior(state = pagerState, snapAnimationSpec = PagerNavigationSpringSpec),
                pageNestedScrollConnection = PagerDefaults.pageNestedScrollConnection(pagerState, Orientation.Horizontal),
                beyondViewportPageCount = 1,
                verticalAlignment = Alignment.Top,
            ) { page ->
                val bottom = inner.calculateBottomPadding()
                when (page) {
                    SONGS -> SongsPage(bottom, browser)
                    SCORES -> ScoresPage(bottom)
                    TOOLS -> ToolsPage(bottom)
                    SETTINGS -> SettingsPage(bottom)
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

/**
 * The page titles double as navigation: the current one is set large, the others wait next to it at a
 * smaller size, and sizes trade places as the pager moves. The right end holds the current page's action.
 */
@Composable
private fun WordBar(tabs: TabState, browser: SongBrowserState) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Mai.palette.page)
            .navigationBarsPadding()
            .height(56.dp)
            .padding(start = PageMargin - WordGap / 2, end = PageMargin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f).fillMaxHeight().selectableGroup()) {
            TabTitles.forEachIndexed { index, title -> Word(title, index, tabs) }
        }
        AnimatedContent(
            targetState = tabs.selected,
            transitionSpec = { fadeIn(tween(180, delayMillis = 60)) togetherWith fadeOut(tween(90)) },
            contentAlignment = Alignment.CenterEnd,
            modifier = Modifier.offset(y = 3.dp), // on the words' baseline
            label = "barAction",
        ) { tab ->
            when (tab) {
                SONGS -> FilterAction(browser)
                SCORES -> SyncAction()
            }
        }
    }
}

private val WordGap = 18.dp

@Composable
private fun Word(title: String, index: Int, tabs: TabState) {
    val pager = tabs.pagerState
    Box(
        Modifier
            .fillMaxHeight()
            .selectable(
                selected = tabs.selected == index,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = { tabs.select(index) },
            )
            .layout { measurable, constraints ->
                val word = measurable.measure(Constraints())
                val near = (1f - abs(pager.currentPage + pager.currentPageOffsetFraction - index)).coerceIn(0f, 1f)
                val scale = lerp(0.68f, 1f, near)
                val gap = WordGap.roundToPx()
                val baseline = word[FirstBaseline]
                layout((word.width * scale).roundToInt() + gap, constraints.maxHeight) {
                    word.placeWithLayer(gap / 2, (constraints.maxHeight * 0.66f).roundToInt() - baseline) {
                        scaleX = scale
                        scaleY = scale
                        alpha = lerp(0.42f, 1f, near)
                        transformOrigin = TransformOrigin(0f, baseline / word.height.toFloat())
                    }
                }
            },
    ) { Text(title, fontSize = 25.sp, fontWeight = FontWeight.Bold, color = Mai.palette.ink, maxLines = 1, softWrap = false) }
}

@Composable
private fun FilterAction(browser: SongBrowserState) {
    Row(
        Modifier.height(48.dp).clickableNoRipple { browser.showFilter = true },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("筛选", fontSize = 16.sp, color = Mai.palette.ink)
        if (browser.filter.activeCount > 0) Num("${browser.filter.activeCount}", 18.sp)
    }
}

@Composable
private fun SyncAction() {
    val graph = LocalAppGraph.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val syncing by graph.player.syncing.collectAsStateWithLifecycle()
    val sync = rememberSyncAction()
    if (settings.token == null) return
    Box(Modifier.height(48.dp), contentAlignment = Alignment.CenterEnd) {
        if (syncing) Ring(20.dp) else TextAction("同步", onClick = sync)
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
