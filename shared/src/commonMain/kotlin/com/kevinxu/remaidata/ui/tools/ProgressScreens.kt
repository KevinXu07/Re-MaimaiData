package com.kevinxu.remaidata.ui.tools

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.GameVersion
import com.kevinxu.remaidata.data.model.LevelLabels
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route

private val VersionsNewestFirst = GameVersion.entries.reversed()
private val VersionTabs = Difficulty.standard.map { DifficultyTab(it) }

@Composable
fun VersionProgressScreen() {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()

    val version = selectedVersion(settings, library)
    val difficulty = Difficulty.fromLevelIndex(settings.lastVersionDifficulty)
    val entries = remember(library, player, version, difficulty) { versionEntries(library, player, version, difficulty) }
    val groups = remember(entries) { entries.groupBy { it.chart.level } }

    var mark by rememberSaveable { mutableStateOf(ProgressMark.Grade) }

    val wide = isWide()
    val columns = tileColumns()
    SubPage("版本完成度", maxWidth = Dp.Infinity) {
        item(key = "logo") {
            Box(Modifier.fillMaxWidth().height(112.dp).padding(horizontal = PageMargin).padding(bottom = 14.dp), contentAlignment = Alignment.CenterStart) {
                VersionLogo(version, Modifier.fillMaxHeight())
            }
        }
        item(key = "versions") {
            Picker(VersionsNewestFirst.map { it.shortTitle }, VersionsNewestFirst.indexOf(version)) { index ->
                graph.settings.update { it.copy(lastVersionQuery = VersionsNewestFirst[index].title) }
            }
        }
        item(key = "difficulty") {
            Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                DifficultyTabs(
                    tabs = VersionTabs,
                    selected = difficulty.ordinal,
                    onSelect = { i -> graph.settings.update { it.copy(lastVersionDifficulty = i) } },
                    modifier = Modifier.weight(1f),
                )
                if (wide) MarkPicker(mark, Modifier.weight(1f)) { mark = it }
            }
        }
        if (entries.isEmpty()) {
            item(key = "empty") { EmptyNote("这个版本没有 ${difficulty.label} 谱面") }
            return@SubPage
        }
        item(key = "milestones") { Milestones(entries, versionPlates = true) }
        if (!wide) item(key = "mark") { MarkPicker(mark, Modifier.padding(top = 18.dp)) { mark = it } }
        groups.forEach { (level, list) ->
            progressGroup("${version.name}-${difficulty.name}-$level", level, list, columns, mark) {
                navigator.push(Route.SongDetail(it.song.id, it.chart.index))
            }
        }
    }
}

@Composable
fun LevelProgressScreen() {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()

    val level = selectedLevel(settings)
    val entries = remember(library, player, level) { levelEntries(library, player, level) }
    val groups = remember(entries) { entries.groupBy { formatDs(it.chart.ds) } }

    var mark by rememberSaveable { mutableStateOf(ProgressMark.Grade) }

    val columns = tileColumns()
    SubPage("等级完成度", maxWidth = Dp.Infinity) {
        item(key = "levels") {
            Box(Modifier.padding(top = 8.dp)) {
                Picker(LevelLabels, LevelLabels.indexOf(level)) { index ->
                    graph.settings.update { it.copy(lastLevelQuery = LevelLabels[index]) }
                }
            }
        }
        if (entries.isEmpty()) {
            item(key = "empty") { EmptyNote("没有 $level 的谱面") }
            return@SubPage
        }
        item(key = "milestones") { Milestones(entries, versionPlates = false) }
        item(key = "mark") { MarkPicker(mark, Modifier.padding(top = 18.dp)) { mark = it } }
        groups.forEach { (ds, list) ->
            progressGroup("$level-$ds", ds, list, columns, mark) {
                navigator.push(Route.SongDetail(it.song.id, it.chart.index))
            }
        }
    }
}

/** Horizontally scrolling choices, opened with the selected one in view. */
@Composable
private fun Picker(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (selected - 2).coerceAtLeast(0))
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = PageMargin),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        itemsIndexed(labels, key = { _, label -> label }) { index, label ->
            Choice(label, index == selected, { onSelect(index) })
        }
    }
}
