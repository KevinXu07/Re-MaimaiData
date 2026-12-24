package com.kevinxu.remaidata.ui.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.ui.components.Gauge
import com.kevinxu.remaidata.ui.components.Num
import com.kevinxu.remaidata.ui.components.PageMargin
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.scores.rememberBest50
import com.kevinxu.remaidata.ui.theme.Mai
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.utils.overScrollVertical

/** Each tool shows where the player stands in it, so the page is useful before opening anything. */
@Composable
fun ToolsPage(bottomInset: Dp) {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()
    val best = rememberBest50()
    val signedIn = settings.token != null

    val version = remember(settings.lastVersionQuery, library) { selectedVersion(settings, library) }
    val difficulty = Difficulty.fromLevelIndex(settings.lastVersionDifficulty)
    val level = selectedLevel(settings)
    val ofVersion = remember(library, player, version, difficulty) { versionEntries(library, player, version, difficulty) }
    val ofLevel = remember(library, player, level) { levelEntries(library, player, level) }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding().overScrollVertical(),
        contentPadding = PaddingValues(top = 16.dp, bottom = bottomInset + 16.dp),
    ) {
        item(key = "suggestions") {
            Tool("推分建议", "按你的成绩挑谱面", { navigator.push(if (signedIn) Route.Suggestions else Route.Login) }) {
                if (!signedIn) NeedsLogin()
            }
        }
        item(key = "version") {
            Progress("版本完成度", "${version.title} ${difficulty.label}", ofVersion, signedIn) {
                navigator.push(if (signedIn) Route.VersionProgress else Route.Login)
            }
        }
        item(key = "level") {
            Progress("等级完成度", "等级 $level", ofLevel, signedIn) {
                navigator.push(if (signedIn) Route.LevelProgress else Route.Login)
            }
        }
        item(key = "rating") {
            Tool("Rating 计算", "单曲与目标", { navigator.push(Route.RatingCalculator) }) {
                if (best != null) Num("${best.total}", 24.sp)
            }
        }
        item(key = "finale") {
            Tool("FiNALE 换算", "旧框成绩换算成 DX 达成率", { navigator.push(Route.FinaleConverter) })
        }
    }
}

@Composable
private fun Progress(title: String, scope: String, entries: List<ProgressEntry>, signedIn: Boolean, onClick: () -> Unit) {
    val played = entries.count { it.record != null }
    val p = Mai.palette
    Tool(
        title = title,
        note = scope,
        onClick = onClick,
        below = {
            if (signedIn && entries.isNotEmpty()) {
                Gauge(played / entries.size.toFloat(), p.ink, Modifier.padding(top = 14.dp))
            }
        },
    ) {
        if (signedIn) {
            Num("$played", 24.sp)
            Num(" / ${entries.size}", 15.sp, color = p.sub)
        } else {
            NeedsLogin()
        }
    }
}

@Composable
private fun NeedsLogin() = Text("需要登录", fontSize = 14.sp, color = Mai.palette.sub)

@Composable
private fun Tool(
    title: String,
    note: String,
    onClick: () -> Unit,
    below: @Composable () -> Unit = {},
    value: @Composable RowScope.() -> Unit = {},
) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = PageMargin, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Mai.palette.ink)
                Text(note, fontSize = 14.sp, color = Mai.palette.sub, modifier = Modifier.padding(top = 3.dp))
            }
            value()
        }
        below()
    }
}
