package com.kevinxu.remaidata.ui.detail

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Chart
import com.kevinxu.remaidata.data.model.ChartStat
import com.kevinxu.remaidata.data.model.GameVersion
import com.kevinxu.remaidata.data.model.Rank
import com.kevinxu.remaidata.data.model.Rating
import com.kevinxu.remaidata.data.model.Record
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.platform.plainTextClipEntry
import com.kevinxu.remaidata.ui.components.BackButton
import com.kevinxu.remaidata.ui.components.ComboIcon
import com.kevinxu.remaidata.ui.components.EmptyState
import com.kevinxu.remaidata.ui.components.InfoChip
import com.kevinxu.remaidata.ui.components.LocalToaster
import com.kevinxu.remaidata.ui.components.RankIcon
import com.kevinxu.remaidata.ui.components.SongCover
import com.kevinxu.remaidata.ui.components.TypeIcon
import com.kevinxu.remaidata.ui.components.VersionLogo
import com.kevinxu.remaidata.ui.components.clickableNoRipple
import com.kevinxu.remaidata.ui.components.enterAnimation
import com.kevinxu.remaidata.ui.components.formatAchievement
import com.kevinxu.remaidata.ui.components.formatDecimal
import com.kevinxu.remaidata.ui.components.formatDs
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.theme.MaiColors
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Favorites
import top.yukonga.miuix.kmp.icon.extended.FavoritesFill
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
fun SongDetailScreen(songId: Int) {
    val graph = LocalAppGraph.current
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val statsMap by graph.songs.chartStats.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val song = library?.byId?.get(songId)

    if (song == null) {
        Scaffold(topBar = { SmallTopAppBar(title = "乐曲", navigationIcon = { BackButton() }) }) {
            EmptyState("找不到这首乐曲", "可能已从数据中移除", Modifier.fillMaxWidth().padding(it))
        }
        return
    }

    val listState = rememberLazyListState()
    val collapsed by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 420 } }
    val barColor by animateColorAsState(
        if (collapsed) MiuixTheme.colorScheme.surface else Color.Transparent,
        tween(220),
        label = "barColor",
    )
    val isFavorite = songId in settings.favorites

    var selected by rememberSaveable(songId) {
        mutableIntStateOf(song.charts.indexOfLast { it.difficulty.ordinal <= 3 }.coerceAtLeast(0))
    }
    val chart = song.charts.getOrNull(selected) ?: song.charts.first()
    val stats = statsMap[songId]
    val record = player?.record(songId, chart.index)
    val loggedIn = player != null

    Scaffold(
        topBar = {
            SmallTopAppBar(
                title = if (collapsed) song.title else "",
                color = barColor,
                navigationIcon = { BackButton() },
                actions = {
                    IconButton(
                        modifier = Modifier.padding(end = 16.dp),
                        onClick = { graph.settings.toggleFavorite(songId) },
                    ) {
                        FavoriteIcon(isFavorite)
                    }
                },
            )
        },
    ) { _ ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxHeight().overScrollVertical(),
            contentPadding = PaddingValues(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp),
        ) {
            item(key = "hero") { Hero(song, scrollOffset = { if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset else 10_000 }) }
            if (song.isUtage && (song.utageComment != null || song.utageKanji != null)) {
                item(key = "utage") { UtageCard(song) }
            }
            item(key = "selector") {
                DifficultySelector(
                    charts = song.charts,
                    selected = selected,
                    onSelect = { selected = it },
                )
            }
            item(key = "chart") {
                AnimatedContent(
                    targetState = selected,
                    transitionSpec = {
                        val forward = targetState > initialState
                        (slideInHorizontally(spring(dampingRatio = 0.9f, stiffness = 420f)) { w -> if (forward) w / 3 else -w / 3 } + fadeIn(tween(220)))
                            .togetherWith(slideOutHorizontally(tween(200)) { w -> if (forward) -w / 4 else w / 4 } + fadeOut(tween(160)))
                    },
                    label = "chart",
                ) { index ->
                    val c = song.charts.getOrNull(index) ?: chart
                    ChartContent(
                        chart = c,
                        stat = stats?.getOrNull(c.index),
                        record = if (index == selected) record else player?.record(songId, c.index),
                        loggedIn = loggedIn,
                        maxNotes = library?.maxNotes ?: c.notes.total,
                    )
                }
            }
            // Last, because popular songs have dozens of aliases that would push the chart info off screen.
            if (song.aliases.isNotEmpty()) {
                item(key = "aliases") { AliasCard(song.aliases) }
            }
        }
    }
}

@Composable
private fun FavoriteIcon(isFavorite: Boolean) {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(isFavorite) {
        if (isFavorite) {
            scale.snapTo(0.6f)
            scale.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 500f))
        }
    }
    Icon(
        imageVector = if (isFavorite) MiuixIcons.FavoritesFill else MiuixIcons.Favorites,
        contentDescription = if (isFavorite) "取消收藏" else "收藏",
        tint = if (isFavorite) MaiColors.Negative else MiuixTheme.colorScheme.onBackground,
        modifier = Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Hero(song: Song, scrollOffset: () -> Int) {
    val navigator = LocalNavigator.current
    val clipboard = LocalClipboard.current
    val toaster = LocalToaster.current
    val scope = rememberCoroutineScope()
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    fun copy(text: String) {
        scope.launch { clipboard.setClipEntry(plainTextClipEntry(text)) }
        toaster.show("已复制：$text")
    }

    Box(Modifier.fillMaxWidth()) {
        // Blurred jacket backdrop with parallax.
        Box(Modifier.matchParentSize().clipToBounds()) {
            SongCover(
                song = song,
                cornerRadius = 0.dp,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationY = scrollOffset() * 0.45f
                        alpha = 0.55f
                    }
                    .blur(48.dp),
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        0f to MiuixTheme.colorScheme.surface.copy(alpha = 0.15f),
                        1f to MiuixTheme.colorScheme.surface,
                    ),
                ),
            )
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(top = topInset + 56.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SongCover(
                song = song,
                large = true,
                cornerRadius = 24.dp,
                modifier = Modifier
                    .size(196.dp)
                    .graphicsLayer {
                        val p = (scrollOffset() / 600f).coerceIn(0f, 1f)
                        scaleX = 1f - p * 0.12f
                        scaleY = 1f - p * 0.12f
                        alpha = 1f - p * 0.6f
                    }
                    .clickableNoRipple { navigator.push(Route.CoverViewer(song.id)) },
            )
            Spacer(Modifier.height(18.dp))
            Text(
                text = song.title,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 28.dp)
                    .combinedClickable(onClick = {}, onLongClick = { copy(song.title) }),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = song.artist,
                fontSize = 14.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 28.dp)
                    .combinedClickable(onClick = {}, onLongClick = { copy(song.artist) }),
            )
            Spacer(Modifier.height(14.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TypeIcon(song.type, Modifier.height(18.dp))
                InfoChip(song.genre.label, color = MaiColors.genre(song.genre), container = MaiColors.genre(song.genre).copy(alpha = 0.14f))
                InfoChip("BPM ${song.bpm}")
                InfoChip(
                    "ID ${song.id}",
                    modifier = Modifier.combinedClickable(onClick = {}, onLongClick = { copy(song.id.toString()) }),
                )
            }
            GameVersion.of(song.version)?.let { version ->
                Spacer(Modifier.height(10.dp))
                VersionLogo(version, Modifier.height(44.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AliasCard(aliases: List<String>) {
    val clipboard = LocalClipboard.current
    val toaster = LocalToaster.current
    val scope = rememberCoroutineScope()
    SmallTitle("别名")
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
        com.kevinxu.remaidata.ui.components.ChipFlow(Modifier.padding(14.dp)) {
            aliases.forEach { alias ->
                InfoChip(
                    alias,
                    modifier = Modifier.combinedClickable(onClick = {}, onLongClick = {
                        scope.launch { clipboard.setClipEntry(plainTextClipEntry(alias)) }
                        toaster.show("已复制：$alias")
                    }),
                )
            }
        }
    }
}

@Composable
private fun UtageCard(song: Song) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text = "宴会场 · ${song.utageKanji.orEmpty()}" + if (song.isBuddy) " · 双人" else "",
                fontWeight = FontWeight.SemiBold,
                color = MaiColors.genre(song.genre),
            )
            song.utageComment?.let {
                Spacer(Modifier.height(6.dp))
                Text(it, fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            }
        }
    }
}

/** Segmented difficulty switcher; the colored pill slides between options. */
@Composable
private fun DifficultySelector(charts: List<Chart>, selected: Int, onSelect: (Int) -> Unit) {
    BoxWithConstraints(
        Modifier
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .padding(4.dp),
    ) {
        val count = charts.size.coerceAtLeast(1)
        val itemWidth = maxWidth / count
        val offset by animateDpAsState(
            itemWidth * selected,
            spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
            label = "pill",
        )
        val pillColor by animateColorAsState(
            MaiColors.difficulty(charts.getOrNull(selected)?.difficulty ?: charts.first().difficulty),
            tween(260),
            label = "pillColor",
        )
        Box(
            Modifier
                .offset(x = offset)
                .width(itemWidth)
                .height(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(pillColor),
        )
        Row(Modifier.fillMaxWidth()) {
            charts.forEachIndexed { index, chart ->
                val active = index == selected
                val textColor by animateColorAsState(
                    if (active) Color.White else MiuixTheme.colorScheme.onSurfaceSecondary,
                    tween(200),
                    label = "segText",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clickableNoRipple { onSelect(index) }
                        .semantics { this.selected = active },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(chart.level, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = textColor, maxLines = 1)
                    Text(chart.difficulty.short, fontSize = 11.sp, color = textColor.copy(alpha = 0.85f), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ChartContent(chart: Chart, stat: ChartStat?, record: Record?, loggedIn: Boolean, maxNotes: Int) {
    Column {
        ConstantCard(chart, stat)
        if (loggedIn) RecordCard(chart, record)
        NotesCard(chart, maxNotes)
        if (stat?.cnt != null) StatsCard(stat)
        if (!chart.isUtage) RatingTableCard(chart)
    }
}

@Composable
private fun ConstantCard(chart: Chart, stat: ChartStat?) {
    val color = MaiColors.difficulty(chart.difficulty)
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).enterAnimation(0)) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("定数", fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(formatDs(chart.ds), fontSize = 40.sp, fontWeight = FontWeight.Bold, color = color)
                    val old = chart.oldDs
                    if (old != null && kotlin.math.abs(old - chart.ds) > 1e-6) {
                        val up = chart.ds > old
                        Text(
                            text = "  ${if (up) "▲" else "▼"} ${formatDs(old)}",
                            fontSize = 14.sp,
                            color = if (up) MaiColors.Negative else MaiColors.Positive,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                }
                Text(
                    text = "谱师  ${chart.charter.ifBlank { "-" }}",
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            stat?.fitDiff?.let { fit ->
                Column(horizontalAlignment = Alignment.End) {
                    Text("拟合定数", fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    Text(formatDecimal(fit, 2), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
                    val delta = fit - chart.ds
                    Text(
                        text = (if (delta >= 0) "+" else "") + formatDecimal(delta, 2),
                        fontSize = 12.sp,
                        color = if (delta >= 0) MaiColors.Negative else MaiColors.Positive,
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordCard(chart: Chart, record: Record?) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).enterAnimation(1)) {
        if (record == null) {
            Text(
                "还没有这张谱面的成绩",
                modifier = Modifier.padding(18.dp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
            return@Card
        }
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("我的成绩", fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                Text(formatAchievement(record.achievements), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                Text(
                    if (record.isUtage) "DX 分数 ${record.dxScore}" else "DX 分数 ${record.dxScore} · 单曲 Rating ${record.rating}",
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RankIcon(record.rank, height = 28.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    ComboIcon(record.fc)
                    ComboIcon(record.fs)
                }
            }
        }
    }
}

@Composable
private fun NotesCard(chart: Chart, maxNotes: Int) {
    val n = chart.notes
    val rows = listOf("TAP" to n.tap, "HOLD" to n.hold, "SLIDE" to n.slide, "TOUCH" to n.touch, "BREAK" to n.brk)
    val maxPart = rows.maxOf { it.second }.coerceAtLeast(1)
    val color = MaiColors.difficulty(chart.difficulty)
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).enterAnimation(2)) {
        Column(Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("物量", fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.weight(1f))
                Text("${n.total}", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                Text(" / 最高 $maxNotes", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.padding(bottom = 3.dp))
            }
            Spacer(Modifier.height(12.dp))
            rows.forEachIndexed { i, (label, value) ->
                NoteBar(label, value, value / maxPart.toFloat(), color, delayIndex = i)
            }
        }
    }
}

@Composable
private fun NoteBar(label: String, value: Int, fraction: Float, color: Color, delayIndex: Int) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(fraction) {
        kotlinx.coroutines.delay(60L * delayIndex)
        progress.animateTo(fraction, tween(700, easing = FastOutSlowInEasing))
    }
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.width(52.dp))
        Box(
            Modifier
                .weight(1f)
                .height(10.dp)
                .clip(RoundedCornerShape(50))
                .background(MiuixTheme.colorScheme.surfaceContainerHigh),
        ) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.6f), color))),
            )
        }
        Text("$value", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MiuixTheme.colorScheme.onSurface, textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
    }
}

@Composable
private fun StatsCard(stat: ChartStat) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).enterAnimation(3)) {
        Column(Modifier.padding(18.dp)) {
            Text("水鱼统计", fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth()) {
                StatCell("游玩人数", stat.cnt?.toInt()?.toString() ?: "-", Modifier.weight(1f))
                StatCell("平均达成", stat.avg?.let { formatDecimal(it, 2) + "%" } ?: "-", Modifier.weight(1f))
                StatCell("全连率", stat.fullComboRate?.let { formatDecimal(it * 100, 1) + "%" } ?: "-", Modifier.weight(1f))
            }
            val dist = stat.dist
            if (dist != null && dist.size >= 14) {
                Spacer(Modifier.height(16.dp))
                RankDistribution(dist)
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
        Text(label, fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
    }
}

/** Histogram of the top ranks (A … SSS+) from the Diving-Fish distribution (ordered D … SSS+). */
@Composable
private fun RankDistribution(dist: List<Double>) {
    val labels = listOf("A", "AA", "AAA", "S", "S+", "SS", "SS+", "SSS", "SSS+")
    val values = dist.takeLast(labels.size)
    val total = dist.sum().coerceAtLeast(1.0)
    val max = values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
    val primary = MiuixTheme.colorScheme.primary
    Row(Modifier.fillMaxWidth().height(110.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        values.forEachIndexed { i, v ->
            val h = remember { Animatable(0f) }
            LaunchedEffect(v) {
                kotlinx.coroutines.delay(40L * i)
                h.animateTo((v / max).toFloat(), spring(dampingRatio = 0.7f, stiffness = 220f))
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(formatDecimal(v / total * 100, 0) + "%", fontSize = 9.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, maxLines = 1)
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height((72 * h.value.coerceIn(0f, 1.2f)).dp.coerceAtLeast(2.dp))
                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                        .background(primary.copy(alpha = 0.35f + 0.65f * i / labels.size)),
                )
                Text(labels[i], fontSize = 9.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, maxLines = 1)
            }
        }
    }
}

@Composable
private fun RatingTableCard(chart: Chart) {
    val thresholds = listOf(Rank.SSSP, Rank.SSS, Rank.SSP, Rank.SS, Rank.SP, Rank.S)
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).enterAnimation(4)) {
        Column(Modifier.padding(18.dp)) {
            Text("达成率 → 单曲 Rating", fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            Spacer(Modifier.height(8.dp))
            thresholds.forEach { rank ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    RankIcon(rank, height = 20.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(formatAchievement(rank.minAchievement), fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurfaceSecondary, modifier = Modifier.weight(1f))
                    Text(
                        Rating.single(chart.ds, rank.minAchievement).toString(),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
