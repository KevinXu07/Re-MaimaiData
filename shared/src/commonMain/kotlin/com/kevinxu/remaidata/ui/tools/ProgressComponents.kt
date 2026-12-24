package com.kevinxu.remaidata.ui.tools

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.data.model.Chart
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.GameVersion
import com.kevinxu.remaidata.data.model.LevelLabels
import com.kevinxu.remaidata.data.model.Rank
import com.kevinxu.remaidata.data.model.Record
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.data.local.AppSettings
import com.kevinxu.remaidata.data.repository.PlayerState
import com.kevinxu.remaidata.data.repository.SongLibrary
import com.kevinxu.remaidata.resources.Res
import com.kevinxu.remaidata.resources.combo_ap
import com.kevinxu.remaidata.resources.combo_app
import com.kevinxu.remaidata.resources.combo_fc
import com.kevinxu.remaidata.resources.combo_fcp
import com.kevinxu.remaidata.resources.combo_fs
import com.kevinxu.remaidata.resources.combo_fsd
import com.kevinxu.remaidata.resources.combo_fsdp
import com.kevinxu.remaidata.resources.combo_fsp
import com.kevinxu.remaidata.resources.rank_a
import com.kevinxu.remaidata.resources.rank_aa
import com.kevinxu.remaidata.resources.rank_aaa
import com.kevinxu.remaidata.resources.rank_b
import com.kevinxu.remaidata.resources.rank_bb
import com.kevinxu.remaidata.resources.rank_bbb
import com.kevinxu.remaidata.resources.rank_c
import com.kevinxu.remaidata.resources.rank_d
import com.kevinxu.remaidata.resources.rank_s
import com.kevinxu.remaidata.resources.rank_sp
import com.kevinxu.remaidata.resources.rank_ss
import com.kevinxu.remaidata.resources.rank_ssp
import com.kevinxu.remaidata.resources.rank_sss
import com.kevinxu.remaidata.resources.rank_sssp
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.theme.Mai
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import top.yukonga.miuix.kmp.basic.Text

/** One chart of a progress grid. */
@Immutable
data class ProgressEntry(val song: Song, val chart: Chart, val record: Record?)

/** What the progress pages stamp on a jacket. [scale] is the width of the stamp relative to the jacket. */
enum class ProgressMark(val label: String, internal val scale: Float) {
    Grade("评级", 0.94f),
    Combo("FC / AP", 0.52f),
    Sync("FS / FDX", 0.52f),
    ;

    /** Null when there is nothing to stamp: no record, or a record without this achievement. */
    internal fun iconOf(record: Record?): DrawableResource? = when (this) {
        Grade -> record?.rank?.let(::rankIcon)
        Combo -> when (record?.fc) {
            "fc" -> Res.drawable.combo_fc
            "fcp" -> Res.drawable.combo_fcp
            "ap" -> Res.drawable.combo_ap
            "app" -> Res.drawable.combo_app
            else -> null
        }
        Sync -> when (record?.fs) {
            "fs" -> Res.drawable.combo_fs
            "fsp" -> Res.drawable.combo_fsp
            "fsd" -> Res.drawable.combo_fsd
            "fsdp" -> Res.drawable.combo_fsdp
            else -> null
        }
    }
}

private fun rankIcon(rank: Rank): DrawableResource = when (rank) {
    Rank.SSSP -> Res.drawable.rank_sssp
    Rank.SSS -> Res.drawable.rank_sss
    Rank.SSP -> Res.drawable.rank_ssp
    Rank.SS -> Res.drawable.rank_ss
    Rank.SP -> Res.drawable.rank_sp
    Rank.S -> Res.drawable.rank_s
    Rank.AAA -> Res.drawable.rank_aaa
    Rank.AA -> Res.drawable.rank_aa
    Rank.A -> Res.drawable.rank_a
    Rank.BBB -> Res.drawable.rank_bbb
    Rank.BB -> Res.drawable.rank_bb
    Rank.B -> Res.drawable.rank_b
    Rank.C -> Res.drawable.rank_c
    Rank.D -> Res.drawable.rank_d
}

/** Version shown on the version progress page: the last one picked, or the newest with songs. */
fun selectedVersion(settings: AppSettings, library: SongLibrary?): GameVersion {
    GameVersion.of(settings.lastVersionQuery)?.let { return it }
    val present = library?.songs.orEmpty().mapTo(mutableSetOf()) { it.version }
    return GameVersion.entries.lastOrNull { it.title in present } ?: GameVersion.entries.last()
}

fun selectedLevel(settings: AppSettings): String = settings.lastLevelQuery.takeIf { it in LevelLabels } ?: "13+"

fun versionEntries(library: SongLibrary?, player: PlayerState?, version: GameVersion, difficulty: Difficulty): List<ProgressEntry> =
    library?.songs.orEmpty()
        .filter { it.version == version.title && !it.isUtage }
        .mapNotNull { song -> song.chart(difficulty)?.let { ProgressEntry(song, it, player?.record(song.id, it.index)) } }
        .sortedByDescending { it.chart.ds }

fun levelEntries(library: SongLibrary?, player: PlayerState?, level: String): List<ProgressEntry> =
    library?.songs.orEmpty()
        .filter { !it.isUtage }
        .flatMap { song ->
            song.charts.filter { it.level == level }.map { ProgressEntry(song, it, player?.record(song.id, it.index)) }
        }
        .sortedByDescending { it.chart.ds }

/** How many of [entries] are played and how many meet each plate requirement. */
@Composable
fun Milestones(entries: List<ProgressEntry>, versionPlates: Boolean) {
    val records = entries.mapNotNull { it.record }
    val rows = listOf(
        (if (versionPlates) "将" else null) to "SSS" to records.count { it.achievements >= 100.0 },
        (if (versionPlates) "极" else null) to "FC" to records.count { it.comboLabel != null },
        (if (versionPlates) "神" else null) to "AP" to records.count { it.isAllPerfect },
        (if (versionPlates) "舞舞" else null) to "FDX" to records.count { it.fs == "fsd" || it.fs == "fsdp" },
    )
    val total = entries.size
    val outer = Modifier.fillMaxWidth().padding(horizontal = PageMargin)
    if (isWide()) {
        Row(outer.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            MilestoneColumn(null, "已玩", records.size, total)
            rows.forEach { (names, count) -> MilestoneColumn(names.first, names.second, count, total) }
        }
    } else {
        Column(outer.padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            MilestoneRow(null, "已玩", records.size, total)
            rows.forEach { (names, count) -> MilestoneRow(names.first, names.second, count, total) }
        }
    }
}

@Composable
private fun RowScope.MilestoneColumn(plate: String?, requirement: String, count: Int, total: Int) {
    Column(Modifier.weight(1f)) {
        Row(Modifier.padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            MilestoneName(plate, requirement, Modifier.weight(1f))
            MilestoneCount(count, total)
        }
        MilestoneGauge(count, total)
    }
}

@Composable
private fun MilestoneRow(plate: String?, requirement: String, count: Int, total: Int) {
    Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
        MilestoneName(plate, requirement, Modifier.width(84.dp))
        MilestoneGauge(count, total, Modifier.weight(1f))
        Box(Modifier.width(84.dp), contentAlignment = Alignment.CenterEnd) { MilestoneCount(count, total) }
    }
}

@Composable
private fun MilestoneName(plate: String?, requirement: String, modifier: Modifier) {
    val p = Mai.palette
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (plate != null) Text(plate, fontSize = 15.sp, color = p.ink, maxLines = 1)
        Text(requirement, fontSize = if (plate != null) 13.sp else 15.sp, color = if (plate != null) p.sub else p.ink, maxLines = 1)
    }
}

@Composable
private fun MilestoneCount(count: Int, total: Int) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Num("$count", 17.sp)
        Num(" / $total", 13.sp, color = Mai.palette.sub)
    }
}

@Composable
private fun MilestoneGauge(count: Int, total: Int, modifier: Modifier = Modifier) {
    Gauge(if (total == 0) 0f else count / total.toFloat(), Mai.palette.ink, modifier)
}

private val TileGap = 5.dp

/** Jackets in one row of a progress grid: five on a phone, and more where they would get larger than that. */
@Composable
fun tileColumns(): Int = ((pageWidth() - PageMargin * 2 + TileGap) / (84.dp + TileGap)).toInt().coerceAtLeast(5)

/** Adds a titled group of jackets, each stamped with what [mark] says about its record. */
fun LazyListScope.progressGroup(
    key: String,
    title: String,
    entries: List<ProgressEntry>,
    columns: Int,
    mark: ProgressMark,
    onOpen: (ProgressEntry) -> Unit,
) {
    item(key = "$key-title", contentType = "title") {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 24.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Num(title, 24.sp, Modifier.weight(1f))
            Num("${entries.count { mark.iconOf(it.record) != null }} / ${entries.size}", 14.sp, color = Mai.palette.sub)
        }
    }
    entries.chunked(columns).forEachIndexed { rowIndex, row ->
        item(key = "$key-$rowIndex", contentType = "row") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(bottom = TileGap),
                horizontalArrangement = Arrangement.spacedBy(TileGap),
            ) {
                row.forEach { entry -> ProgressTile(entry, mark, Modifier.weight(1f)) { onOpen(entry) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** Switches what is stamped on the jackets. */
@Composable
fun MarkPicker(selected: ProgressMark, modifier: Modifier = Modifier, onSelect: (ProgressMark) -> Unit) {
    Row(
        modifier.widthIn(max = 400.dp).fillMaxWidth().padding(horizontal = PageMargin),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ProgressMark.entries.forEach { mark -> Choice(mark.label, mark == selected, { onSelect(mark) }, Modifier.weight(1f)) }
    }
}

/** Jacket framed in its difficulty color. One that has the mark is shaded under it; the bright ones are left to do. */
@Composable
private fun ProgressTile(entry: ProgressEntry, mark: ProgressMark, modifier: Modifier, onClick: () -> Unit) {
    val record = entry.record
    val icon = mark.iconOf(record)
    val shade by animateFloatAsState(if (icon != null) 0.45f else 0f, tween(220), label = "tileShade")
    val shape = RoundedCornerShape(6.dp)
    Box(
        modifier.aspectRatio(1f).clickableNoRipple(onClick).clearAndSetSemantics {
            val result = record?.let { listOfNotNull(it.rank.label, it.comboLabel, it.syncLabel).joinToString(" ") }
            contentDescription = "${entry.song.title} ${entry.chart.difficulty.label} ${result ?: "未游玩"}"
        },
        contentAlignment = Alignment.Center,
    ) {
        SongCover(entry.song, Modifier.fillMaxSize(), radius = 6.dp)
        Box(
            Modifier.fillMaxSize()
                .drawBehind { drawOutline(shape.createOutline(size, layoutDirection, this), Color.Black, alpha = shade) }
                .border(2.dp, Mai.tone(entry.chart.difficulty).block, shape),
        )
        AnimatedContent(
            targetState = icon,
            transitionSpec = { (fadeIn(tween(200)) + scaleIn(tween(240), initialScale = 1.35f)) togetherWith fadeOut(tween(120)) },
            contentAlignment = Alignment.Center,
            label = "tileMark",
        ) { shown ->
            if (shown != null) Image(painterResource(shown), contentDescription = null, modifier = Modifier.fillMaxSize(mark.scale))
        }
    }
}
