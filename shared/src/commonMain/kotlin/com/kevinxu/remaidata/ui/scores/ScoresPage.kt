package com.kevinxu.remaidata.ui.scores

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Best50
import com.kevinxu.remaidata.data.model.Record
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.theme.Mai
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
fun ScoresPage(bottomInset: Dp) {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle()

    if (settings.token == null) {
        EmptyNote(
            title = "登录后查看成绩",
            modifier = Modifier.statusBarsPadding().padding(pagePadding()),
            message = "Rating、单曲成绩和完成度都来自水鱼查分器。",
        ) { PrimaryButton("登录水鱼", { navigator.push(Route.Login) }, Modifier.width(160.dp)) }
    } else {
        SignedIn(bottomInset)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SignedIn(bottomInset: Dp) {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()
    val syncing by graph.player.syncing.collectAsStateWithLifecycle()
    val best = rememberBest50()
    val sync = rememberSyncAction()
    var showNew by rememberSaveable { mutableStateOf(false) }

    // The launch sync runs silently; only a pull shows the refresh header.
    var pulled by remember { mutableStateOf(false) }
    LaunchedEffect(syncing) { if (!syncing) pulled = false }

    PullToRefresh(
        isRefreshing = pulled,
        onRefresh = {
            pulled = true
            if (!syncing) sync()
        },
        // Words only; the ring next to the total already shows that a sync is running. [color] paints both
        // the circle and the words, and a brush is the one thing in the text style that takes precedence.
        color = Color.Transparent,
        circleSize = 0.dp,
        refreshTexts = listOf("下拉同步", "松开同步", "正在同步", "已同步"),
        refreshTextStyle = TextStyle(Brush.linearGradient(listOf(Mai.palette.sub, Mai.palette.sub)), fontSize = 14.sp),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
    ) {
        val wide = isWide()
        LazyVerticalGrid(
            columns = GridCells.Fixed(rowColumns()),
            modifier = Modifier.fillMaxSize().overScrollVertical(),
            contentPadding = pagePadding(bottom = bottomInset + 8.dp),
        ) {
            val profile = player?.data?.profile
            if (best == null || profile == null) {
                item(key = "empty", span = { GridItemSpan(maxLineSpan) }) { EmptyNote(if (syncing) "正在同步成绩" else "还没有成绩") }
                return@LazyVerticalGrid
            }
            item(key = "total", span = { GridItemSpan(maxLineSpan) }) {
                Row(Modifier.padding(horizontal = PageMargin).padding(top = 18.dp, bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text(profile.nickname.ifBlank { profile.username }, fontSize = 15.sp, color = Mai.palette.sub, maxLines = 1)
                        CountingNum(best.total, 44.sp, Modifier.padding(top = 2.dp).opticalStart(44.sp))
                    }
                    Row(Modifier.padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallButton({ if (!syncing) sync() }) {
                            if (syncing) {
                                Ring(18.dp)
                            } else {
                                Icon(MiuixIcons.Refresh, contentDescription = "同步成绩", modifier = Modifier.size(18.dp), tint = Mai.palette.ink)
                            }
                        }
                        SmallButton({ navigator.push(Route.Best50Picture) }) { Text("B50 图片", fontSize = 14.sp, color = Mai.palette.ink) }
                    }
                }
            }
            val list = if (showNew) best.new else best.old
            val floor = @Composable { modifier: Modifier ->
                Floor(list, Best50.size(showNew), modifier) { navigator.push(Route.Suggestions) }
            }
            stickyHeader(key = "halves") {
                Row(Modifier.fillMaxWidth().background(Mai.palette.page).padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).padding(horizontal = PageMargin), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        TotalTab("旧版本", best.oldTotal, !showNew) { showNew = false }
                        TotalTab("新版本", best.newTotal, showNew) { showNew = true }
                    }
                    if (wide) floor(Modifier.weight(1f))
                }
            }
            if (!wide) item(key = "floor") { floor(Modifier) }
            itemsIndexed(list, key = { _, r -> "${r.songId}-${r.levelIndex}" }, contentType = { _, _ -> "record" }) { index, record ->
                RecordRow(index + 1, record, library?.byId?.get(record.songId), Modifier.animateItem()) {
                    navigator.push(Route.SongDetail(record.songId, record.levelIndex))
                }
            }
        }
    }
}

/** What a chart has to score to count towards this list, and the way to the charts that could. */
@Composable
private fun Floor(list: List<Record>, size: Int, modifier: Modifier, onSuggest: () -> Unit) {
    val text = if (list.size < size) "还差 ${size - list.size} 首满 $size 首" else "单曲超过 ${list.last().rating} 可以涨分"
    Row(
        modifier.fillMaxWidth().clickable(onClick = onSuggest).heightIn(min = 46.dp).padding(horizontal = PageMargin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, fontSize = 13.sp, color = Mai.palette.sub, modifier = Modifier.weight(1f))
        Text("推分建议", fontSize = 14.sp, color = Mai.palette.ink)
        Chevron(Modifier.padding(start = 2.dp))
    }
}

@Composable
private fun RecordRow(position: Int, record: Record, song: Song?, modifier: Modifier, onClick: () -> Unit) {
    val p = Mai.palette
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = PageMargin, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Num("$position", 14.sp, Modifier.width(26.dp), color = p.sub)
        if (song != null) SongCover(song, Modifier.size(52.dp)) else Box(Modifier.size(52.dp).background(p.fill))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row { FlexText(song?.title ?: record.title, 15.sp, p.ink, FontWeight.SemiBold) }
            Spacer(Modifier.height(5.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DifficultyTag(formatDs(record.ds), record.difficulty)
                Achievement(record.achievements, 15.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(horizontalAlignment = Alignment.End) {
            Num("${record.rating}", 22.sp)
            Spacer(Modifier.height(4.dp))
            Num(listOfNotNull(record.rank.label, record.comboLabel).joinToString("  "), 12.sp, color = p.sub)
        }
    }
}
