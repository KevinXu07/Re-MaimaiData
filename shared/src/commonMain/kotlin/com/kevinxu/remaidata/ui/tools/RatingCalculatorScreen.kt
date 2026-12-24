package com.kevinxu.remaidata.ui.tools

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Rank
import com.kevinxu.remaidata.data.model.Rating
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.scores.rememberBest50
import com.kevinxu.remaidata.ui.theme.Mai
import top.yukonga.miuix.kmp.basic.Text

@Composable
fun RatingCalculatorScreen() {
    val graph = LocalAppGraph.current
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val current = rememberBest50()?.total
    val currentVersions = remember(library) {
        library?.songs.orEmpty().filter { it.isNew && !it.isUtage }.map { it.version }.distinct().sorted().joinToString("、")
    }

    var ds by rememberSaveable { mutableStateOf("") }
    var achievement by rememberSaveable { mutableStateOf("") }
    var allPerfect by rememberSaveable { mutableStateOf(false) }
    var target by rememberSaveable { mutableStateOf("") }

    val dsValue = ds.toDoubleOrNull()
    val achievementValue = achievement.toDoubleOrNull()
    val single = if (dsValue != null && achievementValue != null) Rating.single(dsValue, achievementValue, allPerfect) else 0
    val targetValue = target.toIntOrNull() ?: 0
    val targets = remember(targetValue) { Rating.targets(targetValue) }

    SubPage("Rating 计算", maxWidth = FormWidth) {
        item(key = "single") {
            Column(Modifier.padding(horizontal = PageMargin).padding(top = 12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    NumberField(ds, { ds = it.filterNumeric() }, "定数", "13.7", Modifier.weight(2f), decimal = true)
                    NumberField(achievement, { achievement = it.filterNumeric() }, "达成率", "100.5", Modifier.weight(3f), decimal = true)
                }
                Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                    CountingNum(single, 76.sp, Modifier.opticalStart(76.sp), color = if (single > 0) Mai.palette.ink else Mai.palette.faint)
                    Spacer(Modifier.weight(1f))
                    if (achievementValue != null) Num(Rank.of(achievementValue).label, 22.sp, Modifier.padding(end = 16.dp))
                    Choice("AP", allPerfect, { allPerfect = !allPerfect })
                }
            }
        }
        item(key = "target") {
            Column(Modifier.padding(horizontal = PageMargin).padding(top = 32.dp)) {
                NumberField(target, { target = it.filter(Char::isDigit).take(5) }, "目标总 Rating", current?.toString() ?: "15000")
                if (current != null && current > 0) {
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(50, 100, 200, 500).forEach { delta ->
                            Choice("+$delta", targetValue == current + delta, { target = (current + delta).toString() })
                        }
                    }
                }
            }
        }
        if (targets.isNotEmpty()) {
            item(key = "average") {
                Text(
                    "平均每首 ${(targetValue + 49) / 50}，可以是下面任意一种",
                    fontSize = 14.sp,
                    color = Mai.palette.sub,
                    modifier = Modifier.padding(horizontal = PageMargin).padding(top = 20.dp, bottom = 6.dp),
                )
            }
        }
        items(targets, key = { "${it.ds}-${it.achievement}" }) { t ->
            Row(
                Modifier.animateItem().fillMaxWidth().height(40.dp).padding(horizontal = PageMargin),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Num(formatDs(t.ds), 20.sp, Modifier.width(80.dp))
                Achievement(t.achievement, 16.sp, Modifier.weight(1f))
                Num(Rank.of(t.achievement).label, 14.sp, color = Mai.palette.sub)
            }
        }
        item(key = "formula") {
            SectionTitle("公式")
            Column(Modifier.padding(horizontal = PageMargin), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("单曲 = 定数 × 系数 × 达成率，向下取整，AP 再加 1", fontSize = 14.sp, lineHeight = 21.sp, color = Mai.palette.sub)
                Text("总分 = 旧版本 35 首 + 新版本 15 首，$currentVersions 算新版本", fontSize = 14.sp, lineHeight = 21.sp, color = Mai.palette.sub)
            }
        }
    }
}

private fun String.filterNumeric(): String {
    var dot = false
    return buildString {
        for (c in this@filterNumeric) {
            if (c.isDigit()) append(c) else if (c == '.' && !dot) { dot = true; append(c) }
        }
    }.take(8)
}
