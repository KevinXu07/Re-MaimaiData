package com.kevinxu.remaidata.ui.scores

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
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
import top.yukonga.miuix.kmp.basic.PullToRefresh
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
fun ScoresPage(bottomInset: Dp) {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle()

    if (settings.token == null) {
        EmptyNote(
            title = "登录后查看成绩",
            modifier = Modifier.statusBarsPadding(),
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
        // Words only; the ring in the bottom bar already shows that a sync is running. [color] paints both
        // the circle and the words, and a brush is the one thing in the text style that takes precedence.
        color = Color.Transparent,
        circleSize = 0.dp,
        refreshTexts = listOf("下拉同步", "松开同步", "正在同步", "已同步"),
        refreshTextStyle = TextStyle(Brush.linearGradient(listOf(Mai.palette.sub, Mai.palette.sub)), fontSize = 14.sp),
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
    ) {
        LazyColumn(Modifier.fillMaxSize().overScrollVertical(), contentPadding = PaddingValues(bottom = bottomInset + 8.dp)) {
            val profile = player?.data?.profile
            if (best == null || profile == null) {
                item(key = "empty") { EmptyNote(if (syncing) "正在同步成绩" else "还没有成绩") }
                return@LazyColumn
            }
            item(key = "total") {
                Column(Modifier.padding(horizontal = PageMargin).padding(top = 18.dp, bottom = 10.dp)) {
                    Text(profile.nickname.ifBlank { profile.username }, fontSize = 15.sp, color = Mai.palette.sub, maxLines = 1)
                    CountingNum(best.total, 44.sp, Modifier.padding(top = 2.dp).opticalStart(44.sp))
                }
            }
            stickyHeader(key = "halves") {
                Row(
                    Modifier.fillMaxWidth().background(Mai.palette.page).padding(horizontal = PageMargin).padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Half("旧版本", best.oldTotal, !showNew) { showNew = false }
                    Half("新版本", best.newTotal, showNew) { showNew = true }
                }
            }
            val list = if (showNew) best.new else best.old
            item(key = "floor") { Floor(list, Best50.size(showNew)) }
            itemsIndexed(list, key = { _, r -> "${r.songId}-${r.levelIndex}" }, contentType = { _, _ -> "record" }) { index, record ->
                RecordRow(index + 1, record, library?.byId?.get(record.songId), Modifier.animateItem()) {
                    navigator.push(Route.SongDetail(record.songId, record.levelIndex))
                }
            }
        }
    }
}

/** One of the two lists that make up the total; selecting it shows the list. */
@Composable
private fun RowScope.Half(label: String, total: Int, selected: Boolean, onClick: () -> Unit) {
    val p = Mai.palette
    val color by animateColorAsState(if (selected) p.ink else p.sub, label = "halfText")
    val edge by animateColorAsState(if (selected) p.ink else p.fill, label = "halfEdge")
    Column(
        Modifier.weight(1f).selectable(
            selected = selected,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.Tab,
            onClick = onClick,
        ),
    ) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 15.sp, color = color, modifier = Modifier.weight(1f))
            CountingNum(total, 22.sp, color = color)
        }
        Box(Modifier.fillMaxWidth().height(3.dp).background(edge))
    }
}

/** What a chart has to score to count towards this list. */
@Composable
private fun Floor(list: List<Record>, size: Int) {
    val text = if (list.size < size) "还差 ${size - list.size} 首满 $size 首" else "单曲超过 ${list.last().rating} 可以涨分"
    Text(text, fontSize = 13.sp, color = Mai.palette.sub, modifier = Modifier.padding(horizontal = PageMargin).padding(top = 14.dp, bottom = 6.dp))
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
