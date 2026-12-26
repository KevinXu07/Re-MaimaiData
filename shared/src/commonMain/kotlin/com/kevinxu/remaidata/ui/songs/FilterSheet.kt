package com.kevinxu.remaidata.ui.songs

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.data.model.ChartType
import com.kevinxu.remaidata.data.model.GameVersion
import com.kevinxu.remaidata.data.model.Genre
import com.kevinxu.remaidata.ui.components.Choice
import com.kevinxu.remaidata.ui.components.ChoiceFlow
import com.kevinxu.remaidata.ui.components.Num
import com.kevinxu.remaidata.ui.components.PrimaryButton
import com.kevinxu.remaidata.ui.components.QuietButton
import com.kevinxu.remaidata.ui.components.RangePicker
import com.kevinxu.remaidata.ui.components.Sheet
import com.kevinxu.remaidata.ui.components.formatDs
import com.kevinxu.remaidata.ui.theme.Mai
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.roundToInt

/** [onChange] takes a transform of the latest filter, so quick successive edits never overwrite each other. */
@Composable
fun FilterSheet(
    show: Boolean,
    filter: SongFilter,
    /** Whether there are scores to filter and sort by. */
    hasScores: Boolean,
    onChange: ((SongFilter) -> SongFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    Sheet(show, onDismiss) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding()) {
            Column(Modifier.weight(1f, fill = false).heightIn(max = 540.dp).verticalScroll(rememberScrollState())) {
                Label("排序", top = 0.dp)
                ChoiceFlow {
                    SortMode.entries.filter { hasScores || !it.byScore }.forEach { mode ->
                        Choice(mode.label, filter.sort == mode, { onChange { it.copy(sort = mode) } })
                    }
                }

                Row(Modifier.fillMaxWidth().padding(top = 22.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("定数", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Mai.palette.ink, modifier = Modifier.weight(1f))
                    Num("${formatDs(filter.dsMin.toDouble())} – ${formatDs(filter.dsMax.toDouble())}", 18.sp)
                }
                RangePicker(
                    value = filter.dsMin..filter.dsMax,
                    onValueChange = { range ->
                        onChange { it.copy(dsMin = range.start.snapToTenth(), dsMax = range.endInclusive.snapToTenth()) }
                    },
                    bounds = SongFilter.DS_MIN..SongFilter.DS_MAX,
                    label = "定数",
                )

                if (hasScores) {
                    Label("我的成绩", top = 14.dp)
                    ChoiceFlow(Modifier.padding(bottom = 10.dp)) {
                        ToDo.entries.forEach { toDo ->
                            Choice(toDo.label, toDo in filter.toDo, { onChange { it.copy(toDo = it.toDo.toggle(toDo)) } })
                        }
                    }
                }

                Row(
                    Modifier.fillMaxWidth().padding(top = 4.dp)
                        .toggleable(filter.favoritesOnly, role = Role.Switch) { checked -> onChange { it.copy(favoritesOnly = checked) } }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("只看收藏", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Mai.palette.ink, modifier = Modifier.weight(1f))
                    Switch(checked = filter.favoritesOnly, onCheckedChange = null)
                }

                Label("谱面", top = 14.dp)
                ChoiceFlow {
                    ChartType.entries.forEach { type ->
                        Choice(type.label, type in filter.types, { onChange { it.copy(types = it.types.toggle(type)) } })
                    }
                }

                Label("流派")
                ChoiceFlow {
                    Genre.entries.filter { it != Genre.UTAGE }.forEach { genre ->
                        Choice(genre.label, genre in filter.genres, { onChange { it.copy(genres = it.genres.toggle(genre)) } })
                    }
                }

                Label("版本")
                ChoiceFlow {
                    GameVersion.entries.reversed().forEach { version ->
                        Choice(version.shortTitle, version in filter.versions, { onChange { it.copy(versions = it.versions.toggle(version)) } })
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
            Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuietButton("重置", { onChange { SongFilter(lens = it.lens) } }, Modifier.weight(1f))
                PrimaryButton("完成", onDismiss, Modifier.weight(2f))
            }
        }
    }
}

@Composable
private fun Label(text: String, top: Dp = 24.dp) {
    Text(
        text = text,
        fontSize = 15.sp,
        fontWeight = FontWeight.Bold,
        color = Mai.palette.ink,
        modifier = Modifier.padding(top = top, bottom = 10.dp),
    )
}

internal fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item

private fun Float.snapToTenth(): Float = (this * 10).roundToInt() / 10f
