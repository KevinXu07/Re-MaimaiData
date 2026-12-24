package com.kevinxu.remaidata.ui.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.remote.DataUpdateInfo
import com.kevinxu.remaidata.ui.components.LocalToaster
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.InfiniteProgressIndicator
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Confirms and performs a song-data download; [onDone] runs after success, failure or dismissal. */
@Composable
fun DataUpdateDialog(info: DataUpdateInfo?, onDone: () -> Unit) {
    val graph = LocalAppGraph.current
    val toaster = LocalToaster.current
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }

    OverlayDialog(
        show = info != null,
        title = "曲目数据有更新",
        summary = info?.let { "最新版本 ${it.dataVersion}，当前 ${graph.songs.library.value?.dataVersion.orEmpty()}" },
        onDismissRequest = { if (!downloading) onDone() },
    ) {
        AnimatedContent(targetState = downloading, label = "dataUpdate") { busy ->
            if (busy) {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    InfiniteProgressIndicator(color = MiuixTheme.colorScheme.primary)
                    Text("正在下载并导入…", modifier = Modifier.padding(top = 12.dp), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TextButton(text = "稍后", onClick = onDone, modifier = Modifier.weight(1f))
                    TextButton(
                        text = "更新",
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val target = info ?: return@TextButton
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
    }
}
