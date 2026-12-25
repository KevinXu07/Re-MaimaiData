package com.kevinxu.remaidata.ui.scores

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Best50
import com.kevinxu.remaidata.ui.components.LocalToaster
import com.kevinxu.remaidata.ui.components.Ring
import com.kevinxu.remaidata.ui.components.SmallButton
import com.kevinxu.remaidata.ui.theme.Mai
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Refresh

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

/** Pulls the latest records and reports the outcome. */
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

/** Syncs, and shows that a sync is running no matter who started it. */
@Composable
fun SyncButton() {
    val syncing by LocalAppGraph.current.player.syncing.collectAsStateWithLifecycle()
    val sync = rememberSyncAction()
    SmallButton({ if (!syncing) sync() }) {
        if (syncing) {
            Ring(18.dp)
        } else {
            Icon(MiuixIcons.Refresh, contentDescription = "同步成绩", modifier = Modifier.size(18.dp), tint = Mai.palette.ink)
        }
    }
}
