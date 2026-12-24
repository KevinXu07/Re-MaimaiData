package com.kevinxu.remaidata.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.data.model.Chart
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.GameVersion
import com.kevinxu.remaidata.data.model.LevelLabels
import com.kevinxu.remaidata.data.model.Record
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.data.local.AppSettings
import com.kevinxu.remaidata.data.repository.PlayerState
import com.kevinxu.remaidata.data.repository.SongLibrary
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.theme.Mai
import top.yukonga.miuix.kmp.basic.Text

/** One chart of a progress grid. */
@Immutable
data class ProgressEntry(val song: Song, val chart: Chart, val record: Record?)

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
    Column(Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 20.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        MilestoneRow(null, "已玩", records.size, total)
        rows.forEach { (names, count) -> MilestoneRow(names.first, names.second, count, total) }
    }
}

@Composable
private fun MilestoneRow(plate: String?, requirement: String, count: Int, total: Int) {
    val p = Mai.palette
    Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.width(84.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (plate != null) Text(plate, fontSize = 15.sp, color = p.ink, maxLines = 1)
            Text(requirement, fontSize = if (plate != null) 13.sp else 15.sp, color = if (plate != null) p.sub else p.ink, maxLines = 1)
        }
        Gauge(if (total == 0) 0f else count / total.toFloat(), p.ink, Modifier.weight(1f))
        Box(Modifier.width(84.dp), contentAlignment = Alignment.CenterEnd) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Num("$count", 17.sp)
                Num(" / $total", 13.sp, color = p.sub)
            }
        }
    }
}

private const val COLUMNS = 5

/** Adds a titled group of jackets. [showDifficulty] underlines each with its difficulty color. */
fun LazyListScope.progressGroup(
    key: String,
    title: String,
    entries: List<ProgressEntry>,
    showDifficulty: Boolean,
    onOpen: (ProgressEntry) -> Unit,
) {
    item(key = "$key-title", contentType = "title") {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = PageMargin).padding(top = 26.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Num(title, 24.sp, Modifier.weight(1f))
            Num("${entries.count { it.record != null }} / ${entries.size}", 14.sp, color = Mai.palette.sub)
        }
    }
    entries.chunked(COLUMNS).forEachIndexed { rowIndex, row ->
        item(key = "$key-$rowIndex", contentType = "row") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = PageMargin, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { entry -> ProgressTile(entry, showDifficulty, Modifier.weight(1f)) { onOpen(entry) } }
                repeat(COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ProgressTile(entry: ProgressEntry, showDifficulty: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = Mai.palette
    val record = entry.record
    val result = record?.let { listOfNotNull(it.rank.label, it.comboLabel).joinToString(" ") }
    Column(
        modifier.clickableNoRipple(onClick).clearAndSetSemantics {
            contentDescription = "${entry.song.title} ${entry.chart.difficulty.label} ${result ?: "未游玩"}"
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SongCover(entry.song, Modifier.fillMaxWidth().aspectRatio(1f), radius = 5.dp, dimmed = record == null)
        if (showDifficulty) {
            Box(
                Modifier.padding(top = 3.dp).fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp))
                    .background(Mai.tone(entry.chart.difficulty).block),
            )
        }
        Row(Modifier.padding(top = 4.dp).height(14.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (record != null) {
                Num(record.rank.label, 12.sp)
                record.comboLabel?.let { Num(it, 12.sp, color = p.sub) }
            } else if (!showDifficulty) {
                Num(formatDs(entry.chart.ds), 12.sp, color = p.faint)
            }
        }
    }
}
