package com.kevinxu.remaidata.ui.tools

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.scores.GOAL_SIZE
import com.kevinxu.remaidata.ui.scores.rememberPlans
import top.yukonga.miuix.kmp.utils.overScrollVertical

/** Everything to do with a chart or a score that is not about looking one up. */
@Composable
fun ToolsPage(bottomInset: Dp) {
    val navigator = LocalNavigator.current
    val settings by LocalAppGraph.current.settings.settings.collectAsStateWithLifecycle()
    val signedIn = settings.token != null
    val calculators = @Composable {
        SideBySide(
            first = { Tile({ navigator.push(Route.RatingCalculator) }, it) { TileHeading("Rating 计算", "单曲得分、目标反推") } },
            second = { Tile({ navigator.push(Route.FinaleConverter) }, it) { TileHeading("FiNALE 换算", "旧框成绩换达成率") } },
        )
    }
    val pickers = @Composable {
        SideBySide(
            first = { Tile({ navigator.push(Route.RandomPick) }, it) { TileHeading("随机选曲", "按条件抽一首来打") } },
            second = { Tile({ navigator.push(Route.Best50Picture) }, it) { TileHeading("B50 图片", "保存到相册或分享") } },
        )
    }
    val wide = isWide()
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding().overScrollVertical(),
        contentPadding = pagePadding(BoardWidth, bottomInset + 16.dp),
    ) {
        item(key = "title") { PageTitle("工具") }
        item(key = "tools") {
            Column(Modifier.padding(horizontal = PageMargin), verticalArrangement = Arrangement.spacedBy(BoardGap)) {
                when {
                    !signedIn -> {
                        Tile({ navigator.push(Route.RandomPick) }, Modifier.fillMaxWidth()) { TileHeading("随机选曲", "指定难度和流派，抽一首来打") }
                        calculators()
                    }
                    wide -> Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(BoardGap)) {
                        Suggested(Modifier.weight(1f).fillMaxHeight())
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(BoardGap)) {
                            pickers()
                            calculators()
                        }
                    }
                    else -> {
                        Suggested(Modifier.fillMaxWidth())
                        pickers()
                        calculators()
                    }
                }
            }
        }
    }
}

/** Shows the first few charts right away; their jackets say more than a description would. */
@Composable
private fun Suggested(modifier: Modifier) {
    val navigator = LocalNavigator.current
    val plan = rememberPlans()?.played
    val charts = plan?.charts?.take(GOAL_SIZE)
    val note = if (plan == null || charts.isNullOrEmpty()) "按你的成绩挑谱面" else "打成这 ${charts.size} 首，总分到 ${plan.totalAfter}"
    Tile({ navigator.push(Route.Suggestions) }, modifier) {
        TileHeading("推分建议", note)
        if (charts == null || charts.isNotEmpty()) JacketRow(charts?.map { it.song }, GOAL_SIZE, Modifier.padding(top = 14.dp))
    }
}
