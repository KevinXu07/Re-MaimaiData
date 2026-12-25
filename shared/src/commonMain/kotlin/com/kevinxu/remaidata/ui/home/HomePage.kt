package com.kevinxu.remaidata.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Analysis
import com.kevinxu.remaidata.data.model.Best50
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.scores.PullToSync
import com.kevinxu.remaidata.ui.scores.rememberBest50
import com.kevinxu.remaidata.ui.scores.rememberSyncAction
import com.kevinxu.remaidata.ui.settings.formatTime
import com.kevinxu.remaidata.ui.scores.verdict
import com.kevinxu.remaidata.ui.theme.Mai
import com.kevinxu.remaidata.ui.tools.ProgressEntry
import com.kevinxu.remaidata.ui.tools.levelEntries
import com.kevinxu.remaidata.ui.tools.selectedLevel
import com.kevinxu.remaidata.ui.tools.selectedVersion
import com.kevinxu.remaidata.ui.tools.versionEntries
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.utils.overScrollVertical
import kotlin.math.roundToInt

/** How many songs a strip shows; whoever wants more of them has the library for that. */
private const val STRIP_SIZE = 12

/** How many jackets stand for the best 50. */
private const val TOP_SIZE = 5

/** Where the app opens: the player, their scores and what these say, how far they have come, and a few songs. */
@Composable
fun HomePage(bottomInset: Dp) {
    val graph = LocalAppGraph.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    if (settings.token != null) {
        PullToSync(Modifier.fillMaxSize().statusBarsPadding()) { HomeList(true, bottomInset, Modifier.fillMaxSize()) }
    } else {
        HomeList(false, bottomInset, Modifier.fillMaxSize().statusBarsPadding())
    }
}

@Composable
private fun HomeList(signedIn: Boolean, bottomInset: Dp, modifier: Modifier) {
    val graph = LocalAppGraph.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val favorites = remember(library, settings.favorites) {
        settings.favorites.reversed().mapNotNull { library?.byId?.get(it) }.take(STRIP_SIZE)
    }
    val latest = remember(library) { library?.songs.orEmpty().filter { it.isNew && !it.isUtage }.take(STRIP_SIZE) }

    // Not for the list as a whole: strips run from one edge of the screen to the other.
    val sides = pagePadding(BoardWidth)
    LazyColumn(modifier.overScrollVertical(), contentPadding = PaddingValues(bottom = bottomInset + 20.dp)) {
        item(key = "title") {
            Row(Modifier.padding(sides).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { PageTitle("主页") }
                // Its text ends at the margin; what can be tapped goes a little beyond.
                if (signedIn) SyncNote(Modifier.padding(end = PageMargin - 8.dp, top = 4.dp))
            }
        }
        item(key = "board") { Board(signedIn, Modifier.padding(sides).padding(horizontal = PageMargin)) }
        if (latest.isNotEmpty()) item(key = "latest") { Strip("新曲", latest, sides) }
        if (favorites.isNotEmpty()) item(key = "favorites") { Strip("收藏", favorites, sides) }
    }
}

/** When the scores were last pulled. Tapping it does so again. */
@Composable
private fun SyncNote(modifier: Modifier) {
    val p = Mai.palette
    val graph = LocalAppGraph.current
    val player by graph.player.player.collectAsStateWithLifecycle()
    val syncing by graph.player.syncing.collectAsStateWithLifecycle()
    val sync = rememberSyncAction()
    val syncedAt = player?.data?.syncedAt
    Row(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = !syncing, onClickLabel = "同步成绩", role = Role.Button, onClick = sync)
            .heightIn(min = 44.dp)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val text = when {
            syncing -> "正在同步"
            syncedAt != null -> "${formatTime(syncedAt, shortToday = true)} 同步"
            else -> "同步成绩"
        }
        Text(text, fontSize = 13.sp, color = p.sub, maxLines = 1)
        Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
            if (syncing) Ring(15.dp) else Icon(MiuixIcons.Refresh, contentDescription = null, modifier = Modifier.size(15.dp), tint = p.sub)
        }
    }
}

/** Everything about the player, in one column or two. */
@Composable
private fun Board(signedIn: Boolean, modifier: Modifier) {
    val navigator = LocalNavigator.current
    val header = @Composable { size: Modifier ->
        PlayerHeader(
            size.clip(TileShape).clickable(onClickLabel = if (signedIn) "设置上屏" else "登录", role = Role.Button) {
                navigator.push(if (signedIn) Route.Looks else Route.Login)
            },
        )
    }
    val summary = @Composable { size: Modifier ->
        if (signedIn) {
            Summary(size)
        } else {
            Tile({ navigator.push(Route.Login) }, size) { TileHeading("登录查分器", "同步水鱼或落雪的成绩，查看 B50、弱点分析和完成度") }
        }
    }
    if (isWide()) {
        Row(modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(BoardGap)) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(BoardGap)) {
                header(Modifier.fillMaxWidth())
                if (signedIn) Progresses(Modifier)
            }
            summary(Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(BoardGap)) {
            header(Modifier.fillMaxWidth())
            summary(Modifier.fillMaxWidth())
            if (signedIn) Progresses(Modifier)
        }
    }
}

/** The best 50 in short, and below it how that compares to everybody else. */
@Composable
private fun Summary(modifier: Modifier) {
    val p = Mai.palette
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val analysis by graph.analysis.collectAsStateWithLifecycle()
    val best = rememberBest50()
    val top = remember(best, library) {
        best?.run { (old + new).sortedByDescending { it.rating }.mapNotNull { library?.byId?.get(it.songId) }.distinct().take(TOP_SIZE) }
    }
    Column(modifier.clip(TileShape).background(p.fill)) {
        Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { navigator.push(Route.Scores) }.padding(16.dp)) {
            TileHeading("成绩（B50）", total = best?.total?.toString())
            JacketRow(top, TOP_SIZE, Modifier.padding(top = 12.dp))
            if (best != null) Halves(best, Modifier.padding(top = 12.dp))
        }
        Box(Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(1.dp).background(p.ink.copy(alpha = 0.08f)))
        Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { navigator.push(Route.Strengths) }.padding(16.dp)) {
            val strengths = (analysis as? Analysis.Done)?.strengths
            // Takes a moment after the start. Its place is kept until then, so that nothing below it moves.
            val shown by animateFloatAsState(if (analysis == null) 0f else 1f, tween(220), label = "strengths")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (strengths != null) "你超过 ${formatDecimal(strengths.usual * 100, 0)}% 的水鱼玩家" else "和其他玩家比一比",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = p.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).graphicsLayer { alpha = shown },
                )
                Text("弱点分析", fontSize = 13.sp, color = p.sub, modifier = Modifier.padding(start = 8.dp, end = 2.dp))
                Chevron()
            }
            Text(
                when {
                    strengths != null -> verdict(strengths) + if (strengths.short.isEmpty()) "" else "有 ${strengths.short.size} 张谱面没打出平时的水平。"
                    analysis == Analysis.TooFew -> "成绩还不够多，多打一些再来看。"
                    else -> "看看哪些配置和谱面还能打得更好。"
                },
                fontSize = 13.sp,
                lineHeight = 19.sp,
                color = p.sub,
                minLines = 2,
                modifier = Modifier.padding(top = 4.dp).graphicsLayer { alpha = shown },
            )
        }
    }
}

/** The two halves of the best 50, each as wide as its share of the total unless its text needs more. */
@Composable
private fun Halves(best: Best50, modifier: Modifier) {
    val p = Mai.palette
    val share = best.oldTotal / best.total.coerceAtLeast(1).toFloat()
    val split = remember { Animatable(0.5f) }
    LaunchedEffect(share) { split.animateTo(share, tween(700, easing = FastOutSlowInEasing)) }
    Layout(
        content = {
            Half("旧版本", best.oldTotal, p.ink, p.page)
            Half("新版本", best.newTotal, p.ink.copy(alpha = 0.1f), p.ink)
        },
        modifier = modifier.fillMaxWidth(),
    ) { (old, new), constraints ->
        val gap = 4.dp.roundToPx()
        val room = constraints.maxWidth - gap
        val least = old.maxIntrinsicWidth(Constraints.Infinity)
        val left = (room * split.value).roundToInt().coerceIn(least, (room - new.maxIntrinsicWidth(Constraints.Infinity)).coerceAtLeast(least))
        val first = old.measure(Constraints.fixedWidth(left))
        val second = new.measure(Constraints.fixedWidth((room - left).coerceAtLeast(0)))
        layout(constraints.maxWidth, maxOf(first.height, second.height)) {
            first.placeRelative(0, 0)
            second.placeRelative(left + gap, 0)
        }
    }
}

@Composable
private fun Half(label: String, total: Int, fill: Color, text: Color) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(fill).heightIn(min = 28.dp).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        Text(label, fontSize = 12.sp, color = text.copy(alpha = 0.76f), maxLines = 1)
        Num("$total", 14.sp, color = text)
    }
}

@Composable
private fun Progresses(modifier: Modifier) {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()

    val version = remember(settings.lastVersionQuery, library) { selectedVersion(settings, library) }
    val difficulty = Difficulty.fromLevelIndex(settings.lastVersionDifficulty)
    val level = selectedLevel(settings)
    val ofVersion = remember(library, player, version, difficulty) { versionEntries(library, player, version, difficulty) }
    val ofLevel = remember(library, player, level) { levelEntries(library, player, level) }
    SideBySide(
        modifier,
        { Progress("版本完成度", "${version.shortTitle} ${difficulty.label}", ofVersion, it) { navigator.push(Route.VersionProgress) } },
        { Progress("等级完成度", "等级 $level", ofLevel, it) { navigator.push(Route.LevelProgress) } },
    )
}

/** How many of [entries] have been played. */
@Composable
private fun Progress(title: String, note: String, entries: List<ProgressEntry>, modifier: Modifier, onClick: () -> Unit) {
    val p = Mai.palette
    Tile(onClick, modifier) {
        TileHeading(title, note)
        val played = entries.count { it.record != null }
        Column(Modifier.padding(top = 14.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Num("$played", 22.sp)
                Num(" / ${entries.size}", 14.sp, Modifier.padding(bottom = 2.dp), color = p.sub)
            }
            Gauge(played / entries.size.coerceAtLeast(1).toFloat(), p.ink, Modifier.padding(top = 8.dp), track = p.ink.copy(alpha = 0.1f))
        }
    }
}

/** Songs in a row that scrolls from edge to edge; [sides] is what the page keeps free there. */
@Composable
private fun Strip(title: String, songs: List<Song>, sides: PaddingValues) {
    val navigator = LocalNavigator.current
    val direction = LocalLayoutDirection.current
    Column {
        SectionTitle(title, Modifier.padding(sides))
        LazyRow(
            contentPadding = PaddingValues(
                start = sides.calculateStartPadding(direction) + PageMargin,
                end = sides.calculateEndPadding(direction) + PageMargin,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(songs, key = { it.id }) { song ->
                Column(Modifier.width(104.dp).clickableNoRipple { navigator.push(Route.SongDetail(song.id)) }) {
                    SongCover(song, Modifier.size(104.dp), radius = 8.dp)
                    Text(
                        song.title,
                        fontSize = 13.sp,
                        color = Mai.palette.ink,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        }
    }
}
