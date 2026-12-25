package com.kevinxu.remaidata.ui.scores

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.platform.rememberPictureExporter
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.theme.Mai
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/** The jackets of brand-new songs come from a slow server; after this long the picture goes without them. */
private const val COVER_TIMEOUT_MS = 20_000L

private enum class Action { Save, Share }

/** Shows the picture before it leaves the app, and saves or shares it. */
@Composable
fun Best50PictureScreen() {
    val graph = LocalAppGraph.current
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()
    val best = rememberBest50()
    val toaster = LocalToaster.current
    val scope = rememberCoroutineScope()
    val exporter = rememberPictureExporter()
    val layer = rememberGraphicsLayer()
    val settled = remember { mutableStateSetOf<Int>() }
    var running by remember { mutableStateOf<Action?>(null) }

    SubPage("B50 图片") {
        val data = player?.data
        val songs = library
        if (data == null || songs == null || best == null) {
            item(key = "empty") { EmptyNote("还没有成绩", message = "在主页下拉同步一次。") }
            return@SubPage
        }
        val date = isoDate(data.syncedAt)
        val covers = (best.old + best.new).mapNotNull { songs.byId[it.songId]?.id }.toSet()

        suspend fun picture(): ImageBitmap {
            withTimeoutOrNull(COVER_TIMEOUT_MS) { snapshotFlow { settled.containsAll(covers) }.first { it } }
            delay(300) // the last jacket is still fading in
            return layer.toImageBitmap()
        }

        fun run(action: Action) {
            if (running != null) return
            running = action
            scope.launch {
                try {
                    val name = "MaimaiData-B50-$date-${best.total}"
                    when (action) {
                        Action.Save -> {
                            val picture = picture()
                            val missing = (covers - settled).size
                            toaster.show(
                                when {
                                    !exporter.save(picture, name) -> "没有保存成功，请检查相册权限"
                                    missing > 0 -> "已保存，但有 $missing 张封面没加载出来"
                                    else -> "已保存到相册"
                                },
                            )
                        }
                        Action.Share -> if (!exporter.share(picture(), name)) toaster.show("图片生成失败")
                    }
                } finally {
                    running = null
                }
            }
        }

        item(key = "picture") {
            val shape = RoundedCornerShape(8.dp)
            Best50Picture(
                name = data.profile.nickname.ifBlank { data.profile.username },
                date = date,
                best = best,
                song = { songs.byId[it] },
                layer = layer,
                onSettled = { settled += it },
                modifier = Modifier
                    .padding(horizontal = PageMargin, vertical = 8.dp)
                    .fillMaxWidth()
                    .clip(shape)
                    .border(1.dp, Mai.palette.fill, shape)
                    .clearAndSetSemantics { contentDescription = "B50 图片预览" },
            )
        }
        item(key = "actions") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PrimaryButton("保存到相册", { run(Action.Save) }, Modifier.weight(1f), busy = running == Action.Save)
                QuietButton("分享", { run(Action.Share) }, Modifier.weight(1f), busy = running == Action.Share)
            }
        }
    }
}

private fun isoDate(epochMillis: Long): String =
    Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()
