package com.kevinxu.remaidata.ui.tools

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Best50
import com.kevinxu.remaidata.data.model.Rank
import com.kevinxu.remaidata.data.model.Rating
import com.kevinxu.remaidata.ui.components.AnimatedNumber
import com.kevinxu.remaidata.ui.components.ChipFlow
import com.kevinxu.remaidata.ui.components.FilterChip
import com.kevinxu.remaidata.ui.components.ListPage
import com.kevinxu.remaidata.ui.components.RankIcon
import com.kevinxu.remaidata.ui.components.enterAnimation
import com.kevinxu.remaidata.ui.components.formatAchievement
import com.kevinxu.remaidata.ui.components.formatDs
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun RatingCalculatorScreen() {
    val graph = LocalAppGraph.current
    val player by graph.player.player.collectAsStateWithLifecycle()
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val current = remember(player, library) {
        player?.data?.records?.let { records -> Best50.from(records) { library?.byId?.get(it)?.isNew }.total }
    }

    val currentVersions = remember(library) {
        library?.songs.orEmpty().filter { it.isNew && !it.isUtage }.map { it.version }.distinct().sorted().joinToString("、")
    }

    var ds by rememberSaveable { mutableStateOf("") }
    var achievement by rememberSaveable { mutableStateOf("") }
    var target by rememberSaveable { mutableStateOf("") }

    val dsValue = ds.toDoubleOrNull()
    val achiValue = achievement.toDoubleOrNull()
    val single = if (dsValue != null && achiValue != null) Rating.single(dsValue, achiValue) else 0
    val targets = remember(target) { target.toIntOrNull()?.let { Rating.targets(it) }.orEmpty() }

    ListPage(title = "Rating 计算", showBack = true) {
        item(key = "single-title") { SmallTitle("单曲 Rating") }
        item(key = "single") {
            Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                Column(Modifier.padding(16.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextField(
                            value = ds,
                            onValueChange = { ds = it.filterNumeric() },
                            label = "定数",
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                        TextField(
                            value = achievement,
                            onValueChange = { achievement = it.filterNumeric() },
                            label = "达成率 %",
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("单曲 Rating", fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                            AnimatedNumber(single, fontSize = 36.sp, color = MiuixTheme.colorScheme.primary, durationMillis = 500)
                        }
                        AnimatedVisibility(achiValue != null, enter = fadeIn(), exit = fadeOut()) {
                            achiValue?.let { RankIcon(Rank.of(it), height = 30.dp) }
                        }
                    }
                }
            }
        }

        item(key = "target-title") { SmallTitle("目标 Rating 反推") }
        item(key = "target") {
            Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                Column(Modifier.padding(16.dp)) {
                    TextField(
                        value = target,
                        onValueChange = { target = it.filter(Char::isDigit).take(5) },
                        label = "目标总 Rating",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    if (current != null && current > 0) {
                        Spacer(Modifier.height(12.dp))
                        Text("当前 B50 合计 $current", fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        Spacer(Modifier.height(8.dp))
                        ChipFlow {
                            listOf(50, 100, 200, 500).forEach { delta ->
                                FilterChip("+$delta", selected = false, onClick = { target = (current + delta).toString() })
                            }
                        }
                    }
                    Text(
                        "表中为平均每首需要达到的单曲 Rating（目标 ÷ 50）。",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }
        item(key = "target-header") {
            AnimatedVisibility(targets.isNotEmpty(), enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 6.dp)) {
                    HeaderCell("定数", Modifier.weight(0.8f))
                    HeaderCell("达成率", Modifier.weight(2f))
                    HeaderCell("单曲", Modifier.weight(1f))
                    HeaderCell("× 50", Modifier.weight(1f))
                }
            }
        }
        itemsIndexed(targets, key = { _, t -> "${target}-${t.ds}" }) { index, t ->
            Card(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 3.dp)
                    .enterAnimation(index, stepMillis = 30)
                    .animateItem(),
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(formatDs(t.ds), fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(0.8f), color = MiuixTheme.colorScheme.onSurface)
                    Row(Modifier.weight(2f), verticalAlignment = Alignment.CenterVertically) {
                        RankIcon(Rank.of(t.achievement), height = 16.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(formatAchievement(t.achievement), fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurfaceSecondary)
                    }
                    Text("${t.rating}", modifier = Modifier.weight(1f), color = MiuixTheme.colorScheme.onSurface)
                    Text("${t.totalIfAll}", modifier = Modifier.weight(1f), color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            }
        }

        item(key = "help-title") { SmallTitle("计算方式") }
        item(key = "help") {
            Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("单曲 Rating = 定数 × 系数 × 达成率（向下取整），AP / AP+ 额外 +1", fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurface)
                    Text("总 Rating = 旧版本最佳 35 首 + 当前版本（$currentVersions）最佳 15 首", fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

@Composable
private fun HeaderCell(text: String, modifier: Modifier) {
    Text(text, fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = modifier)
}

internal fun String.filterNumeric(): String {
    var dot = false
    return buildString {
        for (c in this@filterNumeric) {
            if (c.isDigit()) append(c) else if (c == '.' && !dot) { dot = true; append(c) }
        }
    }.take(8)
}
