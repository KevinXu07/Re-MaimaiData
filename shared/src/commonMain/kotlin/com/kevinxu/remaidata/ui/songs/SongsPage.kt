package com.kevinxu.remaidata.ui.songs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.ui.components.ChipFlow
import com.kevinxu.remaidata.ui.components.EmptyState
import com.kevinxu.remaidata.ui.components.FilterChip
import com.kevinxu.remaidata.ui.components.GenreDot
import com.kevinxu.remaidata.ui.components.LevelBadge
import com.kevinxu.remaidata.ui.components.ListPage
import com.kevinxu.remaidata.ui.components.SongCover
import com.kevinxu.remaidata.ui.components.clickableNoRipple
import com.kevinxu.remaidata.ui.components.TypeIcon
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.theme.MaiColors
import top.yukonga.miuix.kmp.basic.Badge
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.InputField
import top.yukonga.miuix.kmp.basic.SearchBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.FavoritesFill
import top.yukonga.miuix.kmp.icon.extended.Filter
import top.yukonga.miuix.kmp.icon.extended.Search
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@Composable
fun SongsPage(bottomInset: Dp, state: SongBrowserState) {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    var searchExpanded by rememberSaveable { mutableStateOf(false) }

    val songs = library?.songs.orEmpty()
    val options = SearchOptions(settings.searchAliases, settings.searchCharter)
    val results = remember(songs, state.query, state.filter, settings.favorites, options) {
        filterSongs(songs, state.query, state.filter, settings.favorites, options)
    }
    val listState = rememberLazyListState()
    // A keyed list follows its first visible item when reordered; a new query or filter should start at the top.
    val criteria = state.query to state.filter
    val shownCriteria = remember { mutableListOf(criteria) }
    SideEffect {
        if (shownCriteria[0] != criteria) {
            shownCriteria[0] = criteria
            listState.requestScrollToItem(0)
        }
    }

    fun openSong(song: Song) {
        if (state.query.isNotBlank()) graph.settings.pushSearchHistory(state.query)
        focusManager.clearFocus()
        navigator.push(Route.SongDetail(song.id))
    }

    ListPage(
        title = "曲库",
        subtitle = "${results.size} / ${songs.size} 首 · 数据 ${library?.dataVersion.orEmpty()}",
        bottomInset = bottomInset,
        listState = listState,
        actions = {
            FilterButton(activeCount = state.filter.activeCount, onClick = { state.showFilter = true })
        },
        barBottomContent = {
            SearchBar(
                modifier = Modifier.padding(bottom = 6.dp),
                expanded = searchExpanded,
                onExpandedChange = { searchExpanded = it },
                inputField = {
                    InputField(
                        query = state.query,
                        onQueryChange = { state.query = it },
                        onSearch = {
                            graph.settings.pushSearchHistory(it)
                            focusManager.clearFocus()
                        },
                        expanded = searchExpanded,
                        onExpandedChange = { searchExpanded = it },
                        label = "搜索标题、别名、曲师或 ID",
                        leadingIcon = {
                            Icon(
                                imageVector = MiuixIcons.Search,
                                contentDescription = null,
                                modifier = Modifier.padding(start = 12.dp, end = 8.dp).size(20.dp),
                                tint = MiuixTheme.colorScheme.onSurfaceContainerHigh,
                            )
                        },
                    )
                },
                outsideEndAction = {
                    Text(
                        text = "取消",
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(end = 16.dp)
                            .clickableNoRipple {
                                state.query = ""
                                searchExpanded = false
                                focusManager.clearFocus()
                            }
                            .padding(vertical = 8.dp),
                    )
                },
            ) {
                AnimatedVisibility(visible = state.query.isBlank()) {
                    SearchHistory(
                        history = settings.searchHistory,
                        onPick = { state.query = it },
                        onClear = { graph.settings.clearSearchHistory() },
                    )
                }
            }
        },
        overlay = {
            FilterSheet(
                show = state.showFilter,
                filter = state.filter,
                onChange = { transform -> state.filter = transform(state.filter) },
                onDismiss = { state.showFilter = false },
            )
        },
    ) {
        if (results.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    title = if (songs.isEmpty()) "曲库为空" else "没有找到匹配的乐曲",
                    message = if (state.filter.activeCount > 0) "试试放宽筛选条件" else "换个关键词试试",
                    modifier = Modifier.fillMaxWidth().animateItem(),
                )
            }
        }
        items(results, key = { it.id }, contentType = { "song" }) { song ->
            SongRow(
                song = song,
                isFavorite = song.id in settings.favorites,
                onClick = { openSong(song) },
                modifier = Modifier.animateItem(
                    fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    placementSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
                    fadeOutSpec = spring(stiffness = Spring.StiffnessMedium),
                ),
            )
        }
    }
}

@Composable
private fun FilterButton(activeCount: Int, onClick: () -> Unit) {
    Box(modifier = Modifier.padding(end = 16.dp)) {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = MiuixIcons.Filter,
                contentDescription = "筛选",
                tint = MiuixTheme.colorScheme.onBackground,
            )
        }
        AnimatedVisibility(
            visible = activeCount > 0,
            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.TopEnd),
        ) {
            Badge { Text(activeCount.toString(), fontSize = 10.sp) }
        }
    }
}

@Composable
private fun SearchHistory(history: List<String>, onPick: (String) -> Unit, onClear: () -> Unit) {
    if (history.isEmpty()) {
        Text(
            text = "暂无搜索记录",
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
        )
        return
    }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "最近搜索",
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onClear) {
                Icon(
                    imageVector = MiuixIcons.Delete,
                    contentDescription = "清空",
                    modifier = Modifier.size(18.dp),
                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        ChipFlow(Modifier.padding(bottom = 12.dp)) {
            history.forEach { FilterChip(label = it, selected = false, onClick = { onPick(it) }) }
        }
    }
}

@Composable
fun SongRow(
    song: Song,
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
        insideMargin = androidx.compose.foundation.layout.PaddingValues(10.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SongCover(song = song, modifier = Modifier.size(64.dp), cornerRadius = 14.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = song.title,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (isFavorite) {
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = MiuixIcons.FavoritesFill,
                            contentDescription = "已收藏",
                            modifier = Modifier.size(14.dp),
                            tint = MaiColors.Negative,
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    GenreDot(MaiColors.genre(song.genre))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = song.artist,
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TypeIcon(song.type)
                    if (song.isUtage) {
                        song.charts.firstOrNull()?.let { LevelBadge("${song.utageKanji ?: "宴"} ${it.level}", it.difficulty) }
                    } else {
                        song.charts.forEach { chart -> LevelBadge(chart.level, chart.difficulty) }
                    }
                }
            }
        }
    }
}
