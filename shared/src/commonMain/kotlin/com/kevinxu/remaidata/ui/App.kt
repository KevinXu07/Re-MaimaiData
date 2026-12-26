package com.kevinxu.remaidata.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.ImageLoader
import coil3.compose.LocalPlatformContext
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import com.kevinxu.remaidata.AppGraph
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.ui.detail.CoverViewerScreen
import com.kevinxu.remaidata.ui.detail.SongDetailScreen
import com.kevinxu.remaidata.ui.main.LocalSystemBar
import com.kevinxu.remaidata.ui.main.MainScreen
import com.kevinxu.remaidata.ui.main.SystemBarState
import com.kevinxu.remaidata.ui.main.SystemBottomBar
import com.kevinxu.remaidata.ui.main.hasSystemBottomBar
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Navigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.home.LooksScreen
import com.kevinxu.remaidata.ui.home.warmUpHome
import com.kevinxu.remaidata.ui.scores.Best50PictureScreen
import com.kevinxu.remaidata.ui.scores.LoginScreen
import com.kevinxu.remaidata.ui.scores.PatternScreen
import com.kevinxu.remaidata.ui.scores.ScoresScreen
import com.kevinxu.remaidata.ui.scores.ShortScreen
import com.kevinxu.remaidata.ui.scores.StrengthsScreen
import com.kevinxu.remaidata.ui.scores.SuggestionsScreen
import com.kevinxu.remaidata.ui.settings.AboutScreen
import com.kevinxu.remaidata.ui.components.LocalToaster
import com.kevinxu.remaidata.ui.components.ToastHost
import com.kevinxu.remaidata.ui.components.Toaster
import com.kevinxu.remaidata.ui.theme.AppTheme
import com.kevinxu.remaidata.ui.tools.FinaleConverterScreen
import com.kevinxu.remaidata.ui.tools.LevelProgressScreen
import com.kevinxu.remaidata.ui.tools.RandomPickScreen
import com.kevinxu.remaidata.ui.tools.RatingCalculatorScreen
import com.kevinxu.remaidata.ui.tools.VersionProgressScreen
import top.yukonga.miuix.kmp.nav.core.NavCornerClipMode
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.nav.transition.NavTransitions
import top.yukonga.miuix.kmp.theme.MiuixTheme

val LocalAppVersion = staticCompositionLocalOf { "" }

@Composable
fun App(appVersion: String) {
    val graph = remember { AppGraph.instance }
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val loaded by graph.ready.collectAsStateWithLifecycle()
    val context = LocalPlatformContext.current
    // Not again when the system recreates the activity.
    var ready by remember { mutableStateOf(graph.opened.isCompleted) }
    LaunchedEffect(loaded) {
        if (!loaded || ready) return@LaunchedEffect
        warmUpHome(graph, context)
        ready = true
    }

    setSingletonImageLoaderFactory { context ->
        ImageLoader.Builder(context)
            .components { add(KtorNetworkFetcherFactory(httpClient = { graph.api.client })) }
            .crossfade(180)
            .build()
    }

    val toaster = remember { Toaster() }
    val systemBar = remember { SystemBarState() }
    var opened by rememberSaveable { mutableStateOf(false) }

    CompositionLocalProvider(
        LocalAppGraph provides graph,
        LocalAppVersion provides appVersion,
        LocalToaster provides toaster,
        LocalSystemBar provides systemBar,
    ) {
        AppTheme(themeMode = settings.themeMode) {
            Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface)) {
                Opening(
                    ready = ready,
                    onOpened = {
                        opened = true
                        graph.opened.complete(Unit)
                    },
                ) { AppNavHost() }
                if (ready && hasSystemBottomBar) SystemBottomBar(systemBar, opened, Modifier.align(Alignment.BottomCenter))
                ToastHost(toaster)
            }
        }
    }
}

@Composable
private fun AppNavHost() {
    val backStack = rememberNavBackStack<Route>(Route.Main)
    val navigator = remember(backStack) { Navigator(backStack) }
    val swipeBack = if (LocalLayoutDirection.current == LayoutDirection.Rtl) {
        NavSwipeDirection.RightToLeft
    } else {
        NavSwipeDirection.LeftToRight
    }
    val effects = NavDisplayEffects(
        cornerClipRadius = rememberNavSystemCornerRadius(),
        cornerClipMode = NavCornerClipMode.Leading,
        dimAmount = 0.25f,
        backdropColor = MiuixTheme.colorScheme.surface,
    )

    CompositionLocalProvider(LocalNavigator provides navigator) {
        NavDisplay(
            backStack = backStack,
            onBack = { navigator.pop() },
            transition = NavTransitions.MiuixDefault,
            effects = effects,
        ) {
            entry<Route.Main> { MainScreen() }
            entry<Route.SongDetail>(swipeDismiss = swipeBack) { SongDetailScreen(it.songId, it.chart) }
            entry<Route.CoverViewer>(
                transition = NavTransitions.Modal,
                swipeDismiss = NavSwipeDirection.TopToBottom,
            ) { CoverViewerScreen(it.songId) }
            entry<Route.Login>(transition = NavTransitions.Modal) { LoginScreen() }
            entry<Route.Best50Picture>(swipeDismiss = swipeBack) { Best50PictureScreen() }
            entry<Route.Scores>(swipeDismiss = swipeBack) { ScoresScreen() }
            entry<Route.Suggestions>(swipeDismiss = swipeBack) { SuggestionsScreen() }
            entry<Route.Strengths>(swipeDismiss = swipeBack) { StrengthsScreen() }
            entry<Route.Pattern>(swipeDismiss = swipeBack) { PatternScreen(it.id) }
            entry<Route.Short>(swipeDismiss = swipeBack) { ShortScreen(it.by) }
            entry<Route.RatingCalculator>(swipeDismiss = swipeBack) { RatingCalculatorScreen() }
            entry<Route.FinaleConverter>(swipeDismiss = swipeBack) { FinaleConverterScreen() }
            entry<Route.VersionProgress>(swipeDismiss = swipeBack) { VersionProgressScreen() }
            entry<Route.LevelProgress>(swipeDismiss = swipeBack) { LevelProgressScreen() }
            entry<Route.RandomPick>(swipeDismiss = swipeBack) { RandomPickScreen() }
            entry<Route.Looks>(swipeDismiss = swipeBack) { LooksScreen() }
            entry<Route.About>(swipeDismiss = swipeBack) { AboutScreen() }
        }
    }
}
