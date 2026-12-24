package com.kevinxu.remaidata.ui.tools

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.GameVersion
import com.kevinxu.remaidata.data.model.LevelLabels
import com.kevinxu.remaidata.ui.components.EmptyState
import com.kevinxu.remaidata.ui.components.FilterChip
import com.kevinxu.remaidata.ui.components.ListPage
import com.kevinxu.remaidata.ui.components.VersionLogo
import com.kevinxu.remaidata.ui.components.clickableNoRipple
import com.kevinxu.remaidata.ui.components.formatDs
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.theme.MaiColors
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun VersionProgressScreen() {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()

    val newestVersion = remember(library) {
        val present = library?.songs.orEmpty().mapTo(mutableSetOf()) { it.version }
        GameVersion.entries.lastOrNull { it.title in present } ?: GameVersion.entries.last()
    }
    val version = GameVersion.of(settings.lastVersionQuery) ?: newestVersion
    val difficulty = Difficulty.fromLevelIndex(settings.lastVersionDifficulty)

    val entries = remember(library, player, version, difficulty) {
        library?.songs.orEmpty()
            .filter { it.version == version.title && !it.isUtage }
            .mapNotNull { song -> song.chart(difficulty)?.let { ProgressEntry(song, it, player?.record(song.id, it.index)) } }
            .sortedByDescending { it.chart.ds }
    }
    val milestones = remember(entries) { Milestones.of(entries) }
    val groups = remember(entries) { entries.groupBy { it.chart.level } }

    ListPage(title = "版本完成度", subtitle = version.title, showBack = true) {
        item(key = "versions") {
            // The row is newest-first, i.e. in reverse ordinal order.
            val selectedIndex = GameVersion.entries.lastIndex - version.ordinal
            val listState = rememberLazyListState(initialFirstVisibleItemIndex = (selectedIndex - 1).coerceAtLeast(0))
            LazyRow(
                state = listState,
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(GameVersion.entries.reversed(), key = { it.name }) { v ->
                    VersionCard(v, selected = v == version) {
                        graph.settings.update { it.copy(lastVersionQuery = v.title) }
                    }
                }
            }
        }
        item(key = "difficulty") {
            androidx.compose.foundation.layout.Row(
                Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Difficulty.standard.forEachIndexed { i, d ->
                    FilterChip(
                        label = d.short,
                        selected = d == difficulty,
                        accent = MaiColors.difficulty(d),
                        onClick = { graph.settings.update { it.copy(lastVersionDifficulty = i) } },
                    )
                }
            }
        }
        item(key = "milestones-${version.name}-${difficulty.name}") {
            MilestoneCard(milestones, listOf("将 SSS", "极 FC", "神 AP", "舞舞 FDX"))
        }
        if (entries.isEmpty()) {
            item(key = "empty") { EmptyState("这个版本没有 ${difficulty.label} 谱面", modifier = Modifier.padding(16.dp)) }
        }
        groups.forEach { (level, list) ->
            progressGroup(
                key = "${version.name}-${difficulty.name}-$level",
                title = level,
                subtitle = "${list.count { it.record != null }}/${list.size}",
                entries = list,
                columns = 5,
                showDifficultyBorder = false,
                onOpen = { navigator.push(Route.SongDetail(it.id)) },
            )
        }
    }
}

@Composable
private fun VersionCard(version: GameVersion, selected: Boolean, onClick: () -> Unit) {
    val border by animateColorAsState(
        if (selected) MiuixTheme.colorScheme.primary else Color.Transparent,
        tween(200),
        label = "versionBorder",
    )
    Box(
        Modifier
            .width(128.dp)
            .height(72.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .border(2.dp, border, RoundedCornerShape(16.dp))
            .clickableNoRipple(onClick)
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        VersionLogo(version, Modifier.height(54.dp))
    }
}

@Composable
fun LevelProgressScreen() {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()
    val level = settings.lastLevelQuery.takeIf { it in LevelLabels } ?: "13+"

    val entries = remember(library, player, level) {
        library?.songs.orEmpty()
            .filter { !it.isUtage }
            .flatMap { song ->
                song.charts.filter { it.level == level }.map { ProgressEntry(song, it, player?.record(song.id, it.index)) }
            }
            .sortedByDescending { it.chart.ds }
    }
    val milestones = remember(entries) { Milestones.of(entries) }
    val groups = remember(entries) { entries.groupBy { formatDs(it.chart.ds) } }
    val levelListState = rememberLazyListState()
    LaunchedEffect(Unit) {
        levelListState.scrollToItem((LevelLabels.indexOf(level) - 2).coerceAtLeast(0))
    }

    ListPage(title = "等级完成度", subtitle = "Lv.$level · ${entries.size} 张谱面", showBack = true) {
        item(key = "levels") {
            LazyRow(
                state = levelListState,
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(LevelLabels, key = { it }) { label ->
                    FilterChip(
                        label = label,
                        selected = label == level,
                        onClick = { graph.settings.update { it.copy(lastLevelQuery = label) } },
                    )
                }
            }
        }
        item(key = "milestones-$level") {
            MilestoneCard(milestones, listOf("SSS", "FC", "AP", "FDX"))
        }
        if (entries.isEmpty()) {
            item(key = "empty") { EmptyState("没有 Lv.$level 的谱面", modifier = Modifier.padding(16.dp)) }
        }
        groups.forEach { (ds, list) ->
            progressGroup(
                key = "$level-$ds",
                title = ds,
                subtitle = "${list.count { it.record != null }}/${list.size}",
                entries = list,
                columns = 5,
                showDifficultyBorder = true,
                onOpen = { navigator.push(Route.SongDetail(it.id)) },
            )
        }
        item(key = "legend") {
            Text(
                "彩色边框表示谱面难度，灰色封面表示尚未游玩。",
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
    }
}
