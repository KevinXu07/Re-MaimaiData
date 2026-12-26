package com.kevinxu.remaidata.ui.detail

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import coil3.PlatformContext
import coil3.compose.LocalPlatformContext
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.ui.components.Light
import com.kevinxu.remaidata.ui.components.Shine
import com.kevinxu.remaidata.ui.components.lightOf
import com.kevinxu.remaidata.ui.components.picture
import com.kevinxu.remaidata.ui.components.shine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The page of a song is lit by its jacket. */
@Composable
internal fun jacketLight(song: Song): Light {
    val context = LocalPlatformContext.current
    val shine by produceState(shines[song.id], song.id) { value = shine(song, context) }
    return lightOf(shine)
}

/** By id of the song, the last ones looked at. Only touched on the main thread. */
private val shines = LinkedHashMap<Int, Shine>()
private const val KEPT = 24

private const val SAMPLE = 72

/** Has to be called on the main thread, and does the work elsewhere. */
private suspend fun shine(song: Song, context: PlatformContext): Shine? = shines[song.id] ?: withContext(Dispatchers.Default) {
    val jacket = picture(song.coverUrl, SAMPLE, SAMPLE, context) ?: picture(song.officialCoverUrl, SAMPLE, SAMPLE, context)
    // A jacket shows all of its colors. Only the strongest one, however little of it there is, keeps gray ones from looking dirty.
    jacket?.shine(SAMPLE, SAMPLE, hold = 0f)
}?.also {
    shines[song.id] = it
    if (shines.size > KEPT) shines.remove(shines.keys.first())
}
