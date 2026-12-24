package com.kevinxu.remaidata.ui.tools

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.data.model.FinaleConverter
import com.kevinxu.remaidata.data.model.Rank
import com.kevinxu.remaidata.ui.components.ListPage
import com.kevinxu.remaidata.ui.components.RankIcon
import com.kevinxu.remaidata.ui.components.formatAchievement
import com.kevinxu.remaidata.ui.theme.MaiColors
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val NoteRows = listOf("TAP", "HOLD", "SLIDE", "BREAK")
private val JudgeCols = listOf("Perfect", "Great", "Good", "Miss")

@Composable
fun FinaleConverterScreen() {
    // 4 note types × 4 judgements, row-major.
    val cells = rememberSaveable(saver = listSaver(save = { it.toList() }, restore = { it.toMutableStateList() })) {
        mutableStateListOf(*Array(16) { "" })
    }
    var breakScore by rememberSaveable { mutableStateOf("") }

    fun judge(row: Int) = FinaleConverter.Judge(
        cells[row * 4].toIntOrNull() ?: 0,
        cells[row * 4 + 1].toIntOrNull() ?: 0,
        cells[row * 4 + 2].toIntOrNull() ?: 0,
        cells[row * 4 + 3].toIntOrNull() ?: 0,
    )
    val result = FinaleConverter.convert(judge(0), judge(1), judge(2), judge(3), breakScore.toIntOrNull() ?: 0)

    ListPage(title = "FiNALE → DX", showBack = true) {
        item(key = "result") { ResultCard(result) }
        item(key = "grid-title") { SmallTitle("判定数") }
        item(key = "grid") {
            Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.padding(start = 56.dp)) {
                        JudgeCols.forEach {
                            Text(it, fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                        }
                    }
                    NoteRows.forEachIndexed { row, label ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface, modifier = Modifier.width(56.dp))
                            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                repeat(4) { col ->
                                    val i = row * 4 + col
                                    TextField(
                                        value = cells[i],
                                        onValueChange = { cells[i] = it.filter(Char::isDigit).take(4) },
                                        singleLine = true,
                                        insideMargin = DpSize(8.dp, 12.dp),
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        item(key = "break-title") { SmallTitle("绝赞分（可选）") }
        item(key = "break") {
            Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 12.dp)) {
                Column(Modifier.padding(16.dp)) {
                    TextField(
                        value = breakScore,
                        onValueChange = { breakScore = it.filter(Char::isDigit).take(7) },
                        label = "BREAK 得分",
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    Text(
                        "填写 BREAK 得分可得到精确结果（仅在全部 BREAK 为 Perfect 时有效），留空则给出范围。",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
        }
        item(key = "reset") {
            TextButton(
                text = "清空",
                onClick = { for (i in cells.indices) cells[i] = ""; breakScore = "" },
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        }
    }
}

@Composable
private fun ResultCard(result: FinaleConverter.Result) {
    Card(Modifier.fillMaxWidth().padding(12.dp)) {
        AnimatedContent(
            targetState = result,
            transitionSpec = { (fadeIn() + scaleIn(initialScale = 0.96f)) togetherWith fadeOut() },
            label = "finaleResult",
        ) { r ->
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("DX 达成率", fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    Spacer(Modifier.height(4.dp))
                    when (r) {
                        FinaleConverter.Result.Empty -> Text("填写判定数后自动计算", fontSize = 16.sp, color = MiuixTheme.colorScheme.onSurfaceSecondary)
                        FinaleConverter.Result.InvalidBreak -> Text("BREAK 数据不正确，请检查", fontSize = 16.sp, color = MaiColors.Negative)
                        is FinaleConverter.Result.Exact -> Text(formatAchievement(r.value), fontSize = 30.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.primary)
                        is FinaleConverter.Result.Range -> Text(
                            "${formatAchievement(r.min)}\n~ ${formatAchievement(r.max)}",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = MiuixTheme.colorScheme.primary,
                        )
                    }
                }
                val value = when (r) {
                    is FinaleConverter.Result.Exact -> r.value
                    is FinaleConverter.Result.Range -> r.max
                    else -> null
                }
                if (value != null) RankIcon(Rank.of(value), height = 30.dp)
            }
        }
    }
}
