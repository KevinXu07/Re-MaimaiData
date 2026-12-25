package com.kevinxu.remaidata.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.network.HttpException
import coil3.request.ImageRequest
import com.kevinxu.remaidata.data.model.GameVersion
import com.kevinxu.remaidata.data.model.Look
import com.kevinxu.remaidata.data.model.Outfit
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.resources.Res
import com.kevinxu.remaidata.resources.look_avatar
import com.kevinxu.remaidata.resources.look_board
import com.kevinxu.remaidata.resources.look_plate
import com.kevinxu.remaidata.resources.ver_maimai
import com.kevinxu.remaidata.resources.ver_maimai_finale
import com.kevinxu.remaidata.resources.ver_maimai_green
import com.kevinxu.remaidata.resources.ver_maimai_green_plus
import com.kevinxu.remaidata.resources.ver_maimai_milk
import com.kevinxu.remaidata.resources.ver_maimai_milk_plus
import com.kevinxu.remaidata.resources.ver_maimai_murasaki
import com.kevinxu.remaidata.resources.ver_maimai_murasaki_plus
import com.kevinxu.remaidata.resources.ver_maimai_orange
import com.kevinxu.remaidata.resources.ver_maimai_orange_plus
import com.kevinxu.remaidata.resources.ver_maimai_pink
import com.kevinxu.remaidata.resources.ver_maimai_pink_plus
import com.kevinxu.remaidata.resources.ver_maimai_plus
import com.kevinxu.remaidata.resources.ver_maimaidx_2021
import com.kevinxu.remaidata.resources.ver_maimaidx_2022
import com.kevinxu.remaidata.resources.ver_maimaidx_2023
import com.kevinxu.remaidata.resources.ver_maimaidx_2024
import com.kevinxu.remaidata.resources.ver_maimaidx_2025
import com.kevinxu.remaidata.resources.ver_maimaidx_2026
import com.kevinxu.remaidata.resources.ver_maimaidx_2027
import com.kevinxu.remaidata.resources.ver_maimaidx_cn
import com.kevinxu.remaidata.ui.theme.Mai
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import kotlin.math.roundToInt

/** Jackets Diving-Fish has answered 404 for in this session, so that they are not asked for on every scroll. */
private val missingCovers = mutableStateSetOf<String>()

/** Song jacket. Shows whatever size of it is in memory, such as the one from a list, until the right one is ready. */
@Composable
fun SongCover(
    song: Song,
    modifier: Modifier = Modifier,
    radius: Dp = 6.dp,
    /** Called once the jacket is there, or once it is certain that there is none. */
    onSettled: () -> Unit = {},
) {
    val context = LocalPlatformContext.current
    var failed by remember(song.coverUrl) { mutableStateOf(false) }
    val url = if (failed || song.coverUrl in missingCovers) song.officialCoverUrl else song.coverUrl
    AsyncImage(
        model = remember(url, context) {
            ImageRequest.Builder(context).data(url).placeholderMemoryCacheKey(url).build()
        },
        contentDescription = null,
        onSuccess = { onSettled() },
        onError = { error ->
            if (url == song.coverUrl) {
                failed = true
                if ((error.result.throwable as? HttpException)?.response?.code == 404) missingCovers += url
            } else {
                onSettled()
            }
        },
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(RoundedCornerShape(radius)).background(Mai.palette.fill),
    )
}

/** A picture of the game: the default one from the app, any other from LXNS. */
@Composable
fun LookPicture(look: Look, id: Int, description: String?, modifier: Modifier = Modifier) {
    if (id == Outfit.Default.id(look)) {
        val own = when (look) {
            Look.Avatar -> Res.drawable.look_avatar
            Look.Plate -> Res.drawable.look_plate
            else -> Res.drawable.look_board
        }
        Image(painterResource(own), description, modifier, contentScale = ContentScale.Crop)
        return
    }
    val context = LocalPlatformContext.current
    val url = look.url(id)
    AsyncImage(
        // The server is slow at times; the small one from the list will do until the large one is ready.
        model = remember(url, context) { ImageRequest.Builder(context).data(url).placeholderMemoryCacheKey(url).build() },
        contentDescription = description,
        contentScale = ContentScale.Crop,
        modifier = modifier,
    )
}

/**
 * Up to [limit] songs at random whose jackets need no download, [others] only if there are too few [preferred] ones.
 * Without enough of those, some that do.
 */
suspend fun coversAtHand(context: PlatformContext, preferred: List<Song>, others: List<Song>, limit: Int): List<Song> =
    withContext(Dispatchers.IO) {
        val cache = SingletonImageLoader.get(context).diskCache
        val songs = (preferred.shuffled() + others.shuffled()).distinctBy { it.id }
        val stored = songs.asSequence().filter { cache?.openSnapshot(it.coverUrl)?.close() != null }.take(limit).toList()
        if (stored.size >= MIN_COVERS) stored else (stored + songs).distinctBy { it.id }.take(MIN_COVERS)
    }

private const val MIN_COVERS = 6

@Composable
fun VersionLogo(version: GameVersion, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(versionDrawable(version)),
        contentDescription = version.title,
        modifier = modifier,
        contentScale = ContentScale.Fit,
    )
}

private fun versionDrawable(version: GameVersion): DrawableResource = when (version) {
    GameVersion.MAIMAI -> Res.drawable.ver_maimai
    GameVersion.MAIMAI_PLUS -> Res.drawable.ver_maimai_plus
    GameVersion.GREEN -> Res.drawable.ver_maimai_green
    GameVersion.GREEN_PLUS -> Res.drawable.ver_maimai_green_plus
    GameVersion.ORANGE -> Res.drawable.ver_maimai_orange
    GameVersion.ORANGE_PLUS -> Res.drawable.ver_maimai_orange_plus
    GameVersion.PINK -> Res.drawable.ver_maimai_pink
    GameVersion.PINK_PLUS -> Res.drawable.ver_maimai_pink_plus
    GameVersion.MURASAKI -> Res.drawable.ver_maimai_murasaki
    GameVersion.MURASAKI_PLUS -> Res.drawable.ver_maimai_murasaki_plus
    GameVersion.MILK -> Res.drawable.ver_maimai_milk
    GameVersion.MILK_PLUS -> Res.drawable.ver_maimai_milk_plus
    GameVersion.FINALE -> Res.drawable.ver_maimai_finale
    GameVersion.DX -> Res.drawable.ver_maimaidx_cn
    GameVersion.DX2021 -> Res.drawable.ver_maimaidx_2021
    GameVersion.DX2022 -> Res.drawable.ver_maimaidx_2022
    GameVersion.DX2023 -> Res.drawable.ver_maimaidx_2023
    GameVersion.DX2024 -> Res.drawable.ver_maimaidx_2024
    GameVersion.DX2025 -> Res.drawable.ver_maimaidx_2025
    GameVersion.DX2026 -> Res.drawable.ver_maimaidx_2026
    GameVersion.DX2027 -> Res.drawable.ver_maimaidx_2027
}

fun formatAchievement(value: Double): String {
    val scaled = (value * 10000).roundToInt()
    val intPart = scaled / 10000
    val frac = (scaled % 10000).toString().padStart(4, '0')
    return "$intPart.$frac%"
}

fun formatDs(value: Double): String {
    val scaled = (value * 10).roundToInt()
    return "${scaled / 10}.${scaled % 10}"
}

fun formatDecimal(value: Double, digits: Int): String {
    var factor = 1
    repeat(digits) { factor *= 10 }
    val scaled = (value * factor).roundToInt()
    val sign = if (scaled < 0) "-" else ""
    val abs = kotlin.math.abs(scaled)
    return if (digits == 0) "$sign$abs" else "$sign${abs / factor}.${(abs % factor).toString().padStart(digits, '0')}"
}
