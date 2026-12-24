package com.kevinxu.remaidata.ui.scores

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.data.model.Best50
import com.kevinxu.remaidata.data.model.Record
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.theme.Mai
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.roundToInt

private const val COLUMNS = 5
private val CellWidth = 196.dp
private val CellGap = 16.dp
private val Margin = 36.dp

/** The picture comes out the same on every device: these densities, not the screen's, decide its pixels. */
private val PictureDensity = Density(2f, fontScale = 1f)

/**
 * The best 50 as one picture, shown scaled to the available width and recorded at full size into [layer].
 * [onSettled] reports each song whose jacket no longer has to be waited for.
 */
@Composable
fun Best50Picture(
    name: String,
    date: String,
    best: Best50,
    song: (Int) -> Song?,
    layer: GraphicsLayer,
    onSettled: (songId: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(
        modifier = modifier,
        content = {
            CompositionLocalProvider(LocalDensity provides PictureDensity) {
                Box(
                    Modifier.drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    },
                ) { Sheet(name, date, best, song, onSettled) }
            }
        },
    ) { measurables, constraints ->
        val sheet = measurables.single().measure(Constraints())
        val scale = constraints.maxWidth / sheet.width.toFloat()
        layout(constraints.maxWidth, (sheet.height * scale).roundToInt()) {
            sheet.placeWithLayer(0, 0) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}

@Composable
private fun Sheet(name: String, date: String, best: Best50, song: (Int) -> Song?, onSettled: (Int) -> Unit) {
    val p = Mai.palette
    Column(
        Modifier
            .background(p.page)
            .padding(horizontal = Margin)
            .width(CellWidth * COLUMNS + CellGap * (COLUMNS - 1)),
    ) {
        Row(Modifier.fillMaxWidth().padding(top = 34.dp), verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(name, fontSize = 22.sp, color = p.sub, maxLines = 1)
                Num("${best.total}", 64.sp, Modifier.padding(top = 4.dp).opticalStart(64.sp))
            }
            Text("MaimaiData  $date", fontSize = 15.sp, color = p.sub, modifier = Modifier.padding(bottom = 10.dp))
        }
        Half("旧版本", best.oldTotal, best.old, song, onSettled)
        Half("新版本", best.newTotal, best.new, song, onSettled)
        Spacer(Modifier.height(36.dp))
    }
}

@Composable
private fun Half(title: String, total: Int, records: List<Record>, song: (Int) -> Song?, onSettled: (Int) -> Unit) {
    val p = Mai.palette
    Row(Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.ink, modifier = Modifier.weight(1f))
        Num("$total", 24.sp)
    }
    Box(Modifier.fillMaxWidth().height(3.dp).background(p.ink))
    Spacer(Modifier.height(4.dp))
    records.chunked(COLUMNS).forEach { row ->
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(CellGap)) {
            row.forEach { Cell(it, song(it.songId), onSettled) }
        }
    }
}

@Composable
private fun Cell(record: Record, song: Song?, onSettled: (Int) -> Unit) {
    val p = Mai.palette
    Row(Modifier.width(CellWidth), verticalAlignment = Alignment.CenterVertically) {
        if (song != null) {
            SongCover(song, Modifier.size(66.dp), onSettled = { onSettled(record.songId) })
        } else {
            Box(Modifier.size(66.dp).background(p.fill))
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row { FlexText(song?.title ?: record.title, 14.sp, p.ink, FontWeight.SemiBold) }
            Row(
                Modifier.padding(top = 3.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                DifficultyTag(formatDs(record.ds), record.difficulty)
                Achievement(record.achievements, 14.sp)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Num("${record.rating}", 19.sp)
                Num(listOfNotNull(record.rank.label, record.comboLabel, record.syncLabel).joinToString("  "), 11.sp, color = p.sub)
            }
        }
    }
}
