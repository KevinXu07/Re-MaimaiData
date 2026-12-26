package com.kevinxu.remaidata.ui.songs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.Record
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.components.ownSwipes
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.theme.Mai
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.FavoritesFill
import top.yukonga.miuix.kmp.icon.extended.Filter
import top.yukonga.miuix.kmp.utils.overScrollVertical

private val LensTabs = SongFilter.Lenses.map { DifficultyTab(it) }

@Composable
fun SongsPage(bottomInset: Dp, state: SongBrowserState) {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val focusManager = LocalFocusManager.current
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()
    val settings by graph.settings.settings.collectAsStateWithLifecycle()

    val songs = library?.songs.orEmpty()
    val filter = if (player == null) state.filter.withoutScores() else state.filter
    val options = SearchOptions(settings.searchAliases, settings.searchCharter)
    val hits = remember(songs, state.query, filter, settings.favorites, options, player) {
        filterSongs(songs, state.query, filter, settings.favorites, options) { song, chart -> player?.record(song.id, chart.index) }
    }

    val shelves = remember(hits, filter.sort) { hits.shelves(filter.sort)?.takeIf { it.isNotEmpty() } }

    val listState = rememberLazyGridState()
    // A keyed list follows its first visible row when reordered. New criteria should start at the top, but
    // switching the difficulty in view should stay with the same song as long as it's still listed.
    val criteria = state.query to filter
    val shown = remember { mutableListOf(criteria) }
    SideEffect {
        val before = shown[0]
        if (before == criteria) return@SideEffect
        shown[0] = criteria
        val onlyLensChanged = before.first == criteria.first && before.second.copy(lens = filter.lens) == filter
        val top = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.key
        if (!onlyLensChanged || filter.looksAtCharts || hits.none { it.song.id == top }) listState.requestScrollToItem(0)
    }

    val searchFocus = remember { MutableInteractionSource() }
    val searching by searchFocus.collectIsFocusedAsState()

    val search = @Composable { modifier: Modifier ->
        Row(modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            TextInput(
                value = state.query,
                onValueChange = { state.query = it },
                placeholder = "曲名、别名、曲师、ID",
                modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    graph.settings.pushSearchHistory(state.query)
                    focusManager.clearFocus()
                }),
                interactionSource = searchFocus,
                trailing = { Num("${hits.size}", 15.sp, Modifier.padding(end = 8.dp), color = Mai.palette.sub) },
            )
            Spacer(Modifier.width(8.dp))
            FilterButton(filter.conditions.size) {
                focusManager.clearFocus()
                state.showFilter = true
            }
            AnimatedVisibility(
                visible = searching || state.query.isNotEmpty(),
                enter = expandHorizontally() + fadeIn(),
                exit = shrinkHorizontally() + fadeOut(),
            ) {
                TextAction("取消", {
                    state.query = ""
                    focusManager.clearFocus()
                }, Modifier.padding(start = 16.dp))
            }
        }
    }
    val lenses = @Composable { modifier: Modifier ->
        DifficultyTabs(
            tabs = LensTabs,
            selected = SongFilter.Lenses.indexOf(filter.lens),
            onSelect = { state.filter = state.filter.copy(lens = SongFilter.Lenses[it]) },
            modifier = modifier,
        )
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().dismissKeyboardOnTap()) {
        if (isWide()) {
            Row(Modifier.padding(pagePadding()), verticalAlignment = Alignment.CenterVertically) {
                search(Modifier.weight(1f).padding(start = PageMargin))
                lenses(Modifier.weight(1f))
            }
        } else {
            search(Modifier.padding(pagePadding()).padding(horizontal = PageMargin))
            lenses(Modifier.padding(pagePadding()))
        }
        Conditions(filter.conditions) { state.filter = it.lift(state.filter) }
        if (searching && state.query.isEmpty() && settings.searchHistory.isNotEmpty()) {
            SearchHistory(settings.searchHistory, onPick = { state.query = it }, onClear = { graph.settings.clearSearchHistory() })
            return@Column
        }
        ShelfBar(shelves, listState)
        LazyVerticalGrid(
            columns = GridCells.Fixed(rowColumns()),
            state = listState,
            modifier = Modifier.fillMaxWidth().weight(1f).fadingTop().overScrollVertical(),
            // At rest the first row is clear of where the list fades.
            contentPadding = pagePadding(top = 10.dp, bottom = bottomInset + 8.dp),
        ) {
            if (hits.isEmpty()) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                    EmptyNote("没有找到乐曲", Modifier.animateItem()) {
                        if (filter.narrows) QuietButton("清除筛选", { state.filter = SongFilter(lens = filter.lens) }, Modifier.width(140.dp))
                    }
                }
            }
            val rows = { songs: List<FoundSong> ->
                items(songs, key = { it.song.id }, contentType = { "song" }) { hit ->
                    SongRow(
                        hit = hit,
                        lens = filter.lens,
                        record = player?.record(hit.song.id, hit.chart.index),
                        isFavorite = hit.song.id in settings.favorites,
                        onClick = {
                            if (state.query.isNotBlank()) graph.settings.pushSearchHistory(state.query)
                            focusManager.clearFocus()
                            navigator.push(Route.SongDetail(hit.song.id, hit.chart.index))
                        },
                        modifier = settling(),
                    )
                }
            }
            if (shelves == null) rows(hits)
            shelves?.forEachIndexed { index, shelf ->
                // The bar above the list names the first one.
                if (index > 0) {
                    val key = "shelf ${shelf.label}"
                    item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = "shelf") {
                        Row(
                            settling().graphicsLayer { alpha = listState.headingAlpha(key, 28.dp.toPx()) }
                                .padding(horizontal = PageMargin).padding(top = 16.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Num(shelf.label, ShelfSize)
                            ShelfCount(shelf)
                        }
                    }
                }
                rows(shelf.songs)
            }
        }
    }
}

/** Rows glide to their places when the list changes. */
@Composable
private fun LazyGridItemScope.settling(): Modifier = Modifier.animateItem(
    fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
    placementSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
    fadeOutSpec = spring(stiffness = Spring.StiffnessMedium),
)

/** What the list is narrowed down and ordered by. A tap lifts it. */
@Composable
private fun Conditions(conditions: List<Condition>, onLift: (Condition) -> Unit) {
    val p = Mai.palette
    val direction = LocalLayoutDirection.current
    val sides = pagePadding()
    AnimatedVisibility(conditions.isNotEmpty(), enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        LazyRow(
            Modifier.fillMaxWidth().padding(top = 10.dp).ownSwipes(),
            contentPadding = PaddingValues(
                start = sides.calculateStartPadding(direction) + PageMargin,
                end = sides.calculateEndPadding(direction) + PageMargin,
            ),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(conditions, key = { it.label }) { condition ->
                Row(
                    Modifier.animateItem().height(32.dp).clip(RoundedCornerShape(6.dp)).background(p.fill)
                        .clickable(onClickLabel = "去掉", role = Role.Button) { onLift(condition) }
                        .padding(start = 11.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(condition.label, fontSize = 13.sp, color = p.ink, maxLines = 1)
                    Icon(MiuixIcons.Close, contentDescription = null, modifier = Modifier.padding(start = 5.dp).size(12.dp), tint = p.sub)
                }
            }
        }
    }
}

private val ShelfSize = 20.sp

@Composable
private fun ShelfCount(shelf: Shelf) {
    Text("${shelf.songs.size} 首", fontSize = 13.sp, color = Mai.palette.sub, modifier = Modifier.padding(start = 8.dp))
}

/** The heading of a shelf is gone when it gets to the top, where the [ShelfBar] takes it over. */
private fun LazyGridState.headingAlpha(key: String, over: Float): Float {
    val heading = layoutInfo.visibleItemsInfo.firstOrNull { it.key == key } ?: return 1f
    return (heading.offset.y / over).coerceIn(0f, 1f)
}

/** Names the shelf at the top of the list. The next one takes over as soon as its own heading gets there. */
@Composable
private fun ShelfBar(shelves: List<Shelf>?, listState: LazyGridState) {
    // On its way out the bar still shows what it had.
    var last by remember { mutableStateOf(shelves) }
    if (shelves != null) SideEffect { last = shelves }
    val named = shelves ?: last.orEmpty()
    val current by remember(named) {
        // Where in the list the headings are; the first shelf has none.
        val headings = named.dropLast(1).runningFold(-1) { heading, shelf -> heading + shelf.songs.size + 1 }.drop(1)
        derivedStateOf { headings.count { it <= listState.firstVisibleItemIndex } }
    }
    AnimatedVisibility(shelves != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        val shelf = named.getOrNull(current) ?: return@AnimatedVisibility
        Row(Modifier.fillMaxWidth().padding(pagePadding()).padding(horizontal = PageMargin).padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            RollingNum(shelf.label, ShelfSize)
            ShelfCount(shelf)
        }
    }
}

/** Solid while there are conditions on the list, with their number. */
@Composable
private fun FilterButton(activeCount: Int, onClick: () -> Unit) {
    val active = activeCount > 0
    val color = if (active) Mai.palette.page else Mai.palette.ink
    SmallButton(onClick, active = active, height = 46.dp) {
        Icon(MiuixIcons.Filter, contentDescription = "筛选", modifier = Modifier.size(22.dp), tint = color)
        if (active) Num("$activeCount", 17.sp, color = color)
    }
}

@Composable
private fun SearchHistory(history: List<String>, onPick: (String) -> Unit, onClear: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(pagePadding()).padding(top = 4.dp)) {
        history.take(8).forEach { word ->
            Text(
                word,
                fontSize = 16.sp,
                color = Mai.palette.ink,
                maxLines = 1,
                modifier = Modifier.fillMaxWidth().clickable { onPick(word) }.padding(horizontal = PageMargin, vertical = 12.dp),
            )
        }
        TextAction("清空记录", onClear, Modifier.padding(horizontal = PageMargin), color = Mai.palette.sub)
    }
}

@Composable
private fun SongRow(hit: FoundSong, lens: Difficulty, record: Record?, isFavorite: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val (song, chart, by) = hit
    val p = Mai.palette
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = PageMargin, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SongCover(song, Modifier.size(60.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    FlexText(song.title, 16.sp, p.ink, FontWeight.SemiBold)
                    if (isFavorite) Icon(MiuixIcons.FavoritesFill, contentDescription = "已收藏", Modifier.size(13.dp), tint = p.alert)
                }
                Spacer(Modifier.width(12.dp))
                RollingNum(
                    text = chart.constantLabel,
                    size = 22.sp,
                    // Rows that fall back to another difficulty say so by color.
                    color = if (chart.difficulty == lens) p.ink else Mai.tone(chart.difficulty).text,
                )
            }
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TypeMark(song.type)
                    if (by == null) {
                        FlexText(song.artist, 13.sp, p.sub)
                    } else {
                        Text(by.label, fontSize = 13.sp, color = p.sub, maxLines = 1)
                        FlexText(by.text, 13.sp, p.ink)
                    }
                }
                if (record != null) Result(record)
            }
        }
    }
}

/** Rank, badge and achievement, each below those of the row above. */
@Composable
private fun Result(record: Record) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.width(10.dp))
        RankMark(record.rank, 20.dp)
        ComboMark(record, 20.dp)
        // Wide enough for 100 %.
        val width = with(LocalDensity.current) { 71.sp.toDp() }
        Box(Modifier.widthIn(min = width), contentAlignment = Alignment.CenterEnd) { Achievement(record.achievements, 13.sp, color = Mai.palette.sub) }
    }
}
