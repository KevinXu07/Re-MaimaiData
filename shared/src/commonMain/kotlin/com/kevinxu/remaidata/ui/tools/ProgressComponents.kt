package com.kevinxu.remaidata.ui.tools

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.data.model.Chart
import com.kevinxu.remaidata.data.model.Record
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.ui.components.ComboIcon
import com.kevinxu.remaidata.ui.components.RankIcon
import com.kevinxu.remaidata.ui.components.SongCover
import com.kevinxu.remaidata.ui.components.clickableNoRipple
import com.kevinxu.remaidata.ui.components.formatDecimal
import com.kevinxu.remaidata.ui.theme.MaiColors
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** One chart cell of a progress grid. */
data class ProgressEntry(val song: Song, val chart: Chart, val record: Record?)

/** Plate-style milestones counted over a set of charts. */
data class Milestones(
    val total: Int,
    val played: Int,
    val sss: Int,
    val fc: Int,
    val ap: Int,
    val fdx: Int,
) {
    companion object {
        fun of(entries: List<ProgressEntry>): Milestones {
            val records = entries.mapNotNull { it.record }
            return Milestones(
                total = entries.size,
                played = records.size,
                sss = records.count { it.achievements >= 100.0 },
                fc = records.count { it.fc in setOf("fc", "fcp", "ap", "app") },
                ap = records.count { it.fc in setOf("ap", "app") },
                fdx = records.count { it.fs in setOf("fsd", "fsdp") },
            )
        }
    }
}

@Composable
fun MilestoneCard(m: Milestones, labels: List<String>) {
    val items = listOf(
        Triple(labels[0], m.sss, Color(0xFFF2B33D)),
        Triple(labels[1], m.fc, Color(0xFF2FB15A)),
        Triple(labels[2], m.ap, Color(0xFFFF8A3D)),
        Triple(labels[3], m.fdx, Color(0xFF2F80ED)),
    )
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${m.played}", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                Text(" / ${m.total} 已游玩", fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.padding(bottom = 4.dp))
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
                items.forEachIndexed { i, (label, count, color) ->
                    ProgressRing(label, count, m.total, color, i)
                }
            }
        }
    }
}

@Composable
private fun ProgressRing(label: String, count: Int, total: Int, color: Color, index: Int, size: Dp = 64.dp) {
    val fraction = if (total == 0) 0f else count / total.toFloat()
    val sweep = remember { Animatable(0f) }
    LaunchedEffect(fraction) {
        delay(80L * index)
        sweep.animateTo(fraction, tween(900, easing = FastOutSlowInEasing))
    }
    val track = MiuixTheme.colorScheme.surfaceContainerHigh
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                drawArc(track, -90f, 360f, useCenter = false, style = stroke)
                drawArc(color, -90f, 360f * sweep.value, useCenter = false, style = stroke)
            }
            Text(
                text = formatDecimal(fraction * 100.0, 0) + "%",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onSurface,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = color)
        Text("$count/$total", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
    }
}

/** Adds a titled group of cover tiles laid out [columns] per row. */
fun LazyListScope.progressGroup(
    key: String,
    title: String,
    subtitle: String,
    entries: List<ProgressEntry>,
    columns: Int,
    showDifficultyBorder: Boolean,
    onOpen: (Song) -> Unit,
) {
    item(key = "$key-title") {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.Bottom) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
            Spacer(Modifier.size(8.dp))
            Text(subtitle, fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.padding(bottom = 2.dp))
        }
    }
    entries.chunked(columns).forEachIndexed { rowIndex, row ->
        item(key = "$key-row-$rowIndex") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { entry ->
                    ProgressTile(entry, showDifficultyBorder, Modifier.weight(1f)) { onOpen(entry.song) }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ProgressTile(entry: ProgressEntry, showDifficultyBorder: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val record = entry.record
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .aspectRatio(1f)
            .clip(shape)
            .then(
                if (showDifficultyBorder) {
                    Modifier.border(2.dp, MaiColors.difficulty(entry.chart.difficulty), shape)
                } else {
                    Modifier
                },
            )
            .clickableNoRipple(onClick),
    ) {
        SongCover(entry.song, Modifier.fillMaxSize(), cornerRadius = 12.dp, grayscale = record == null)
        if (record != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.6f))),
            )
            RankIcon(record.rank, Modifier.align(Alignment.BottomStart).padding(4.dp), height = 14.dp)
            Row(Modifier.align(Alignment.TopEnd).padding(2.dp)) {
                ComboIcon(record.fc, size = 16.dp)
            }
        }
    }
}
