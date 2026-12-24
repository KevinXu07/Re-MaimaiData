package com.kevinxu.remaidata.ui.scores

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Best50
import com.kevinxu.remaidata.ui.components.LocalToaster
import kotlinx.coroutines.launch

/** Best 50 of the signed-in player; null until records are available. */
@Composable
fun rememberBest50(): Best50? {
    val graph = LocalAppGraph.current
    val player by graph.player.player.collectAsStateWithLifecycle()
    val library by graph.songs.library.collectAsStateWithLifecycle()
    return remember(player, library) {
        player?.data?.records?.let { records -> Best50.from(records) { id -> library?.byId?.get(id)?.isNew } }
    }
}

/** Pulls records from Diving-Fish and reports the outcome. */
@Composable
fun rememberSyncAction(): () -> Unit {
    val graph = LocalAppGraph.current
    val toaster = LocalToaster.current
    val scope = rememberCoroutineScope()
    return remember(graph, toaster, scope) {
        {
            scope.launch {
                graph.player.sync()
                    .onSuccess { toaster.show("成绩已同步") }
                    .onFailure { toaster.show(it.message ?: "同步失败") }
            }
        }
    }
}
