package com.kevinxu.remaidata.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.ui.components.BoardWidth
import com.kevinxu.remaidata.ui.components.Chevron
import com.kevinxu.remaidata.ui.components.Gauge
import com.kevinxu.remaidata.ui.components.Num
import com.kevinxu.remaidata.ui.components.PageMargin
import com.kevinxu.remaidata.ui.components.PageTitle
import com.kevinxu.remaidata.ui.components.SongCover
import com.kevinxu.remaidata.ui.components.isWide
import com.kevinxu.remaidata.ui.components.pagePadding
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.scores.GOAL_SIZE
import com.kevinxu.remaidata.ui.scores.rememberPlans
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
    val signedIn = settings.token != null

    val version = remember(settings.lastVersionQuery, library) { selectedVersion(settings, library) }
    val difficulty = Difficulty.fromLevelIndex(settings.lastVersionDifficulty)
    val level = selectedLevel(settings)
    val ofVersion = remember(library, player, version, difficulty) { versionEntries(library, player, version, difficulty) }
    val ofLevel = remember(library, player, level) { levelEntries(library, player, level) }

    val wide = isWide()
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding().overScrollVertical(),
        contentPadding = pagePadding(BoardWidth, bottomInset + 16.dp),
    ) {
        item(key = "title") { PageTitle("工具") }
        item(key = "board") {
            Board(
                wide = wide,
                suggestions = { modifier ->
                    Suggested(signedIn, modifier) { navigator.push(if (signedIn) Route.Suggestions else Route.Login) }
                },
                version = { modifier ->
                    Progress("版本完成度", "${version.title} ${difficulty.label}", ofVersion, signedIn, modifier) {
                        navigator.push(if (signedIn) Route.VersionProgress else Route.Login)
                    }
                },
                level = { modifier ->
                    Progress("等级完成度", "等级 $level", ofLevel, signedIn, modifier) {
                        navigator.push(if (signedIn) Route.LevelProgress else Route.Login)
                    }
                },
                rating = { modifier ->
                    Tool("Rating 计算", "算单曲得分，或反推目标总分需要的达成率", { navigator.push(Route.RatingCalculator) }, modifier)
                },
                finale = { modifier ->
                    Tool("FiNALE 换算", "旧框成绩换算成 DX 达成率", { navigator.push(Route.FinaleConverter) }, modifier)
                },
            )
        }
    }
}

/** The tools below each other, or in two columns with the tall one next to two others. */
@Composable
private fun Board(
    wide: Boolean,
    suggestions: @Composable (Modifier) -> Unit,
    version: @Composable (Modifier) -> Unit,
    level: @Composable (Modifier) -> Unit,
    rating: @Composable (Modifier) -> Unit,
    finale: @Composable (Modifier) -> Unit,
) {
    val gap = Arrangement.spacedBy(10.dp)
    Column(Modifier.padding(horizontal = PageMargin, vertical = 5.dp), verticalArrangement = gap) {
        if (wide) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = gap) {
                suggestions(Modifier.weight(1f).fillMaxHeight())
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = gap) {
                    version(Modifier.weight(1f))
                    level(Modifier.weight(1f))
                }
            }
            Row(horizontalArrangement = gap) {
                rating(Modifier.weight(1f))
                finale(Modifier.weight(1f))
            }
        } else {
            suggestions(Modifier)
            version(Modifier)
            level(Modifier)
            rating(Modifier)
            finale(Modifier)
        }
    }
}

/** Shows the first few charts right away; their jackets say more than a description would. */
@Composable
private fun Suggested(signedIn: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val plan = if (signedIn) rememberPlans()?.played else null
    val charts = plan?.charts?.take(GOAL_SIZE).orEmpty()
    Tool(
        title = "推分建议",
        note = if (plan == null || charts.isEmpty()) "按你的成绩挑谱面" else "打成这 ${charts.size} 首，总分到 ${plan.totalAfter}",
        onClick = onClick,
        modifier = modifier,
        below = {
            if (charts.isNotEmpty()) {
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    charts.forEach { SongCover(it.song, Modifier.weight(1f).aspectRatio(1f)) }
                    repeat(GOAL_SIZE - charts.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        },
    ) { if (!signedIn) NeedsLogin() }
}

@Composable
private fun Progress(
    title: String,
    scope: String,
    entries: List<ProgressEntry>,
    signedIn: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val played = entries.count { it.record != null }
    val p = Mai.palette
    Tool(
        title = title,
        note = scope,
        onClick = onClick,
        modifier = modifier,
        below = {
            if (signedIn && entries.isNotEmpty()) {
                Gauge(played / entries.size.toFloat(), p.ink, Modifier.padding(top = 14.dp), track = p.ink.copy(alpha = 0.1f))
            }
        },
    ) {
        if (signedIn) {
            Num("$played", 20.sp)
            Num(" / ${entries.size}", 14.sp, color = p.sub)
        } else {
            NeedsLogin()
        }
    }
}

@Composable
private fun NeedsLogin() = Text("需要登录", fontSize = 13.sp, color = Mai.palette.sub)

/** One tool: a solid block that is a button as a whole. */
@Composable
private fun Tool(
    title: String,
    note: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    below: @Composable () -> Unit = {},
    value: @Composable RowScope.() -> Unit = {},
) {
    val p = Mai.palette
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(p.fill)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(16.dp),
        // Matters where the block is taller than its content, next to others.
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = p.ink)
                Text(note, fontSize = 13.sp, color = p.sub, modifier = Modifier.padding(top = 3.dp))
            }
            Spacer(Modifier.width(12.dp))
            value()
            Chevron(Modifier.padding(start = 6.dp))
        }
        below()
    }
}
