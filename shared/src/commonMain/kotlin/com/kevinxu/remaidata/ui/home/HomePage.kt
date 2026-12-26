package com.kevinxu.remaidata.ui.home

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Analysis
import com.kevinxu.remaidata.data.model.Best50
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.GOAL_SIZE
import com.kevinxu.remaidata.data.model.PatternForm
import com.kevinxu.remaidata.data.model.Plan
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.data.model.Suggestion
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.components.ownSwipes
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.scores.PullToSync
import com.kevinxu.remaidata.ui.scores.rememberBest50
import com.kevinxu.remaidata.ui.scores.rememberSyncAction
import com.kevinxu.remaidata.ui.settings.formatTime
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
import kotlin.math.abs

/** How many songs a strip shows; whoever wants more of them has the library for that. */
private const val STRIP_SIZE = 12
private const val STRIP_COLUMNS = 6

/** How many patterns stand for what the player is good at, and for what they are not. */
private const val STRONGEST = 4
private const val WEAKEST = 3

/** Side of the jackets of what to play next. */
private val JacketSize = 148.dp
private val JacketGap = 14.dp

/**
 * Where the app opens: the player, their scores and what these say, how far they have come, and a few songs. [color]
 * is taken from the upper screen; it marks the player and what is within their reach.
 */
@Composable
fun HomePage(color: Color, bottomInset: Dp) {
    val settings by LocalAppGraph.current.settings.settings.collectAsStateWithLifecycle()
    if (settings.token != null) {
        PullToSync(Modifier.fillMaxSize().statusBarsPadding()) { HomeList(true, color, bottomInset, Modifier.fillMaxSize()) }
    } else {
        HomeList(false, color, bottomInset, Modifier.fillMaxSize().statusBarsPadding())
    }
}

@Composable
private fun HomeList(signedIn: Boolean, color: Color, bottomInset: Dp, modifier: Modifier) {
    val graph = LocalAppGraph.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val plans by graph.plans.collectAsStateWithLifecycle()
    val favorites = remember(library, settings.favorites) {
        settings.favorites.reversed().mapNotNull { library?.byId?.get(it) }.take(STRIP_SIZE)
    }
    val latest = remember(library) { library?.songs.orEmpty().filter { it.isNew && !it.isUtage }.take(STRIP_SIZE) }
    val best = rememberBest50()
    val plan = plans?.played
    // Its place is kept while the charts are worked out.
    val hasNext = signedIn && best != null && plan?.charts?.isEmpty() != true

    // Not for the list as a whole: what scrolls sideways runs from one edge of the screen to the other.
    val sides = pagePadding(BoardWidth)
    val next = @Composable { Next(plan?.charts?.take(GOAL_SIZE), color, sides) }
    val inner = Modifier.padding(sides).padding(horizontal = PageMargin).fillMaxWidth()
    val wide = isWide()
    LazyColumn(modifier.fadingTop().overScrollVertical(), contentPadding = PaddingValues(bottom = bottomInset + 20.dp)) {
        item(key = "title") {
            Row(Modifier.padding(sides).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { PageTitle("主页") }
                // Its text ends at the margin; what can be tapped goes a little beyond.
                if (signedIn) SyncNote(Modifier.padding(end = PageMargin - 8.dp, top = 4.dp))
            }
        }
        if (wide) {
            item(key = "board") {
                Row(inner.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(PaneGap)) {
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(PaneGap)) {
                        Screen(signedIn, color, Modifier.fillMaxWidth())
                        if (signedIn) Total(best, plan, color, Modifier.fillMaxWidth().weight(1f))
                    }
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(PaneGap)) {
                        if (signedIn) {
                            Standing(color, Modifier.fillMaxWidth().weight(1f))
                            Progresses(color, Modifier.fillMaxWidth())
                        } else {
                            SignIn(Modifier.fillMaxWidth().weight(1f))
                        }
                    }
                }
            }
            if (hasNext) item(key = "next") { next() }
        } else {
            item(key = "screen") { Screen(signedIn, color, inner) }
            if (signedIn) {
                item(key = "total") { Total(best, plan, color, inner.padding(top = PaneGap)) }
                if (hasNext) item(key = "next") { next() }
                item(key = "standing") { Standing(color, inner.padding(top = if (hasNext) 26.dp else PaneGap)) }
                item(key = "progress") { Progresses(color, inner.padding(top = PaneGap)) }
            } else {
                item(key = "sign in") { SignIn(inner.padding(top = PaneGap)) }
            }
        }
        if (latest.isNotEmpty()) item(key = "latest") { Strip("新曲", latest, sides) }
        if (favorites.isNotEmpty()) item(key = "favorites") { Strip("收藏", favorites, sides) }
    }
}

/** The upper screen, in its own light. */
@Composable
private fun Screen(signedIn: Boolean, color: Color, modifier: Modifier) {
    val navigator = LocalNavigator.current
    PlayerHeader(
        modifier
            .shadow(22.dp, PaneShape, ambientColor = color, spotColor = color)
            .clip(PaneShape)
            .clickable(onClickLabel = if (signedIn) "设置上屏" else "登录", role = Role.Button) {
                navigator.push(if (signedIn) Route.Looks else Route.Login)
            },
    )
}

@Composable
private fun SignIn(modifier: Modifier) {
    val navigator = LocalNavigator.current
    Pane({ navigator.push(Route.Login) }, modifier) { PaneHeading("登录查分器", "同步水鱼或落雪的成绩，查看 B50、弱点分析和完成度") }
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

/** The total on its scale, with what the next few charts would add. Zero while there are no scores. */
@Composable
private fun Total(best: Best50?, plan: Plan?, color: Color, modifier: Modifier) {
    val p = Mai.palette
    val navigator = LocalNavigator.current
    val total = best?.total ?: 0
    val after = maxOf(total, plan?.totalAfter ?: 0)
    // The hundreds around both.
    val from = total / 100 * 100
    val to = (maxOf(after, total + 1) + 99) / 100 * 100
    fun part(rating: Int) = (rating - from) / (to - from).toFloat()
    Pane({ navigator.push(Route.Scores) }, modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("B50", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = p.sub, modifier = Modifier.weight(1f))
            Part("旧版本", best?.oldTotal ?: 0)
            Part("新版本", best?.newTotal ?: 0, Modifier.padding(start = 14.dp))
        }
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Bottom) {
            CountingNum(total, 46.sp, Modifier.weight(1f).opticalStart(46.sp))
            if (after > total) Num("+${after - total}", 22.sp, Modifier.padding(bottom = 7.dp), color = color)
        }
        Column(Modifier.padding(top = 10.dp)) {
            Ruler(part(total), color, reach = part(after))
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Num("$from", 11.sp, color = p.sub)
                Num("$to", 11.sp, color = p.sub)
            }
        }
    }
}

@Composable
private fun Part(label: String, total: Int, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.sp, color = Mai.palette.sub)
        Num("$total", 13.sp, Modifier.padding(start = 4.dp))
    }
}

/** The charts that add the most, large enough to want to play them. Null [charts] are still being worked out. */
@Composable
private fun Next(charts: List<Suggestion>?, color: Color, sides: PaddingValues) {
    val navigator = LocalNavigator.current
    val direction = LocalLayoutDirection.current
    Column(Modifier.padding(top = 26.dp)) {
        Row(
            Modifier.padding(sides).clickableNoRipple { navigator.push(Route.Suggestions) }.padding(horizontal = PageMargin).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("接下来打", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Mai.palette.ink, modifier = Modifier.weight(1f))
            Chevron()
        }
        val room = pageWidth().coerceAtMost(BoardWidth) - PageMargin * 2 - JacketGap * (GOAL_SIZE - 1)
        // Where all of them fit they share the width of the panes above, otherwise they scroll.
        if (room / GOAL_SIZE >= JacketSize * 0.85f) {
            Row(
                Modifier.padding(sides).padding(start = PageMargin, end = PageMargin, top = 12.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(JacketGap),
            ) {
                repeat(GOAL_SIZE) { index ->
                    val slot = Modifier.weight(1f)
                    if (charts == null || index < charts.size) Jacket(charts?.get(index), color, slot) else Spacer(slot)
                }
            }
        } else LazyRow(
            contentPadding = PaddingValues(
                start = sides.calculateStartPadding(direction) + PageMargin,
                end = sides.calculateEndPadding(direction) + PageMargin,
            ),
            horizontalArrangement = Arrangement.spacedBy(JacketGap),
            modifier = Modifier.padding(top = 12.dp).ownSwipes(),
        ) {
            if (charts == null) {
                items(GOAL_SIZE) { Jacket(null, color, Modifier.width(JacketSize)) }
            } else {
                items(charts, key = { "${it.song.id}-${it.chart.index}" }) { Jacket(it, color, Modifier.width(JacketSize)) }
            }
        }
    }
}

@Composable
private fun Jacket(item: Suggestion?, color: Color, modifier: Modifier) {
    val p = Mai.palette
    val navigator = LocalNavigator.current
    val open = if (item == null) Modifier else Modifier.clickableNoRipple { navigator.push(Route.SongDetail(item.song.id, item.chart.index)) }
    Column(modifier.then(open)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(14.dp)).background(p.ink.copy(alpha = 0.06f))) {
            if (item != null) {
                SongCover(item.song, Modifier.fillMaxSize(), radius = 14.dp)
                DifficultyTag(formatDs(item.chart.ds), item.chart.difficulty, Modifier.align(Alignment.BottomStart).padding(8.dp))
            }
        }
        Row(Modifier.padding(top = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                item?.song?.title.orEmpty(),
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = p.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Num(item?.run { "+$gain" }.orEmpty(), 17.sp, Modifier.padding(start = 8.dp), color = color)
        }
        Text(
            item?.run { "差 ${formatDecimal(target.minAchievement - (record?.achievements ?: 0.0), 4)}% 到 ${target.label}" }.orEmpty(),
            fontSize = 12.sp,
            color = p.sub,
            maxLines = 1,
            modifier = Modifier.padding(top = 3.dp),
        )
    }
}

/** How the player compares to everybody else, as a whole and by pattern. */
@Composable
private fun Standing(color: Color, modifier: Modifier) {
    val p = Mai.palette
    val navigator = LocalNavigator.current
    val analysis by LocalAppGraph.current.analysis.collectAsStateWithLifecycle()
    val strengths = (analysis as? Analysis.Done)?.strengths
    Pane({ navigator.push(Route.Strengths) }, modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("弱点分析", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = p.sub, modifier = Modifier.weight(1f))
            Chevron()
        }
        if (analysis != null && strengths == null) {
            Text(
                when (analysis) {
                    Analysis.NoScores -> "还没有成绩，同步之后就能和其他玩家比一比。"
                    Analysis.TooFew -> "成绩还不够多，多打一些再来看。"
                    else -> "看看哪些配置和谱面还能打得更好。"
                },
                fontSize = 14.sp,
                lineHeight = 20.sp,
                color = p.ink,
                modifier = Modifier.padding(top = 8.dp),
            )
            return@Pane
        }
        // Takes a moment after the start. Its place is kept until then, so that nothing below it moves.
        val shown by animateFloatAsState(if (strengths == null) 0f else 1f, tween(260), label = "strengths")
        val fading = Modifier.graphicsLayer { alpha = shown }
        Column {
            Row(Modifier.padding(top = 2.dp).then(fading), verticalAlignment = Alignment.Bottom) {
                Text("超过 ", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = p.ink, modifier = Modifier.padding(bottom = 4.dp))
                Num(formatDecimal((strengths?.usual ?: 0.0) * 100, 0), 34.sp)
                Text("% 的水鱼玩家", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = p.ink, modifier = Modifier.padding(start = 2.dp, bottom = 4.dp))
            }
            Ruler(strengths?.usual?.toFloat() ?: 0f, color, Modifier.padding(top = 8.dp))
        }
        val extremes = remember(strengths) { strengths?.patterns?.sortedByDescending { it.share }?.takeIf { it.size >= STRONGEST + WEAKEST } }
        if (strengths == null || extremes != null) {
            Shape(extremes?.run { take(STRONGEST) + takeLast(WEAKEST) }, strengths?.usual ?: 0.0, color, Modifier.padding(top = 20.dp))
        }
        if (strengths == null || strengths.short.isNotEmpty()) {
            Text("有 ${strengths?.short?.size} 张谱面没打出平时的水平", fontSize = 13.sp, color = p.sub, modifier = Modifier.padding(top = 14.dp).then(fading))
        }
    }
}

/** Patterns the player does better at rise above the line, the others hang below it. Only the line without [forms]. */
@Composable
private fun Shape(forms: List<PatternForm>?, usual: Double, color: Color, modifier: Modifier) {
    val p = Mai.palette
    val most = forms.orEmpty().maxOfOrNull { abs(it.share - usual) }?.coerceAtLeast(0.02) ?: 1.0
    val grown by grownTo(if (forms == null) 0f else 1f)
    Row(modifier.fillMaxWidth()) {
        repeat(forms?.size ?: (STRONGEST + WEAKEST)) { index ->
            val form = forms?.get(index)
            val part = form?.let { ((it.share - usual) / most).toFloat() } ?: 0f
            Column(
                Modifier.weight(1f).semantics(mergeDescendants = true) { if (form != null) stateDescription = if (part > 0) "比平时强" else "比平时弱" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(Modifier.fillMaxWidth().height(64.dp)) {
                    val middle = size.height * 0.58f
                    drawRect(p.ink.copy(alpha = 0.14f), topLeft = Offset(0f, middle), size = Size(size.width, 1.dp.toPx()))
                    if (form == null) return@Canvas
                    val room = if (part > 0) middle else size.height - middle
                    val length = (abs(part) * room * grown).coerceAtLeast(3.dp.toPx())
                    val width = 5.dp.toPx()
                    drawRoundRect(
                        // Pale where it may just as well be chance.
                        (if (part > 0) color else p.ink).copy(alpha = if (form.isClear) 1f else 0.32f),
                        topLeft = Offset((size.width - width) / 2, if (part > 0) middle - length else middle),
                        size = Size(width, length),
                        cornerRadius = CornerRadius(width / 2),
                    )
                }
                Text(form?.pattern?.name.orEmpty(), fontSize = 11.sp, color = p.sub, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

@Composable
private fun Progresses(color: Color, modifier: Modifier) {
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
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(PaneGap)) {
        Progress("${version.shortTitle} ${difficulty.label}", ofVersion, color, Modifier.weight(1f)) { navigator.push(Route.VersionProgress) }
        Progress("等级 $level", ofLevel, color, Modifier.weight(1f)) { navigator.push(Route.LevelProgress) }
    }
}

/** How many of [entries] have been played. */
@Composable
private fun Progress(title: String, entries: List<ProgressEntry>, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val p = Mai.palette
    val played = entries.count { it.record != null }
    Pane(onClick, modifier) {
        Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = p.sub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.Bottom) {
            Num("$played", 28.sp)
            Num(" / ${entries.size}", 14.sp, Modifier.padding(bottom = 4.dp), color = p.sub)
        }
        Ruler(played / entries.size.coerceAtLeast(1).toFloat(), color, Modifier.padding(top = 6.dp), marks = 22)
    }
}

/**
 * Songs in a row that scrolls from edge to edge; [sides] is what the page keeps free there. Wide pages have the room
 * to show all of them at once, in line with the panes.
 */
@Composable
private fun Strip(title: String, songs: List<Song>, sides: PaddingValues) {
    val direction = LocalLayoutDirection.current
    Column {
        SectionTitle(title, Modifier.padding(sides))
        if (isWide()) {
            Column(
                Modifier.padding(sides).padding(horizontal = PageMargin).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                songs.chunked(STRIP_COLUMNS).forEach { row ->
                    // The gap of the panes, so that half of the columns are as wide as one of those.
                    Row(horizontalArrangement = Arrangement.spacedBy(PaneGap)) {
                        repeat(STRIP_COLUMNS) { index ->
                            val slot = Modifier.weight(1f)
                            row.getOrNull(index)?.let { StripSong(it, slot) } ?: Spacer(slot)
                        }
                    }
                }
            }
        } else LazyRow(
            contentPadding = PaddingValues(
                start = sides.calculateStartPadding(direction) + PageMargin,
                end = sides.calculateEndPadding(direction) + PageMargin,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.ownSwipes(),
        ) {
            items(songs, key = { it.id }) { StripSong(it, Modifier.width(104.dp)) }
        }
    }
}

@Composable
private fun StripSong(song: Song, modifier: Modifier) {
    val navigator = LocalNavigator.current
    Column(modifier.clickableNoRipple { navigator.push(Route.SongDetail(song.id)) }) {
        SongCover(song, Modifier.fillMaxWidth().aspectRatio(1f), radius = 8.dp)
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
