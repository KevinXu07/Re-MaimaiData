package com.kevinxu.remaidata.ui.navigation

import androidx.compose.runtime.staticCompositionLocalOf
import com.kevinxu.remaidata.data.model.Shortfall
import kotlinx.serialization.Serializable
import top.yukonga.miuix.kmp.nav.core.NavBackStack
import top.yukonga.miuix.kmp.nav.core.NavKey

@Serializable
sealed interface Route : NavKey {
    @Serializable data object Main : Route
    @Serializable data class SongDetail(val songId: Int, val chart: Int? = null) : Route
    @Serializable data class CoverViewer(val songId: Int) : Route
    @Serializable data object Login : Route
    @Serializable data object Scores : Route
    @Serializable data object Suggestions : Route
    @Serializable data object Strengths : Route
    @Serializable data class Pattern(val id: Int) : Route
    @Serializable data class Short(val by: Shortfall) : Route
    @Serializable data object Best50Picture : Route
    @Serializable data object RatingCalculator : Route
    @Serializable data object FinaleConverter : Route
    @Serializable data object VersionProgress : Route
    @Serializable data object LevelProgress : Route
    @Serializable data object RandomPick : Route
    @Serializable data object Looks : Route
    @Serializable data object About : Route
}

class Navigator(private val backStack: NavBackStack) {
    fun push(route: Route) {
        // Avoid stacking the exact same destination twice (double taps).
        if (backStack.lastOrNull() != route && route !in backStack) backStack.add(route)
    }

    fun pop() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    fun replaceTop(route: Route) {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        push(route)
    }
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("Navigator not provided") }
