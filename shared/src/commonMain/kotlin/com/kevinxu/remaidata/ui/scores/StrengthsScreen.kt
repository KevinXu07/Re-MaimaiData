package com.kevinxu.remaidata.ui.scores

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Analysis
import com.kevinxu.remaidata.data.model.LevelForm
import com.kevinxu.remaidata.data.model.PatternForm
import com.kevinxu.remaidata.data.model.Standing
import com.kevinxu.remaidata.data.model.Strengths
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.theme.Mai
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.utils.overScrollVertical
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/** How many patterns are shown from either end before asking for all. */
private const val ENDS = 3

@Composable
fun StrengthsScreen() {
    val navigator = LocalNavigator.current
    val analysis by LocalAppGraph.current.analysis.collectAsStateWithLifecycle()
    val wide = isWide()
    StandingList("弱点分析") { line ->
        val strengths = when (val result = analysis) {
            null -> return@StandingList
            Analysis.NoScores -> return@StandingList line("empty") { EmptyNote("还没有成绩", message = "在主页下拉同步一次。") }
            Analysis.NoStatistics -> return@StandingList line("empty") {
                EmptyNote("还没有谱面统计", message = "要和其他玩家比较，得先有水鱼的谱面统计。可以在设置里下载。")
            }
            Analysis.TooFew -> return@StandingList line("empty") {
                EmptyNote("成绩还不够多", message = "多打一些常玩难度的谱面，再来看看。")
            }
            is Analysis.Done -> result.strengths
        }
        val patterns = @Composable {
            if (strengths.patterns.isNotEmpty()) PatternBars(strengths, top = if (wide) 8.dp else 28.dp) { navigator.push(Route.Pattern(it.pattern.id)) }
        }
        if (wide) {
            line("summary") {
                Row {
                    Column(Modifier.weight(1f)) {
                        Usual(strengths)
                        Levels(strengths.levels)
                    }
                    Column(Modifier.weight(1f)) { patterns() }
                }
            }
        } else {
            line("usual") { Usual(strengths) }
            line("levels") { Levels(strengths.levels) }
            line("patterns") { patterns() }
        }
        line("title") { SectionTitle("没打出水平的谱面", trailing = "${strengths.short.size}") }
        standings(strengths.short, line) { "每张谱都打到了平时的水平。" }
    }
}

/** One pattern: what it is, how the player does at it, and where they could do better. */
@Composable
fun PatternScreen(id: Int) {
    val graph = LocalAppGraph.current
    val all by graph.songs.patterns.collectAsStateWithLifecycle()
    val analysis by graph.analysis.collectAsStateWithLifecycle()
    val strengths = (analysis as? Analysis.Done)?.strengths
    val pattern = all?.patterns?.firstOrNull { it.id == id }
    StandingList(pattern?.name.orEmpty()) { line ->
        if (pattern == null || strengths == null) return@StandingList
        val form = strengths.patterns.firstOrNull { it.pattern.id == id }
        line("about") {
            Column(Modifier.padding(horizontal = PageMargin).padding(top = 8.dp)) {
                if (pattern.about.isNotEmpty()) Text(pattern.about, fontSize = 15.sp, lineHeight = 22.sp, color = Mai.palette.ink)
                if (form != null) {
                    Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                        Figure("超过的玩家", percent(form.share))
                        Figure("你的平时", percent(strengths.usual))
                        Figure("打过的谱面", "${form.charts}")
                    }
                }
            }
        }
        val short = strengths.short.filter { id in it.patterns.orEmpty() }
        line("title") { SectionTitle("没打出水平的谱面", trailing = "${short.size}") }
        standings(short, line) { "这种配置的谱面，都打到了平时的水平。" }
    }
}

private typealias Line = (key: String, content: @Composable () -> Unit) -> Unit

/** Page of [StandingRow]s, in as many columns as fit, with full-width lines in between. */
@Composable
private fun StandingList(title: String, content: LazyGridScope.(line: Line) -> Unit) {
    SubPageFrame(title) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(rowColumns()),
            modifier = Modifier.fillMaxWidth().weight(1f).overScrollVertical(),
            contentPadding = pagePadding(bottom = subPageBottom()),
        ) {
            content { key, line -> item(key, span = { GridItemSpan(maxLineSpan) }) { line() } }
        }
    }
}

private fun LazyGridScope.standings(short: List<Standing>, line: Line, none: () -> String) {
    line("basis") {
        Text(
            if (short.isEmpty()) none() else "右边是你超过的玩家。箭头后面，是平时的水平对应的达成率",
            fontSize = 13.sp,
            color = Mai.palette.sub,
            modifier = Modifier.padding(horizontal = PageMargin).padding(bottom = 6.dp),
        )
    }
    items(short, key = { "${it.song.id}-${it.chart.index}" }, contentType = { "chart" }) { standing ->
        val navigator = LocalNavigator.current
        StandingRow(standing) { navigator.push(Route.SongDetail(standing.song.id, standing.chart.index)) }
    }
}

@Composable
private fun Usual(strengths: Strengths) {
    val p = Mai.palette
    Column(Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 8.dp)) {
        Text("同样的定数，你平时超过", fontSize = 15.sp, color = p.sub)
        Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            CountingNum((strengths.usual * 100).roundToInt(), 44.sp, Modifier.opticalStart(44.sp))
            Num(" %", 26.sp, Modifier.padding(top = 10.dp))
            Text("的水鱼玩家", fontSize = 15.sp, color = p.sub, modifier = Modifier.padding(start = 10.dp, top = 12.dp))
        }
        Text(verdict(strengths), fontSize = 15.sp, lineHeight = 22.sp, color = p.ink, modifier = Modifier.padding(top = 8.dp))
    }
}

/** What stands out, in a sentence. */
internal fun verdict(strengths: Strengths): String {
    val (strong, weak) = strengths.patterns.filter { it.isClear }.partition { it.share > strengths.usual }
    fun names(forms: List<PatternForm>) = forms.joinToString("、") { it.pattern.name }
    return when {
        strengths.patterns.isEmpty() -> "标了配置的成绩还太少，看不出你擅长什么。"
        strong.isEmpty() && weak.isEmpty() -> "各种配置都差不多，没有明显的强弱。"
        weak.isEmpty() -> "${names(strong.reversed())}比平时好一些，没有明显的弱项。"
        strong.isEmpty() -> "${names(weak)}比平时弱一些。"
        else -> "${names(weak)}比平时弱一些，${names(strong.reversed())}好一些。"
    }
}

/** Share of players beaten at each level. */
@Composable
private fun Levels(levels: List<LevelForm>) {
    if (levels.size < 2) return
    val p = Mai.palette
    val grown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grown.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
    Column {
        SectionTitle("各等级")
        Row(Modifier.fillMaxWidth().padding(horizontal = PageMargin), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            levels.forEach { level ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Num(percent(level.share), 14.sp)
                    // The whole height stands for all players.
                    Box(
                        Modifier.padding(top = 6.dp, bottom = 6.dp).fillMaxWidth().height(64.dp).clip(RoundedCornerShape(4.dp)).background(p.fill),
                        contentAlignment = Alignment.BottomCenter,
                    ) {
                        Box(Modifier.fillMaxWidth().fillMaxHeight(level.share.toFloat() * grown.value).background(p.faint))
                    }
                    Num(level.level, 13.sp, color = p.sub)
                }
            }
        }
    }
}

/** Patterns as bars that point away from the usual share, to the left where the player does worse. */
@Composable
private fun PatternBars(strengths: Strengths, top: Dp, onClick: (PatternForm) -> Unit) {
    val all = strengths.patterns
    var expanded by rememberSaveable { mutableStateOf(all.size <= ENDS * 2 + 1) }
    val shown = if (expanded) all else all.take(ENDS) + all.takeLast(ENDS)
    // A scale that never gets finer than this keeps small differences looking small.
    val reach = all.maxOf { abs(it.share - strengths.usual) }.coerceAtLeast(0.08)
    Column(Modifier.animateContentSize(tween(260, easing = FastOutSlowInEasing))) {
        SectionTitle("各种配置", top = top)
        Text(
            "中线是你平时的 ${percent(strengths.usual)}，淡色的差别不算明显",
            fontSize = 13.sp,
            color = Mai.palette.sub,
            modifier = Modifier.padding(horizontal = PageMargin).padding(bottom = 6.dp),
        )
        shown.forEach { form ->
            key(form.pattern.id) { PatternBar(form, ((form.share - strengths.usual) / reach).toFloat()) { onClick(form) } }
        }
        if (!expanded) TextAction("看全部 ${all.size} 种", { expanded = true }, Modifier.padding(horizontal = PageMargin), Mai.palette.sub)
    }
}

/** [lean] is where the bar ends, from -1 on the left to 1 on the right. */
@Composable
private fun PatternBar(form: PatternForm, lean: Float, onClick: () -> Unit) {
    val p = Mai.palette
    val grown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grown.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).height(38.dp).padding(horizontal = PageMargin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(form.pattern.name, fontSize = 15.sp, color = p.ink, maxLines = 1, modifier = Modifier.width(64.dp))
        Canvas(Modifier.weight(1f).height(8.dp)) {
            val middle = size.width / 2
            val length = middle * abs(lean) * grown.value
            drawRoundRect(p.fill, cornerRadius = CornerRadius(size.height / 2))
            drawRoundRect(
                if (form.isClear) p.ink else p.faint,
                Offset(if (lean < 0) middle - length else middle, 0f),
                Size(length, size.height),
                CornerRadius(2.dp.toPx()),
            )
            val mark = 2.dp.toPx()
            drawRect(p.sub, Offset(middle - mark / 2, -3.dp.toPx()), Size(mark, size.height + 6.dp.toPx()))
        }
        Box(Modifier.width(54.dp), contentAlignment = Alignment.CenterEnd) {
            Num(percent(form.share), 16.sp, color = if (form.isClear) p.ink else p.sub)
        }
        Spacer(Modifier.width(8.dp))
        Chevron()
    }
}

@Composable
private fun StandingRow(standing: Standing, onClick: () -> Unit) {
    val p = Mai.palette
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = PageMargin, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SongCover(standing.song, Modifier.size(52.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row { FlexText(standing.song.title, 15.sp, p.ink, FontWeight.SemiBold) }
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                DifficultyTag(formatDs(standing.chart.ds), standing.chart.difficulty)
                Num(formatDecimal(standing.record.achievements, 2), 15.sp)
                Text("→", fontSize = 13.sp, color = p.sub)
                // Rounded down, so that it does not name a rank that is out of reach.
                Num(formatDecimal(floor(standing.reachable * 10) / 10, 1) + " %", 15.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Num(percent(standing.share), 20.sp)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("平时 ", fontSize = 11.sp, color = p.sub)
                Num(percent(standing.usual), 12.sp, color = p.sub)
            }
        }
    }
}

private fun percent(share: Double): String = formatDecimal(share * 100, 0) + " %"
