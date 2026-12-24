package com.kevinxu.remaidata.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.remote.DataUpdateInfo
import com.kevinxu.remaidata.ui.components.LocalToaster
import com.kevinxu.remaidata.ui.components.PrimaryButton
import com.kevinxu.remaidata.ui.components.QuietButton
import com.kevinxu.remaidata.ui.theme.Mai
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.overlay.OverlayDialog

/** Confirms and performs a song-data download; [onDone] runs after success, failure or dismissal. */
@Composable
fun DataUpdateDialog(info: DataUpdateInfo?, onDone: () -> Unit) {
    val graph = LocalAppGraph.current
    val toaster = LocalToaster.current
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }

    OverlayDialog(
        show = info != null,
        title = "有新的曲目数据",
        summary = info?.let { "${graph.songs.library.value?.dataVersion.orEmpty()} → ${it.dataVersion}" },
        backgroundColor = Mai.palette.sheet,
        onDismissRequest = { if (!downloading) onDone() },
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuietButton("以后再说", { if (!downloading) onDone() }, Modifier.weight(1f))
            PrimaryButton(
                text = "更新",
                busy = downloading,
                modifier = Modifier.weight(1f),
                onClick = {
                    val target = info ?: return@PrimaryButton
                    downloading = true
                    scope.launch {
                        runCatching { graph.songs.applyDataUpdate(target) }
                            .onSuccess { toaster.show("曲目数据已更新到 ${target.dataVersion}") }
                            .onFailure { toaster.show("更新失败：${it.message ?: "网络错误"}") }
                        downloading = false
                        onDone()
                    }
                },
            )
        }
    }
}
