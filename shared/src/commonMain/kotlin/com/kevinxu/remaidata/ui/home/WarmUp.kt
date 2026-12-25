package com.kevinxu.remaidata.ui.home

import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import com.kevinxu.remaidata.AppGraph
import com.kevinxu.remaidata.data.model.GOAL_SIZE
import com.kevinxu.remaidata.data.model.Look
import com.kevinxu.remaidata.data.model.Outfit
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Pictures come from the device here, which takes a few frames. Nobody should wait for one that is stuck. */
private const val PATIENCE_MS = 500L

/** Brings the pictures at the top of the home page into memory, so that it is complete when it is first seen. */
internal suspend fun warmUpHome(graph: AppGraph, context: PlatformContext) {
    val own = graph.player.player.value?.data?.profile?.outfit ?: Outfit()
    val outfit = graph.settings.settings.value.outfit.orElse(own).orElse(Outfit.Default)
    val looks = listOf(Look.Board, Look.Plate, Look.Avatar).mapNotNull { look ->
        outfit.id(look)?.takeIf { it != Outfit.Default.id(look) }?.let(look::url)
    }
    val jackets = graph.plans.value?.played?.charts.orEmpty().take(GOAL_SIZE).map { it.song.coverUrl }
    val loader = SingletonImageLoader.get(context)
    withTimeoutOrNull(PATIENCE_MS) {
        coroutineScope {
            launch { warmUpLight(outfit.board!!, context) }
            // Those that would have to be downloaded are left to the page.
            for (url in looks + jackets) launch {
                loader.execute(ImageRequest.Builder(context).data(url).networkCachePolicy(CachePolicy.DISABLED).build())
            }
        }
    }
}
