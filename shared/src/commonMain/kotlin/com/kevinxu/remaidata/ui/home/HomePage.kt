package com.kevinxu.remaidata.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Best50
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.scores.GOAL_SIZE
import com.kevinxu.remaidata.ui.scores.SyncButton
import com.kevinxu.remaidata.ui.scores.rememberBest50
import com.kevinxu.remaidata.ui.scores.rememberPlans
import com.kevinxu.remaidata.ui.theme.Mai
import com.kevinxu.remaidata.ui.tools.ProgressEntry
import com.kevinxu.remaidata.ui.tools.levelEntries
import com.kevinxu.remaidata.ui.tools.selectedLevel
import com.kevinxu.remaidata.ui.tools.selectedVersion
import com.kevinxu.remaidata.ui.tools.versionEntries
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.basic.Search
import top.yukonga.miuix.kmp.utils.overScrollVertical

/** How many songs a strip shows; whoever wants more of them has the library for that. */
private const val STRIP_SIZE = 12

private val Gap = 10.dp

/** Where the app opens: how the player stands, the tools with what they have to say, and a few songs. */
@Composable
fun HomePage(bottomInset: Dp, onSearch: () -> Unit, onScores: () -> Unit) {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val signedIn = settings.token != null

    val favorites = remember(library, settings.favorites) {
        settings.favorites.reversed().mapNotNull { library?.byId?.get(it) }.take(STRIP_SIZE)
    }
    val latest = remember(library) { library?.songs.orEmpty().filter { it.isNew && !it.isUtage }.take(STRIP_SIZE) }

    val wide = isWide()
    // Not for the list as a whole: strips run from one edge of the screen to the other.
    val sides = pagePadding(BoardWidth)
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding().overScrollVertical(),
        contentPadding = PaddingValues(bottom = bottomInset + 20.dp),
    ) {
        item(key = "top") {
            val standing = @Composable { modifier: Modifier ->
                if (signedIn) Standing(onScores, modifier) else SignIn(modifier) { navigator.push(Route.Login) }
            }
            if (wide) {
                Row(Modifier.padding(sides).padding(horizontal = PageMargin).padding(top = 18.dp, bottom = 20.dp), verticalAlignment = Alignment.Bottom) {
                    standing(Modifier.weight(1f))
                    Spacer(Modifier.width(PageMargin * 2))
                    SearchEntry(onSearch, Modifier.weight(1f))
                }
            } else {
                Column(Modifier.padding(sides).padding(horizontal = PageMargin).padding(top = 18.dp, bottom = 20.dp)) {
                    standing(Modifier)
                    SearchEntry(onSearch, Modifier.padding(top = 20.dp))
                }
            }
        }
        item(key = "board") { Board(signedIn, wide, Modifier.padding(sides).padding(horizontal = PageMargin)) }
        if (favorites.isNotEmpty()) item(key = "favorites") { Strip("收藏", favorites, sides) }
        if (latest.isNotEmpty()) item(key = "latest") { Strip("新曲", latest, sides) }
    }
}

/** Name and total, with how much of it the two halves of the best 50 make up. */
@Composable
private fun Standing(onClick: () -> Unit, modifier: Modifier) {
    val graph = LocalAppGraph.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()
    val syncing by graph.player.syncing.collectAsStateWithLifecycle()
    val best = rememberBest50()
    val name = player?.data?.profile?.run { nickname.ifBlank { username } } ?: settings.currentAccount?.label.orEmpty()
    Column(modifier) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f).clickableNoRipple(onClick)) {
                Text(name, fontSize = 15.sp, color = Mai.palette.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (best != null) {
                    CountingNum(best.total, 44.sp, Modifier.padding(top = 2.dp).opticalStart(44.sp))
                } else {
                    Text(
                        if (syncing) "正在同步成绩" else "还没有成绩",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = Mai.palette.ink,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
            Box(Modifier.padding(bottom = 4.dp)) { SyncButton() }
        }
        if (best != null) Halves(best, Modifier.padding(top = 12.dp).clickableNoRipple(onClick))
    }
}

@Composable
private fun Halves(best: Best50, modifier: Modifier) {
    val p = Mai.palette
    val grown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grown.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(4.dp)) {
            val gap = 3.dp.toPx()
            val old = (size.width - gap) * (best.oldTotal / best.total.coerceAtLeast(1).toFloat())
            val corner = CornerRadius(size.height / 2)
            drawRoundRect(p.ink, size = Size(old * grown.value, size.height), cornerRadius = corner)
            drawRoundRect(p.faint, Offset(old + gap, 0f), Size((size.width - gap - old) * grown.value, size.height), corner)
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Half("旧版本", best.oldTotal)
            Half("新版本", best.newTotal)
        }
    }
}

@Composable
private fun Half(label: String, total: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontSize = 13.sp, color = Mai.palette.sub)
        Num("$total", 15.sp)
    }
}

@Composable
private fun SignIn(modifier: Modifier, onClick: () -> Unit) {
    Column(modifier) {
        Num("MaimaiData", 32.sp, Modifier.opticalStart(32.sp))
        Tile(onClick, Modifier.fillMaxWidth().padding(top = 16.dp)) {
            Heading("登录查分器", "同步水鱼或落雪的成绩，查看 B50、推分建议和完成度")
        }
    }
}

/** Looks like the search field of the library, which is where it leads. */
@Composable
private fun SearchEntry(onClick: () -> Unit, modifier: Modifier) {
    val p = Mai.palette
    Row(
        modifier.fillMaxWidth().height(46.dp).clip(RoundedCornerShape(8.dp)).background(p.fill)
            .clickable(onClickLabel = "搜索", role = Role.Button, onClick = onClick).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(MiuixIcons.Basic.Search, contentDescription = null, Modifier.size(20.dp), tint = p.sub)
        Text("曲名、别名、曲师、ID", fontSize = 16.sp, color = p.sub, maxLines = 1)
    }
}

/** The tools. Those about the player's scores only appear once there is a player. */
@Composable
private fun Board(signedIn: Boolean, wide: Boolean, modifier: Modifier) {
    val navigator = LocalNavigator.current
    val calculators = @Composable { row: Modifier ->
        SideBySide(
            row,
            { Tool("Rating 计算", "单曲得分、目标反推", it) { navigator.push(Route.RatingCalculator) } },
            { Tool("FiNALE 换算", "旧框成绩换达成率", it) { navigator.push(Route.FinaleConverter) } },
        )
    }
    val random = @Composable { Tile({ navigator.push(Route.RandomPick) }, Modifier.fillMaxWidth()) { Heading("随机选曲", "指定难度和流派，抽一首来打") } }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Gap)) {
        when {
            !signedIn -> {
                random()
                calculators(Modifier)
            }
            wide -> Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(Gap)) {
                    Suggested(Modifier.fillMaxWidth().weight(1f))
                    random()
                }
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(Gap)) {
                    Progresses(Modifier.weight(1f))
                    calculators(Modifier)
                }
            }
            else -> {
                Suggested(Modifier)
                Progresses(Modifier)
                random()
                calculators(Modifier)
            }
        }
    }
}

/** Two blocks of the same size next to each other. */
@Composable
private fun SideBySide(modifier: Modifier, first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    Row(modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Gap)) {
        first(Modifier.weight(1f).fillMaxHeight())
        second(Modifier.weight(1f).fillMaxHeight())
    }
}

/** Shows the first few charts right away; their jackets say more than a description would. */
@Composable
private fun Suggested(modifier: Modifier) {
    val navigator = LocalNavigator.current
    val plan = rememberPlans()?.played
    val charts = plan?.charts?.take(GOAL_SIZE).orEmpty()
    val note = if (plan == null || charts.isEmpty()) "按你的成绩挑谱面" else "打成这 ${charts.size} 首，总分到 ${plan.totalAfter}"
    Tile({ navigator.push(Route.Suggestions) }, modifier) {
        Heading("推分建议", note)
        if (plan == null || charts.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(GOAL_SIZE) { index ->
                    val slot = Modifier.weight(1f).aspectRatio(1f)
                    val chart = charts.getOrNull(index)
                    when {
                        chart != null -> SongCover(chart.song, slot)
                        plan == null -> Box(slot.clip(RoundedCornerShape(6.dp)).background(Mai.palette.ink.copy(alpha = 0.06f)))
                        else -> Spacer(slot)
                    }
                }
            }
        }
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
        { Tool("版本完成度", "${version.shortTitle} ${difficulty.label}", it, ofVersion) { navigator.push(Route.VersionProgress) } },
        { Tool("等级完成度", "等级 $level", it, ofLevel) { navigator.push(Route.LevelProgress) } },
    )
}

/** Half-width block, with how many of [entries] have been played if there are any. */
@Composable
private fun Tool(title: String, note: String, modifier: Modifier, entries: List<ProgressEntry> = emptyList(), onClick: () -> Unit) {
    val p = Mai.palette
    Tile(onClick, modifier) {
        Heading(title, note)
        if (entries.isNotEmpty()) {
            val played = entries.count { it.record != null }
            Column(Modifier.padding(top = 14.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Num("$played", 22.sp)
                    Num(" / ${entries.size}", 14.sp, Modifier.padding(bottom = 2.dp), color = p.sub)
                }
                Gauge(played / entries.size.toFloat(), p.ink, Modifier.padding(top = 8.dp), track = p.ink.copy(alpha = 0.1f))
            }
        }
    }
}

/** Solid block that is a button as a whole. */
@Composable
private fun Tile(onClick: () -> Unit, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(10.dp)).background(Mai.palette.fill).clickable(role = Role.Button, onClick = onClick).padding(16.dp),
        // Matters where the block is taller than its content, next to others.
        verticalArrangement = Arrangement.SpaceBetween,
        content = content,
    )
}

@Composable
private fun Heading(title: String, note: String) {
    val p = Mai.palette
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Chevron()
        }
        Text(note, fontSize = 13.sp, lineHeight = 18.sp, color = p.sub, modifier = Modifier.padding(top = 2.dp))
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
