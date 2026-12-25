package com.kevinxu.remaidata.ui.tools

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.LocalPlatformContext
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.GOAL_SIZE
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.scores.rememberBest50
import top.yukonga.miuix.kmp.utils.overScrollVertical
import kotlin.math.roundToInt

/** Height of the pictures in two panes next to each other. */
private val SampleHeight = 66.dp

/** Everything to do with a chart or a score that is not about looking one up. */
@Composable
fun ToolsPage(color: Color, bottomInset: Dp) {
    val navigator = LocalNavigator.current
    val settings by LocalAppGraph.current.settings.settings.collectAsStateWithLifecycle()
    val signedIn = settings.token != null
    val deck = rememberDeck()
    val calculators = @Composable {
        SideBySide(
            first = { Pane({ navigator.push(Route.RatingCalculator) }, it) { PaneHeading("Rating 计算", "单曲得分、目标反推") } },
            second = { Pane({ navigator.push(Route.FinaleConverter) }, it) { PaneHeading("FiNALE 换算", "旧框成绩换达成率") } },
        )
    }
    val pickers = @Composable {
        SideBySide(first = { RandomPick("按条件抽一首", deck, it) }, second = { Picture(it) })
    }
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding().fadingTop().overScrollVertical(),
        contentPadding = pagePadding(BoardWidth, bottomInset + 20.dp),
    ) {
        item(key = "title") { PageTitle("工具") }
        item(key = "tools") {
            val board = Modifier.padding(horizontal = PageMargin).fillMaxWidth()
            when {
                !signedIn -> Column(board, verticalArrangement = Arrangement.spacedBy(PaneGap)) {
                    RandomPick("指定难度和流派，抽一首来打", deck, Modifier.fillMaxWidth())
                    calculators()
                }
                isWide() -> Row(board.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(PaneGap)) {
                    Suggested(color, Modifier.weight(1f).fillMaxHeight())
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(PaneGap)) {
                        pickers()
                        calculators()
                    }
                }
                else -> Column(board, verticalArrangement = Arrangement.spacedBy(PaneGap)) {
                    Suggested(color, Modifier.fillMaxWidth())
                    pickers()
                    calculators()
                }
            }
        }
    }
}

/** Shows the first few charts right away; their jackets say more than a description would. */
@Composable
private fun Suggested(color: Color, modifier: Modifier) {
    val navigator = LocalNavigator.current
    val plans by LocalAppGraph.current.plans.collectAsStateWithLifecycle()
    val charts = plans?.played?.charts?.take(GOAL_SIZE)
    Pane({ navigator.push(Route.Suggestions) }, modifier) {
        if (charts?.isEmpty() == true) {
            PaneHeading("推分建议", "按你的成绩挑谱面")
            return@Pane
        }
        Column {
            PaneHeading("推分建议", "打成这 ${charts?.size ?: GOAL_SIZE} 首，总分到")
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.Bottom) {
                val after = plans?.played?.totalAfter ?: 0
                CountingNum(after, 34.sp, Modifier.weight(1f).opticalStart(34.sp))
                plans?.let { Num("+${after - it.total}", 20.sp, Modifier.padding(bottom = 4.dp), color = color) }
            }
        }
        JacketRow(charts?.map { it.song }, GOAL_SIZE, Modifier.padding(top = 12.dp))
    }
}

/** Three songs at random, the same ones for as long as the app runs. */
@Composable
private fun rememberDeck(): List<Song> {
    val context = LocalPlatformContext.current
    val library by LocalAppGraph.current.songs.library.collectAsStateWithLifecycle()
    var ids by rememberSaveable { mutableStateOf(listOf<Int>()) }
    LaunchedEffect(library) {
        val songs = library?.songs?.filterNot { it.isUtage } ?: return@LaunchedEffect
        if (ids.isEmpty()) ids = coversAtHand(context, preferred = songs, others = emptyList(), limit = 3).take(3).map { it.id }
    }
    return remember(library, ids) { ids.mapNotNull { library?.byId?.get(it) } }
}

/** With three jackets, the middle one in front, as on the page behind it. */
@Composable
private fun RandomPick(note: String, songs: List<Song>, modifier: Modifier) {
    val navigator = LocalNavigator.current
    Pane({ navigator.push(Route.RandomPick) }, modifier) {
        PaneHeading("随机选曲", note)
        // However wide the pane is, they stay together.
        Box(Modifier.padding(top = 14.dp).widthIn(max = 140.dp).fillMaxWidth().height(SampleHeight)) {
            if (songs.size == 3) {
                SongCover(songs[1], Modifier.align(Alignment.CenterStart).size(50.dp).alpha(0.55f), radius = 7.dp)
                SongCover(songs[2], Modifier.align(Alignment.CenterEnd).size(50.dp).alpha(0.55f), radius = 7.dp)
                SongCover(songs[0], Modifier.align(Alignment.Center).shadow(10.dp, RoundedCornerShape(9.dp)).size(SampleHeight), radius = 9.dp)
            }
        }
    }
}

/** With the best 50 as small as they are on the picture. */
@Composable
private fun Picture(modifier: Modifier) {
    val navigator = LocalNavigator.current
    val library by LocalAppGraph.current.songs.library.collectAsStateWithLifecycle()
    val best = rememberBest50()
    val songs = remember(best, library) {
        best?.run { (old + new).sortedByDescending { it.rating }.mapNotNull { library?.byId?.get(it.songId) } }.orEmpty()
    }
    Pane({ navigator.push(Route.Best50Picture) }, modifier) {
        PaneHeading("B50 图片", "保存或分享")
        BoxWithConstraints(Modifier.padding(top = 14.dp).fillMaxWidth().height(SampleHeight), contentAlignment = Alignment.BottomStart) {
            val gap = 3.dp
            val cell = (SampleHeight - gap * 2) / 3
            val columns = ((maxWidth + gap) / (cell + gap)).roundToInt().coerceAtLeast(1)
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                songs.take(columns * 3).chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        repeat(columns) { i ->
                            val slot = Modifier.weight(1f).height(cell)
                            row.getOrNull(i)?.let { SongCover(it, slot, radius = 3.dp) } ?: Spacer(slot)
                        }
                    }
                }
            }
        }
    }
}
