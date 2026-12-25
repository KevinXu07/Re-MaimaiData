package com.kevinxu.remaidata.ui.scores

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Suggestion
import com.kevinxu.remaidata.data.model.Suggestions
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.theme.Mai
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.utils.overScrollVertical

/** Longer lists than this are no longer a suggestion. */
private const val LIST_SIZE = 30

/** How many charts the promised total takes; about one visit to the arcade. */
internal const val GOAL_SIZE = 5

/** Charts of one tab, and the total after reaching the first [GOAL_SIZE] of them. */
@Immutable
internal data class Plan(val charts: List<Suggestion>, val totalAfter: Int)

@Immutable
internal data class Plans(val total: Int, val played: Plan, val unplayed: Plan)

/** Null until worked out, which takes too long for the main thread. */
@Composable
internal fun rememberPlans(): Plans? {
    val graph = LocalAppGraph.current
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val stats by graph.songs.chartStats.collectAsStateWithLifecycle()
    // Without the statistics the pick is another one, which would only be seen to change right away.
    val statsLoaded by graph.songs.statsLoaded.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()
    val best = rememberBest50()
    return produceState<Plans?>(null, library, stats, statsLoaded, best) {
        if (!statsLoaded) return@produceState
        val songs = library ?: return@produceState
        val records = player?.data?.records ?: return@produceState
        val current = best ?: return@produceState
        value = withContext(Dispatchers.Default) {
            fun plan(charts: List<Suggestion>) = Plan(
                charts.take(LIST_SIZE),
                Suggestions.totalAfter(charts.take(GOAL_SIZE), records) { songs.byId[it]?.isNew },
            )
            val (played, unplayed) = Suggestions.from(songs.songs, records, stats, current).partition { it.record != null }
            Plans(current.total, plan(played), plan(unplayed))
        }
    }.value
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SuggestionsScreen() {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val player by graph.player.player.collectAsStateWithLifecycle()
    val plans = rememberPlans()
    var showUnplayed by rememberSaveable { mutableStateOf(false) }
    val data = player?.data

    SubPageFrame("推分建议") {
        LazyVerticalGrid(
            columns = GridCells.Fixed(rowColumns()),
            modifier = Modifier.fillMaxWidth().weight(1f).overScrollVertical(),
            contentPadding = pagePadding(bottom = subPageBottom()),
        ) {
            fun line(key: String, content: @Composable () -> Unit) = item(key, span = { GridItemSpan(maxLineSpan) }) { content() }

            if (data == null) {
                line("empty") { EmptyNote("还没有成绩", message = "先在成绩页同步一次。") }
                return@LazyVerticalGrid
            }
            if (plans == null) return@LazyVerticalGrid
            val plan = if (showUnplayed) plans.unplayed else plans.played
            line("goal") { Goal(plans.total, plan) }
            stickyHeader(key = "tabs") {
                Row(
                    Modifier.fillMaxWidth().background(Mai.palette.page).padding(horizontal = PageMargin).padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    TotalTab("打过的", plans.played.charts.size, !showUnplayed) { showUnplayed = false }
                    TotalTab("没打过的", plans.unplayed.charts.size, showUnplayed) { showUnplayed = true }
                }
            }
            if (plan.charts.isEmpty()) {
                line("none") {
                    EmptyNote("暂时没有合适的谱面", message = if (showUnplayed) "没打过的谱面里，按你现在的水平还没有能涨分的。" else "打过的谱面里，没有离下一档够近又能涨分的。")
                }
                return@LazyVerticalGrid
            }
            line("basis") {
                Text(
                    "参考你在相近难度的成绩，把握大、涨分多的在前",
                    fontSize = 13.sp,
                    color = Mai.palette.sub,
                    modifier = Modifier.padding(horizontal = PageMargin).padding(top = 14.dp, bottom = 6.dp),
                )
            }
            items(plan.charts, key = { "${it.song.id}-${it.chart.index}" }, contentType = { "chart" }) { suggestion ->
                SuggestionRow(suggestion, Modifier.animateItem()) {
                    navigator.push(Route.SongDetail(suggestion.song.id, suggestion.chart.index))
                }
            }
        }
    }
}

/** What the first few charts of the list are worth together. */
@Composable
private fun Goal(total: Int, plan: Plan) {
    val p = Mai.palette
    val count = plan.charts.size.coerceAtMost(GOAL_SIZE)
    Column(Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 8.dp, bottom = 10.dp)) {
        Text(if (count == 0) "当前总分" else "打成前 $count 首，总分", fontSize = 15.sp, color = p.sub)
        Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Num("$total", 30.sp, Modifier.opticalStart(30.sp), color = if (count == 0) p.ink else p.sub)
            if (count > 0) {
                Text("→", fontSize = 20.sp, color = p.sub, modifier = Modifier.padding(horizontal = 12.dp))
                RollingNum("${plan.totalAfter}", 30.sp)
            }
        }
    }
}

@Composable
private fun SuggestionRow(suggestion: Suggestion, modifier: Modifier, onClick: () -> Unit) {
    val p = Mai.palette
    val target = suggestion.target
    val record = suggestion.record
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = PageMargin, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SongCover(suggestion.song, Modifier.size(52.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row { FlexText(suggestion.song.title, 15.sp, p.ink, FontWeight.SemiBold) }
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                DifficultyTag(formatDs(suggestion.chart.ds), suggestion.chart.difficulty)
                if (record != null) Achievement(record.achievements, 15.sp) else Text("没打过", fontSize = 14.sp, color = p.sub)
                Text("→", fontSize = 13.sp, color = p.sub)
                Num(target.label, 15.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Num("+${suggestion.gain}", 22.sp)
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (record == null) "预计 " else "差 ", fontSize = 11.sp, color = p.sub)
                Num(
                    if (record == null) formatDecimal(suggestion.expected, 1) + " %" else formatDecimal(target.minAchievement - record.achievements, 4),
                    12.sp,
                    color = p.sub,
                )
            }
        }
    }
}
