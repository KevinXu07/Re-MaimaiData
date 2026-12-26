package com.kevinxu.remaidata.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import com.kevinxu.remaidata.data.local.ThemeMode
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.platform.ApplyAppearance
import com.kevinxu.remaidata.resources.Res
import com.kevinxu.remaidata.resources.baloo2_bold
import org.jetbrains.compose.resources.Font
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.darkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme

/**
 * The interface itself is black, white and gray. Color is reserved for data: a [Tone] always means a
 * difficulty. Only what lies behind some pages has others: those of the board the player has chosen on the main
 * pages, those of the jacket on the page of a song. See [OnGlow].
 */
@Immutable
data class Palette(
    val page: Color,
    val sheet: Color,
    val ink: Color,
    val sub: Color,
    val faint: Color,
    val fill: Color,
    val alert: Color,
    val dark: Boolean,
    /** Whether the page is a colored one, so that blocks on it are glass. */
    val lit: Boolean = false,
)

/** The same colors where the page shines through: grays that go with any color below them. */
private fun Palette.lit() = copy(
    sub = ink.copy(alpha = 0.62f),
    faint = ink.copy(alpha = 0.34f),
    fill = Color.White.copy(alpha = if (dark) 0.09f else 0.6f),
    lit = true,
)

/** Colors of one difficulty: a solid [block] with [onBlock] text, or [text] directly on the page. */
@Immutable
data class Tone(val block: Color, val onBlock: Color, val text: Color)

internal val LightPalette = Palette(
    page = Color.White,
    sheet = Color.White,
    ink = Color(0xFF17181B),
    sub = Color(0xFF6F737B),
    faint = Color(0xFFB4B7BD),
    fill = Color(0xFFF0F1F3),
    alert = Color(0xFFD23B3B),
    dark = false,
)

internal val DarkPalette = Palette(
    page = Color(0xFF111214),
    sheet = Color(0xFF1A1B1E),
    ink = Color(0xFFEDEEF0),
    sub = Color(0xFF959AA2),
    faint = Color(0xFF585C64),
    fill = Color(0xFF25272B),
    alert = Color(0xFFFF6F6A),
    dark = true,
)

private val LocalPalette = staticCompositionLocalOf { LightPalette }
private val LocalNumerals = staticCompositionLocalOf<FontFamily> { FontFamily.Default }

object Mai {
    val palette: Palette
        @Composable @ReadOnlyComposable
        get() = LocalPalette.current

    @Composable
    @ReadOnlyComposable
    fun tone(difficulty: Difficulty): Tone = tone(difficulty, LocalPalette.current.dark)

    /** Style for scores, constants and ratings: the rounded numeral face with fixed-width digits. */
    @Composable
    @ReadOnlyComposable
    fun numerals(size: TextUnit, color: Color = LocalPalette.current.ink): TextStyle = TextStyle(
        color = color,
        fontFamily = LocalNumerals.current,
        fontWeight = FontWeight.Bold,
        fontSize = size,
        // The bundled file's vertical metrics are trimmed to 1 em with the capitals centered.
        fontFeatureSettings = "tnum",
    )
}

private fun tone(difficulty: Difficulty, dark: Boolean): Tone {
    fun of(block: Long, onBlock: Long, light: Long, night: Long) =
        Tone(Color(block), Color(onBlock), Color(if (dark) night else light))
    return when (difficulty) {
        Difficulty.BASIC -> of(0xFF3DB450, 0xFFFFFFFF, 0xFF2B9A41, 0xFF5CCB6D)
        Difficulty.ADVANCED -> of(0xFFF7B322, 0xFF342300, 0xFFC27F00, 0xFFF5B942)
        Difficulty.EXPERT -> of(0xFFF0526B, 0xFFFFFFFF, 0xFFE0415B, 0xFFFF7A8E)
        Difficulty.MASTER -> of(0xFF8E46D0, 0xFFFFFFFF, 0xFF873FCB, 0xFFB98AEB)
        Difficulty.REMASTER -> of(0xFFDCC4F4, 0xFF4F2378, 0xFFA473D6, 0xFFD9BDF5)
        Difficulty.UTAGE, Difficulty.UTAGE_2P -> of(0xFFD8439F, 0xFFFFFFFF, 0xFFC93490, 0xFFF27FC6)
    }
}

/** Feeds the neutral palette to the MiuiX widgets (switches, sliders, sheets, dialogs). */
private fun miuixColors(p: Palette): Colors {
    val track = if (p.dark) Color(0xFF44474E) else Color(0xFFCFD2D7)
    return if (p.dark) {
        darkColorScheme(
            primary = p.ink, onPrimary = p.page, primaryVariant = p.ink, onPrimaryVariant = p.page,
            secondary = track, onSecondary = Color(0xFFB9BDC4),
            background = p.page, onBackground = p.ink, surface = p.page, onSurface = p.ink,
            surfaceVariant = p.sheet, surfaceContainer = p.sheet, surfaceContainerHigh = p.fill, surfaceContainerHighest = p.fill,
            onSurfaceContainer = p.ink, onSurfaceSecondary = p.ink, onSurfaceVariantSummary = p.sub, onSurfaceVariantActions = p.faint,
            sliderBackground = p.fill, sliderKeyPoint = p.faint, sliderKeyPointForeground = p.faint,
        )
    } else {
        lightColorScheme(
            primary = p.ink, onPrimary = p.page, primaryVariant = p.ink, onPrimaryVariant = p.page,
            secondary = track, onSecondary = Color.White,
            background = p.page, onBackground = p.ink, surface = p.page, onSurface = p.ink,
            surfaceVariant = p.sheet, surfaceContainer = p.sheet, surfaceContainerHigh = p.fill, surfaceContainerHighest = p.fill,
            onSurfaceContainer = p.ink, onSurfaceSecondary = p.ink, onSurfaceVariantSummary = p.sub, onSurfaceVariantActions = p.faint,
            sliderBackground = p.fill, sliderKeyPoint = p.faint, sliderKeyPointForeground = p.faint,
        )
    }
}

/** For [content] on a colored page. */
@Composable
fun OnGlow(content: @Composable () -> Unit) {
    val palette = Mai.palette
    CompositionLocalProvider(LocalPalette provides remember(palette) { palette.lit() }, content)
}

/** For what a page on a colored background opens above itself. */
@Composable
fun OffGlow(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalPalette provides if (Mai.palette.dark) DarkPalette else LightPalette, content)
}

@Composable
fun AppTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    ApplyAppearance(themeMode)
    val dark = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val palette = if (dark) DarkPalette else LightPalette
    val colors = remember(palette) { miuixColors(palette) }
    val numerals = FontFamily(Font(Res.font.baloo2_bold, FontWeight.Bold))
    MiuixTheme(colors = colors) {
        CompositionLocalProvider(
            LocalPalette provides palette,
            LocalNumerals provides numerals,
            content = content,
        )
    }
}
