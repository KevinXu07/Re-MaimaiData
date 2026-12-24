package com.kevinxu.remaidata.ui.songs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.data.model.ChartType
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.GameVersion
import com.kevinxu.remaidata.data.model.Genre
import com.kevinxu.remaidata.ui.components.ChipFlow
import com.kevinxu.remaidata.ui.components.FilterChip
import com.kevinxu.remaidata.ui.components.formatDs
import com.kevinxu.remaidata.ui.theme.MaiColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.RangeSlider
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

/** [onChange] takes a transform of the latest filter, so quick successive edits never overwrite each other. */
@Composable
fun FilterSheet(
    show: Boolean,
    filter: SongFilter,
    onChange: ((SongFilter) -> SongFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    OverlayBottomSheet(
        show = show,
        title = "筛选与排序",
        onDismissRequest = onDismiss,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
        ) {
            SheetLabel("排序")
            TabRowWithContour(
                tabs = SortMode.entries.map { it.label },
                selectedTabIndex = filter.sort.ordinal,
                onTabSelected = { index -> onChange { it.copy(sort = SortMode.entries[index]) } },
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("只看收藏", fontSize = 16.sp, color = MiuixTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                Switch(checked = filter.favoritesOnly, onCheckedChange = { checked -> onChange { it.copy(favoritesOnly = checked) } })
            }

            SheetLabel("谱面类型")
            ChipFlow {
                ChartType.entries.forEach { type ->
                    FilterChip(
                        label = type.label,
                        selected = type in filter.types,
                        onClick = { onChange { it.copy(types = it.types.toggle(type)) } },
                    )
                }
            }

            SheetLabel("分类")
            ChipFlow {
                Genre.entries.forEach { genre ->
                    val color = MaiColors.genre(genre)
                    FilterChip(
                        label = genre.label,
                        selected = genre in filter.genres,
                        accent = color,
                        dotColor = color,
                        onClick = { onChange { it.copy(genres = it.genres.toggle(genre)) } },
                    )
                }
            }

            SheetLabel("版本")
            ChipFlow {
                GameVersion.entries.forEach { version ->
                    FilterChip(
                        label = version.shortTitle,
                        selected = version in filter.versions,
                        onClick = { onChange { it.copy(versions = it.versions.toggle(version)) } },
                    )
                }
            }

            SheetLabel("定数  ${formatDs(filter.dsMin.toDouble())} – ${formatDs(filter.dsMax.toDouble())}")
            ChipFlow {
                FilterChip(
                    label = "任意难度",
                    selected = filter.difficulty == null,
                    onClick = { onChange { it.copy(difficulty = null) } },
                )
                Difficulty.standard.forEach { d ->
                    FilterChip(
                        label = d.short,
                        selected = filter.difficulty == d,
                        accent = MaiColors.difficulty(d),
                        onClick = { onChange { it.copy(difficulty = if (it.difficulty == d) null else d) } },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            RangeSlider(
                value = filter.dsMin..filter.dsMax,
                onValueChange = { range ->
                    onChange { it.copy(dsMin = range.start.snapToTenth(), dsMax = range.endInclusive.snapToTenth()) }
                },
                valueRange = SongFilter.DS_MIN..SongFilter.DS_MAX,
                showKeyPoints = true,
                keyPoints = listOf(7f, 10f, 12f, 13f, 14f),
            )

            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TextButton(
                    text = "重置",
                    onClick = { onChange { SongFilter() } },
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    text = "完成",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
        }
    }
}

@Composable
private fun SheetLabel(text: String) {
    Text(
        text = text,
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        modifier = Modifier.padding(top = 20.dp, bottom = 10.dp),
    )
}

private fun <T> Set<T>.toggle(item: T): Set<T> = if (item in this) this - item else this + item

private fun Float.snapToTenth(): Float = (this * 10).roundToInt() / 10f
