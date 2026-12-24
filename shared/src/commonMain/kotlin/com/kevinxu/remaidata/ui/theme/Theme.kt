package com.kevinxu.remaidata.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import com.kevinxu.remaidata.data.local.AccentPalette
import com.kevinxu.remaidata.data.local.ThemeMode
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.Genre
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

@Composable
fun AppTheme(
    themeMode: ThemeMode,
    accent: AccentPalette,
    content: @Composable () -> Unit,
) {
    val controller = remember(themeMode, accent) {
        val monet = accent != AccentPalette.Classic
        val mode = when (themeMode) {
            ThemeMode.System -> if (monet) ColorSchemeMode.MonetSystem else ColorSchemeMode.System
            ThemeMode.Light -> if (monet) ColorSchemeMode.MonetLight else ColorSchemeMode.Light
            ThemeMode.Dark -> if (monet) ColorSchemeMode.MonetDark else ColorSchemeMode.Dark
        }
        ThemeController(
            colorSchemeMode = mode,
            // null key color = system wallpaper colors (Wallpaper) or the MIUI default (Classic).
            keyColor = accent.argb?.let { Color(it) },
            paletteStyle = ThemePaletteStyle.Vibrant,
        )
    }
    MiuixTheme(controller = controller, content = content)
}

@Composable
fun isAppInDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.System -> isSystemInDarkTheme()
    ThemeMode.Light -> false
    ThemeMode.Dark -> true
}

/** Domain colors carried over from the original app so genres/difficulties stay recognisable. */
object MaiColors {
    fun genre(genre: Genre): Color = when (genre) {
        Genre.POPS -> Color(0xFFFF9C24)
        Genre.NICONICO -> Color(0xFF12B4FF)
        Genre.TOUHOU -> Color(0xFFCA6FEB)
        Genre.VARIETY -> Color(0xFF55C934)
        Genre.MAIMAI -> Color(0xFFFF4646)
        Genre.ONGEKI_CHUNI -> Color(0xFF319DF8)
        Genre.UTAGE -> Color(0xFFDC39B8)
    }

    fun difficulty(difficulty: Difficulty): Color = when (difficulty) {
        Difficulty.BASIC -> Color(0xFF45C94D)
        Difficulty.ADVANCED -> Color(0xFFF5A40C)
        Difficulty.EXPERT -> Color(0xFFFF5E73)
        Difficulty.MASTER -> Color(0xFF9F51DC)
        Difficulty.REMASTER -> Color(0xFFC97BEA)
        Difficulty.UTAGE, Difficulty.UTAGE_2P -> Color(0xFFDC39B8)
    }

    val DxGold = Color(0xFFF2B33D)
    val Positive = Color(0xFF2DB56B)
    val Negative = Color(0xFFE5484D)
}
