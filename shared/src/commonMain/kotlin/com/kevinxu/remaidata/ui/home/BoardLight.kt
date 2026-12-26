package com.kevinxu.remaidata.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.PlatformContext
import coil3.compose.LocalPlatformContext
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Look
import com.kevinxu.remaidata.data.model.Outfit
import com.kevinxu.remaidata.resources.Res
import com.kevinxu.remaidata.resources.look_board
import com.kevinxu.remaidata.ui.components.Drawing
import com.kevinxu.remaidata.ui.components.Light
import com.kevinxu.remaidata.ui.components.Shine
import com.kevinxu.remaidata.ui.components.lightOf
import com.kevinxu.remaidata.ui.components.picture
import com.kevinxu.remaidata.ui.components.shine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.ExperimentalResourceApi
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.getDrawableResourceBytes
import org.jetbrains.compose.resources.getSystemResourceEnvironment

/** The upper screen lights what is around it: the main pages take their colours from the board the player has chosen. */
@Composable
internal fun boardLight(): Light {
    val context = LocalPlatformContext.current
    val settings by LocalAppGraph.current.settings.settings.collectAsStateWithLifecycle()
    val board = settings.outfit.orElse(gameOutfit()).orElse(Outfit.Default).board!!
    // Coming back to the page finds the light on. After a change of boards the old one shines until the new one does.
    val shine by produceState(shines[board] ?: shines.values.lastOrNull(), board) { value = shine(board, context) ?: value }
    return lightOf(shine)
}

/** By id of the board. Only touched on the main thread. */
private val shines = LinkedHashMap<Int, Shine>()

/** Boards are read at a tenth of their size. */
private const val SAMPLE_WIDTH = 108
private const val SAMPLE_HEIGHT = 45

/** From this share on a color sets the tone of the whole board. Below it, it is a detail, though a good one to mark things with. */
private const val PREVAILING = 0.02f

/** Has to be called on the main thread, and does the work elsewhere. */
private suspend fun shine(board: Int, context: PlatformContext): Shine? = shines[board] ?: withContext(Dispatchers.Default) {
    boardPicture(board, context)?.shine(SAMPLE_WIDTH, SAMPLE_HEIGHT, hold = 0.3f, prevailing = PREVAILING)
}?.also { shines[board] = it }

/** Reads the light of [board] ahead of time. */
internal suspend fun warmUpLight(board: Int, context: PlatformContext) {
    shine(board, context)
}

@OptIn(ExperimentalResourceApi::class)
private suspend fun boardPicture(board: Int, context: PlatformContext): Drawing? {
    if (board != Outfit.Default.board) return picture(Look.Board.url(board), SAMPLE_WIDTH, SAMPLE_HEIGHT, context)
    val own = getDrawableResourceBytes(getSystemResourceEnvironment(), Res.drawable.look_board).decodeToImageBitmap()
    return { drawImage(own, dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.Medium) }
}
