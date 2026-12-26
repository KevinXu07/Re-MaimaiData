package com.kevinxu.remaidata.ui.scores

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Analysis
import com.kevinxu.remaidata.data.model.Shortfall
import com.kevinxu.remaidata.data.model.Standing
import com.kevinxu.remaidata.data.model.Strengths
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.home.boardLight
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.theme.Mai
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.utils.overScrollVertical

/*
 * Charts the player has done worse at than they usually do: grouped by how much is missing, as there can be hundreds
 * and the ones that lack a little are the ones to go for.
 */

/** How many jackets a group shows where they scroll. */
private const val SAMPLE = 12

private val JacketSize = 112.dp
private val JacketGap = 12.dp

private val Shortfall.title: String
    get() = when (this) {
        Shortfall.Slight -> "只差一点"
        Shortfall.Moderate -> "再练几次"
        Shortfall.Large -> "差得比较远"
    }

private val Shortfall.range: String
    get() = when (this) {
        Shortfall.Slight -> "不到 0.5%"
        Shortfall.Moderate -> "0.5% 到 2%"
        Shortfall.Large -> "2% 以上"
    }

/** Never none at all, however little it is. */
private val Standing.missingText: String get() = formatDecimal(missing.coerceAtLeast(0.01), 2)

private val Standing.goalText: String get() = formatDecimal(goal, if (missing < 0.1) 2 else 1)

private val Standing.key: String get() = "${song.id}-${chart.index}"

internal typealias Line = (key: String, content: @Composable () -> Unit) -> Unit

/** Page of [ShortRow]s, in as many columns as fit, with full-width lines in between. */
@Composable
internal fun StandingList(title: String, content: LazyGridScope.(line: Line) -> Unit) {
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

/** Everything that lacks as much as [by] says. */
@Composable
fun ShortScreen(by: Shortfall) {
    val analysis by LocalAppGraph.current.analysis.collectAsStateWithLifecycle()
    val color = boardLight().color
    StandingList(by.title) { line ->
        val strengths = (analysis as? Analysis.Done)?.strengths ?: return@StandingList
        val charts = strengths.shortBy[by].orEmpty()
        // The last one may have been made up for while the page was open.
        if (charts.isEmpty()) line("none") { ShortNote("这一组都补上了。") } else shortRows(charts, line, color)
    }
}

@Composable
internal fun ShortNote(text: String) {
    Text(
        text,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = Mai.palette.sub,
        modifier = Modifier.padding(horizontal = PageMargin).padding(bottom = 6.dp),
    )
}

internal fun LazyGridScope.shortRows(charts: List<Standing>, line: Line, color: Color) {
    line("basis") { ShortNote("条形是你现在超过的玩家，竖线是你平时的位置") }
    items(charts, key = { it.key }, contentType = { "chart" }) { ShortRow(it, color) }
}

internal fun LazyGridScope.shortGroups(strengths: Strengths, line: Line) {
    if (strengths.short.isEmpty()) return line("none") { ShortNote("每张谱都打到了平时的水平。") }
    line("basis") { ShortNote("离你平时的水平还差多少达成率") }
    Shortfall.entries.forEach { by ->
        val charts = strengths.shortBy[by] ?: return@forEach
        line("group ${by.name}") { ShortGroup(by, charts) }
    }
}

@Composable
private fun ShortGroup(by: Shortfall, charts: List<Standing>) {
    val p = Mai.palette
    val navigator = LocalNavigator.current
    Column(Modifier.padding(bottom = 14.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { navigator.push(Route.Short(by)) }
                .heightIn(min = 44.dp).padding(horizontal = PageMargin),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(by.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = p.ink)
            Text(by.range, fontSize = 13.sp, color = p.sub, modifier = Modifier.padding(start = 8.dp).weight(1f))
            Num("${charts.size}", 15.sp, Modifier.padding(end = 8.dp), color = p.sub)
            Chevron()
        }
        if (isWide()) {
            // One full row in line with the rest of the page; the others are a tap away.
            val fit = ((pageWidth() - PageMargin * 2 + JacketGap) / (JacketSize * 1.15f + JacketGap)).toInt()
            Row(Modifier.padding(horizontal = PageMargin), horizontalArrangement = Arrangement.spacedBy(JacketGap)) {
                repeat(fit) { index ->
                    val slot = Modifier.weight(1f)
                    charts.getOrNull(index)?.let { ShortJacket(it, slot) } ?: Spacer(slot)
                }
            }
        } else LazyRow(
            contentPadding = PaddingValues(horizontal = PageMargin),
            horizontalArrangement = Arrangement.spacedBy(JacketGap),
        ) {
            items(charts.take(SAMPLE), key = { it.key }) { ShortJacket(it, Modifier.width(JacketSize)) }
        }
    }
}

@Composable
private fun ShortJacket(standing: Standing, modifier: Modifier) {
    val p = Mai.palette
    val navigator = LocalNavigator.current
    Column(modifier.clickableNoRipple { navigator.push(Route.SongDetail(standing.song.id, standing.chart.index)) }) {
        Box {
            SongCover(standing.song, Modifier.fillMaxWidth().aspectRatio(1f), radius = 10.dp)
            DifficultyTag(formatDs(standing.chart.ds), standing.chart.difficulty, Modifier.align(Alignment.BottomStart).padding(6.dp))
        }
        Text(
            standing.song.title,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = p.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 7.dp),
        )
        Row(Modifier.padding(top = 1.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("差 ", fontSize = 12.sp, color = p.sub)
            Num("${standing.missingText} %", 15.sp)
        }
    }
}

/** One chart on the scale of all players: how many the score beats, and how many the player usually does. */
@Composable
private fun ShortRow(standing: Standing, color: Color) {
    val p = Mai.palette
    val navigator = LocalNavigator.current
    Row(
        Modifier.fillMaxWidth()
            .clickable { navigator.push(Route.SongDetail(standing.song.id, standing.chart.index)) }
            .padding(horizontal = PageMargin, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SongCover(standing.song, Modifier.size(60.dp))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    standing.song.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                DifficultyTag(formatDs(standing.chart.ds), standing.chart.difficulty, Modifier.padding(start = 8.dp))
            }
            Canvas(Modifier.padding(top = 7.dp, bottom = 4.dp).fillMaxWidth().height(12.dp)) {
                val bar = 5.dp.toPx()
                val top = (size.height - bar) / 2
                val round = CornerRadius(bar / 2)
                val usual = standing.usual.toFloat() * size.width
                drawRoundRect(p.fill, Offset(0f, top), Size(size.width, bar), round)
                // What is missing.
                drawRoundRect(color.copy(alpha = 0.3f), Offset(0f, top), Size(usual, bar), round)
                drawRoundRect(color, Offset(0f, top), Size((standing.share.toFloat() * size.width).coerceAtLeast(bar), bar), round)
                val mark = 2.5.dp.toPx()
                drawRoundRect(p.ink, Offset(usual - mark / 2, 0f), Size(mark, size.height), CornerRadius(mark / 2))
            }
            Row {
                Text("现在 ${formatDecimal(standing.record.achievements, 2)}%", fontSize = 12.sp, color = p.sub, modifier = Modifier.weight(1f))
                Text("差 ${standing.missingText}% 到 ${standing.goalText}%", fontSize = 12.sp, color = p.ink)
            }
        }
    }
}
