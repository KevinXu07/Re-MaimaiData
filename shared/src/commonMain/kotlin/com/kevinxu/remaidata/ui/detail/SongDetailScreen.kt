package com.kevinxu.remaidata.ui.detail

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Best50
import com.kevinxu.remaidata.data.model.Chart
import com.kevinxu.remaidata.data.model.ChartStat
import com.kevinxu.remaidata.data.model.ChartType
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.Pattern
import com.kevinxu.remaidata.data.model.Rank
import com.kevinxu.remaidata.data.model.Rating
import com.kevinxu.remaidata.data.model.Record
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.platform.plainTextClipEntry
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.scores.rememberBest50
import com.kevinxu.remaidata.ui.theme.Mai
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Favorites
import top.yukonga.miuix.kmp.icon.extended.FavoritesFill
import top.yukonga.miuix.kmp.utils.overScrollVertical
import kotlin.math.abs

/** Sheet of glass with a heading. */
@Composable
private fun Section(title: String, trailing: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Block(Modifier.padding(top = PaneGap)) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Mai.palette.sub, modifier = Modifier.weight(1f))
                if (trailing != null) Num(trailing, 14.sp, color = Mai.palette.sub)
            }
            content()
        }
    }
}

/** What is left empty of a bar: the fill of other pages is hard to see on glass. */
@Composable
private fun emptyBar(): Color = Mai.palette.ink.copy(alpha = 0.1f)

/** [initialChart] is the chart index to open with; null picks the hardest one up to Master. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongDetailScreen(songId: Int, initialChart: Int?) {
    val graph = LocalAppGraph.current
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val statsMap by graph.songs.chartStats.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val best = rememberBest50()
    val song = library?.byId?.get(songId)

    if (song == null) {
        SubPage("乐曲") { item { EmptyNote("找不到这首乐曲") } }
        return
    }

    var selected by rememberSaveable(songId) {
        mutableIntStateOf(
            song.charts.indexOfFirst { it.index == initialChart }.takeIf { it >= 0 }
                ?: song.charts.indexOfLast { it.difficulty <= Difficulty.MASTER }.coerceAtLeast(0),
        )
    }
    val chart = song.charts.getOrNull(selected) ?: song.charts.first()
    val record = player?.record(songId, chart.index)
    val stat = statsMap[songId]?.getOrNull(chart.index)
    val tags by graph.songs.patterns.collectAsStateWithLifecycle()
    val patterns = remember(tags, song, chart) { tags?.patternsOf(song, chart).orEmpty() }
    val tabs = remember(song) { song.charts.map { DifficultyTab(it.difficulty, it.level) } }

    val favorite: @Composable RowScope.() -> Unit = {
        FavoriteButton(songId in settings.favorites) { graph.settings.toggleFavorite(songId) }
    }
    val light = jacketLight(song)
    val chartItems: LazyListScope.() -> Unit = {
        stickyHeader(key = "tabs") {
            Box(Modifier.pageBackground().padding(vertical = 8.dp)) {
                DifficultyTabs(tabs, song.charts.indexOf(chart), onSelect = { selected = it })
            }
        }
        item(key = "constant") { Constant(chart, stat) }
        if (patterns.isNotEmpty()) item(key = "patterns") { Patterns(patterns) }
        if (player != null) item(key = "record") { OwnRecord(chart, record) }
        item(key = "notes") { NoteCounts(song, chart) }
        if (!chart.isUtage) item(key = "table") { RatingTable(song, chart, best, light.color) }
        if (stat?.cnt != null) item(key = "stats") { Statistics(chart, stat, record) }
    }

    LitPage(light) {
        if (isWide()) {
            SideBySide(song, favorite, chartItems)
        } else {
            val listState = rememberLazyListState()
            SubPage(
                title = song.title,
                titleAlpha = {
                    if (listState.firstVisibleItemIndex > 0) 1f else ((listState.firstVisibleItemScrollOffset - 120) / 160f).coerceIn(0f, 1f)
                },
                listState = listState,
                actions = favorite,
            ) {
                item(key = "header") { Header(song) }
                chartItems()
                // Last, because popular songs have dozens of aliases.
                if (song.aliases.isNotEmpty()) item(key = "aliases") { Aliases(song.aliases) }
            }
        }
    }
}

/** The song on the left and its charts on the right, each scrolling by itself. */
@Composable
private fun SideBySide(song: Song, actions: @Composable RowScope.() -> Unit, chartItems: LazyListScope.() -> Unit) {
    val direction = LocalLayoutDirection.current
    val outer = pagePadding(BoardWidth)
    val start = outer.calculateStartPadding(direction)
    val songWidth = (pageWidth() * 0.36f).coerceIn(260.dp, 360.dp)
    val songScroll = rememberScrollState()
    val density = LocalDensity.current
    SubPageFrame(
        title = song.title,
        // The name is below the jacket, which is about as tall as this column is wide.
        titleAlpha = { ((songScroll.value - with(density) { songWidth.toPx() }) / 160f).coerceIn(0f, 1f) },
        actions = actions,
    ) {
        Row(Modifier.fillMaxWidth().weight(1f)) {
            Column(
                Modifier.width(start + songWidth).fillMaxHeight().overScrollVertical().verticalScroll(songScroll)
                    .padding(start = start, bottom = subPageBottom()),
            ) {
                Column(Modifier.padding(horizontal = PageMargin).padding(top = 8.dp)) {
                    Jacket(song, Modifier.fillMaxWidth().aspectRatio(1f))
                    Spacer(Modifier.height(18.dp))
                    Names(song)
                    Facts(song)
                }
                if (song.aliases.isNotEmpty()) Aliases(song.aliases)
            }
            LazyColumn(
                Modifier.weight(1f).fillMaxHeight().overScrollVertical(),
                contentPadding = PaddingValues(end = outer.calculateEndPadding(direction), bottom = subPageBottom()),
                content = chartItems,
            )
        }
    }
}

@Composable
private fun FavoriteButton(isFavorite: Boolean, onToggle: () -> Unit) {
    val scale = remember { Animatable(1f) }
    var settled by remember { mutableStateOf(isFavorite) }
    LaunchedEffect(isFavorite) {
        if (isFavorite && !settled) {
            scale.snapTo(0.7f)
            scale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 500f))
        }
        settled = isFavorite
    }
    IconButton(onClick = onToggle) {
        Icon(
            imageVector = if (isFavorite) MiuixIcons.FavoritesFill else MiuixIcons.Favorites,
            contentDescription = if (isFavorite) "取消收藏" else "收藏",
            tint = if (isFavorite) Mai.palette.alert else Mai.palette.ink,
            modifier = Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value },
        )
    }
}

@Composable
private fun rememberCopy(): (String) -> Unit {
    val clipboard = LocalClipboard.current
    val toaster = LocalToaster.current
    val scope = rememberCoroutineScope()
    return { text ->
        scope.launch { clipboard.setClipEntry(plainTextClipEntry(text)) }
        toaster.show("已复制 $text")
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Modifier.copyOnLongPress(text: String, copy: (String) -> Unit): Modifier = combinedClickable(
    interactionSource = remember { MutableInteractionSource() },
    indication = null,
    onLongClickLabel = "复制",
    onLongClick = { copy(text) },
    onClick = {},
)

@Composable
private fun Header(song: Song) {
    Column(Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 8.dp, bottom = 12.dp)) {
        Row {
            Jacket(song, Modifier.size(128.dp))
            Spacer(Modifier.width(16.dp))
            Names(song, Modifier.weight(1f).heightIn(min = 128.dp))
        }
        Facts(song)
    }
}

@Composable
private fun Jacket(song: Song, modifier: Modifier) {
    val navigator = LocalNavigator.current
    SongCover(
        song = song,
        radius = 8.dp,
        modifier = modifier
            .clickableNoRipple { navigator.push(Route.CoverViewer(song.id)) }
            .semantics { contentDescription = "查看封面" },
    )
}

@Composable
private fun Names(song: Song, modifier: Modifier = Modifier) {
    val copy = rememberCopy()
    val p = Mai.palette
    Column(modifier, verticalArrangement = Arrangement.Center) {
        Text(
            song.title,
            fontSize = 21.sp,
            lineHeight = 27.sp,
            fontWeight = FontWeight.Bold,
            color = p.ink,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.copyOnLongPress(song.title, copy),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            song.artist,
            fontSize = 14.sp,
            lineHeight = 19.sp,
            color = p.sub,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.copyOnLongPress(song.artist, copy),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Facts(song: Song) {
    val copy = rememberCopy()
    val p = Mai.palette
    Column(Modifier.padding(top = 16.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            TypeMark(song.type)
            Text("BPM ${song.bpm}", fontSize = 13.sp, color = p.sub)
            Text(song.version, fontSize = 13.sp, color = p.sub)
            Text(song.genre.label, fontSize = 13.sp, color = p.sub)
            Text("ID ${song.id}", fontSize = 13.sp, color = p.sub, modifier = Modifier.copyOnLongPress(song.id.toString(), copy))
        }
        val utage = listOfNotNull(song.utageKanji?.let { "【$it】" }, "双人谱面".takeIf { song.isBuddy }, song.utageComment).joinToString(" ")
        if (utage.isNotBlank()) {
            Text(utage, fontSize = 14.sp, lineHeight = 21.sp, color = p.ink, modifier = Modifier.padding(top = 12.dp))
        }
    }
}

@Composable
private fun Constant(chart: Chart, stat: ChartStat?) {
    val p = Mai.palette
    Row(
        Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RollingNum(formatDs(chart.ds), 60.sp, Modifier.opticalStart(60.sp))
        Spacer(Modifier.width(24.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Fact("谱师") { FlexText(chart.charter.takeUnless { it.isBlank() || it == "-" } ?: "不明", 15.sp, p.ink) }
            stat?.fitDiff?.let { fit -> Fact("拟合") { Num(formatDecimal(fit, 2), 16.sp) } }
            chart.oldDs?.takeIf { abs(it - chart.ds) > 1e-6 }?.let { old -> Fact("原定数") { Num(formatDs(old), 16.sp) } }
        }
    }
}

@Composable
private fun Fact(label: String, value: @Composable RowScope.() -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 13.sp, color = Mai.palette.sub, modifier = Modifier.width(48.dp))
        value()
    }
}

/** What the chart consists of; a tap explains the word. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Patterns(patterns: List<Pattern>) {
    val toaster = LocalToaster.current
    Row(Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 8.dp)) {
        Text("配置", fontSize = 13.sp, color = Mai.palette.sub, modifier = Modifier.width(48.dp).padding(vertical = 5.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            patterns.forEach { pattern ->
                Text(
                    pattern.name,
                    fontSize = 14.sp,
                    color = Mai.palette.ink,
                    modifier = Modifier.clickableNoRipple { if (pattern.about.isNotEmpty()) toaster.show("${pattern.name}：${pattern.about}") }.padding(vertical = 4.dp),
                )
            }
        }
    }
}

private val MarkHeight = 36.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OwnRecord(chart: Chart, record: Record?) {
    val p = Mai.palette
    Section("我的成绩") {
        if (record == null) {
            Text("未游玩", fontSize = 15.sp, color = p.sub)
            return@Section
        }
        // The marks move below the number where large text leaves no room beside it.
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Achievement(record.achievements, 34.sp, Modifier.opticalStart(34.sp))
            RecordMarks(record, MarkHeight)
        }
        Spacer(Modifier.height(6.dp))
        val maxDxScore = chart.notes.total * 3
        FlowRow(horizontalArrangement = Arrangement.spacedBy(20.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            if (!record.isUtage) Text("Rating ${record.rating}", fontSize = 14.sp, color = p.sub)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("DX 分数 ${record.dxScore} / $maxDxScore", fontSize = 14.sp, color = p.sub)
                DxStars(record.dxStars(maxDxScore), 16.dp)
            }
        }
    }
}

@Composable
private fun NoteCounts(song: Song, chart: Chart) {
    val n = chart.notes
    val parts = buildList {
        add("TAP" to n.tap)
        add("HOLD" to n.hold)
        add("SLIDE" to n.slide)
        if (song.type == ChartType.DX) add("TOUCH" to n.touch)
        add("BREAK" to n.brk)
    }
    val max = parts.maxOf { it.second }.coerceAtLeast(1)
    val tone = Mai.tone(chart.difficulty)
    Section("物量", trailing = "${n.total}") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            parts.forEach { (label, count) ->
                Column(Modifier.weight(1f)) {
                    RollingNum("$count", 20.sp)
                    Text(label, fontSize = 11.sp, color = Mai.palette.sub, modifier = Modifier.padding(top = 2.dp, bottom = 7.dp))
                    Gauge(count / max.toFloat(), tone.block, track = emptyBar())
                }
            }
        }
    }
}

/** Achievement thresholds with the chart's rating at each, and what reaching it adds to the player's total. */
@Composable
private fun RatingTable(song: Song, chart: Chart, best: Best50?, color: Color) {
    val p = Mai.palette
    Section("达成率与 Rating") {
        listOf(Rank.SSSP, Rank.SSS, Rank.SSP, Rank.SS, Rank.SP, Rank.S).forEach { rank ->
            val rating = Rating.single(chart.ds, rank.minAchievement)
            val gain = best?.gain(song.id, chart.index, song.isNew, rating) ?: 0
            Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
                Num(rank.label, 16.sp, Modifier.width(64.dp))
                Num(formatDecimal(rank.minAchievement, 1) + " %", 15.sp, Modifier.weight(1f), color = p.sub)
                if (gain > 0) Text("总分 +$gain", fontSize = 13.sp, color = color, modifier = Modifier.padding(end = 16.dp))
                RollingNum("$rating", 18.sp)
            }
        }
    }
}

@Composable
private fun Statistics(chart: Chart, stat: ChartStat, record: Record?) {
    val p = Mai.palette
    Section("水鱼统计") {
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
            Figure("游玩人数", stat.cnt?.toInt()?.toString() ?: "-")
            Figure("平均达成率", stat.avg?.let { formatDecimal(it, 2) + " %" } ?: "-")
            Figure("全连率", stat.fullComboRate?.let { formatDecimal(it * 100, 1) + " %" } ?: "-")
        }
        val dist = stat.dist
        if (dist != null && dist.size >= Rank.entries.size) {
            Spacer(Modifier.height(20.dp))
            RankHistogram(dist, record?.rank, Mai.tone(chart.difficulty).block)
        }
        val share = record?.let { stat.shareBelow(it.achievements) }
        if (share != null) Text("你高于 ${formatDecimal(share * 100, 0)}% 的玩家", fontSize = 13.sp, color = p.sub, modifier = Modifier.padding(top = 10.dp))
    }
}

/** Share of players per rank from A to SSS+ ([dist] runs D … SSS+). The player's own rank is colored. */
@Composable
private fun RankHistogram(dist: List<Double>, own: Rank?, highlight: Color) {
    val ranks = Rank.entries.filter { it <= Rank.A }.reversed()
    val shares = ranks.map { dist[Rank.entries.size - 1 - it.ordinal] / dist.sum().coerceAtLeast(1.0) }
    val max = shares.max().coerceAtLeast(0.01)
    val p = Mai.palette
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
        ranks.forEachIndexed { i, rank ->
            val height by animateFloatAsState((shares[i] / max).toFloat(), spring(stiffness = Spring.StiffnessLow), label = "share")
            val mine = rank == own
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Num(formatDecimal(shares[i] * 100, 0), 12.sp, color = if (mine) p.ink else p.sub)
                Box(
                    Modifier
                        .padding(top = 3.dp, bottom = 5.dp)
                        .fillMaxWidth()
                        .height((64 * height).dp.coerceAtLeast(2.dp))
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (mine) highlight else emptyBar()),
                )
                Text(rank.label, fontSize = 10.sp, color = if (mine) p.ink else p.sub, maxLines = 1, softWrap = false, textAlign = TextAlign.Center)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Aliases(aliases: List<String>) {
    val copy = rememberCopy()
    Section("别名") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            aliases.forEach { alias ->
                Text(
                    alias,
                    fontSize = 15.sp,
                    color = Mai.palette.ink,
                    modifier = Modifier.clickableNoRipple { copy(alias) }.padding(vertical = 6.dp),
                )
            }
        }
    }
}
