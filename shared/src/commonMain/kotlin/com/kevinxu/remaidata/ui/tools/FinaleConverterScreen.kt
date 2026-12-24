package com.kevinxu.remaidata.ui.tools

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.data.model.FinaleConverter
import com.kevinxu.remaidata.data.model.Rank
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.theme.Mai
import top.yukonga.miuix.kmp.basic.Text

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
    val filled = breakScore.isNotEmpty() || cells.any { it.isNotEmpty() }

    SubPage(
        title = "FiNALE 换算",
        maxWidth = FormWidth,
        actions = {
            if (filled) TextAction("清空", { cells.indices.forEach { cells[it] = "" }; breakScore = "" }, Modifier.padding(end = 10.dp))
        },
    ) {
        item(key = "result") { Result(result) }
        item(key = "grid") {
            val p = Mai.palette
            Column(Modifier.padding(horizontal = PageMargin).padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.padding(start = 60.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    JudgeCols.forEach { Text(it, fontSize = 12.sp, color = p.sub, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
                }
                NoteRows.forEachIndexed { row, note ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Num(note, 15.sp, Modifier.width(54.dp))
                        JudgeCols.forEachIndexed { col, judge ->
                            val i = row * 4 + col
                            NumberCell(cells[i], { cells[i] = it.filter(Char::isDigit).take(4) }, "$note $judge", Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        item(key = "break") {
            Column(Modifier.padding(horizontal = PageMargin).padding(top = 28.dp)) {
                NumberField(breakScore, { breakScore = it.filter(Char::isDigit).take(7) }, "BREAK 得分，可不填", "0")
                Text(
                    "BREAK 全部 Perfect 时，填得分能算出准确值",
                    fontSize = 13.sp,
                    color = Mai.palette.sub,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun Result(result: FinaleConverter.Result) {
    val p = Mai.palette
    val (low, high) = when (result) {
        is FinaleConverter.Result.Exact -> result.value to result.value
        is FinaleConverter.Result.Range -> result.min to result.max
        else -> null to null
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 12.dp).heightIn(min = 76.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Achievement(high ?: 0.0, 46.sp, Modifier.opticalStart(46.sp), color = if (high == null) p.faint else p.ink)
            Spacer(Modifier.weight(1f))
            if (high != null) Num(Rank.of(high).label, 22.sp)
        }
        val note = when {
            result == FinaleConverter.Result.InvalidBreak -> "BREAK 得分和判定数对不上"
            low == null -> "填入判定数，BREAK 不能为 0"
            low != high -> "最低 ${formatAchievement(low)}"
            else -> null
        }
        if (note != null) {
            Text(note, fontSize = 14.sp, color = if (result == FinaleConverter.Result.InvalidBreak) p.alert else p.sub, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
