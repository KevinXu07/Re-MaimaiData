package com.kevinxu.remaidata.ui.scores

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Best50
import com.kevinxu.remaidata.data.model.Record
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.ui.components.AnimatedNumber
import com.kevinxu.remaidata.ui.components.ComboIcon
import com.kevinxu.remaidata.ui.components.EmptyState
import com.kevinxu.remaidata.ui.components.LevelBadge
import com.kevinxu.remaidata.ui.components.ListPage
import com.kevinxu.remaidata.ui.components.LocalToaster
import com.kevinxu.remaidata.ui.components.RankIcon
import com.kevinxu.remaidata.ui.components.SongCover
import com.kevinxu.remaidata.ui.components.enterAnimation
import com.kevinxu.remaidata.ui.components.formatAchievement
import com.kevinxu.remaidata.ui.components.formatDs
import com.kevinxu.remaidata.ui.components.section
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.theme.MaiColors
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.TabRowWithContour
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import kotlin.time.Instant

@Composable
fun ScoresPage(bottomInset: Dp) {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val toaster = LocalToaster.current
    val scope = rememberCoroutineScope()
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()
    val syncing by graph.player.syncing.collectAsStateWithLifecycle()
    val library by graph.songs.library.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }

    if (settings.token == null) {
        ListPage(title = "成绩", bottomInset = bottomInset) {
            item(key = "prompt") {
                Card(Modifier.fillMaxWidth().padding(12.dp)) {
                    EmptyState(
                        title = "连接水鱼查分器",
                        message = "登录 diving-fish.com 账号后，可以查看 B50、谱面成绩和版本 / 等级完成度。",
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        TextButton(
                            text = "登录",
                            onClick = { navigator.push(Route.Login) },
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                            modifier = Modifier.width(200.dp),
                        )
                    }
                }
            }
        }
        return
    }

    val data = player?.data
    val best = remember(data, library) {
        data?.let { d -> Best50.from(d.records) { id -> library?.byId?.get(id)?.isNew } }
    }
    val synced = data?.syncedAt?.let { formatTime(it) }

    ListPage(
        title = "成绩",
        subtitle = listOfNotNull(settings.currentUser, synced?.let { "同步于 $it" }).joinToString(" · "),
        bottomInset = bottomInset,
        isRefreshing = syncing,
        onRefresh = {
            scope.launch {
                graph.player.sync()
                    .onSuccess { toaster.show("成绩已同步") }
                    .onFailure { toaster.show(it.message ?: "同步失败") }
            }
        },
    ) {
        if (data == null || best == null) {
            item(key = "loading") {
                EmptyState(
                    title = if (syncing) "正在同步成绩…" else "还没有成绩数据",
                    message = if (syncing) null else "下拉以同步",
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            item(key = "profile") { ProfileCard(data.profile.nickname.ifBlank { data.profile.username }, data.profile.plate, best, data.records.size) }
            item(key = "tabs") {
                TabRowWithContour(
                    tabs = listOf("旧版本 B35 · ${best.oldTotal}", "新版本 B15 · ${best.newTotal}"),
                    selectedTabIndex = tab,
                    onTabSelected = { tab = it },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            val list = if (tab == 0) best.old else best.new
            if (list.isEmpty()) {
                item(key = "empty-$tab") {
                    EmptyState("这里还没有成绩", modifier = Modifier.fillMaxWidth().animateItem())
                }
            }
            itemsIndexed(list, key = { _, r -> "$tab-${r.songId}-${r.levelIndex}" }) { index, record ->
                RecordRow(
                    rankIndex = index + 1,
                    record = record,
                    song = library?.byId?.get(record.songId),
                    onClick = { navigator.push(Route.SongDetail(record.songId)) },
                    modifier = Modifier
                        .animateItem(placementSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
                        .enterAnimation(index),
                )
            }
        }
        section(key = "account", title = "账号") {
            ArrowPreference(
                title = "切换账号",
                summary = "当前：${settings.currentUser.orEmpty()}",
                onClick = { navigator.push(Route.Login) },
            )
            ArrowPreference(
                title = "退出登录",
                titleColor = top.yukonga.miuix.kmp.basic.BasicComponentDefaults.titleColor(color = MaiColors.Negative),
                onClick = { scope.launch { graph.player.logout() } },
            )
        }
    }
}

/** Rating tier → plate gradient, following the in-game rating colors. */
private fun ratingGradient(rating: Int): List<Color> = when {
    rating >= 15000 -> listOf(Color(0xFFE0457B), Color(0xFFE0741A), Color(0xFF1D9E82), Color(0xFF4565E0))
    rating >= 14500 -> listOf(Color(0xFFB6E6F2), Color(0xFFE9F3FA), Color(0xFF9FD3E6))
    rating >= 14000 -> listOf(Color(0xFFFFD86B), Color(0xFFF4A825))
    rating >= 13000 -> listOf(Color(0xFFD9DEE6), Color(0xFF9BA6B5))
    rating >= 12000 -> listOf(Color(0xFFE0A06B), Color(0xFFA9653A))
    rating >= 10000 -> listOf(Color(0xFFB678F5), Color(0xFF7B3FD1))
    rating >= 7000 -> listOf(Color(0xFFFF7A7A), Color(0xFFE23B4E))
    rating >= 4000 -> listOf(Color(0xFFFFB45E), Color(0xFFF27B1F))
    rating >= 2000 -> listOf(Color(0xFF7EE08A), Color(0xFF2FB15A))
    rating >= 1000 -> listOf(Color(0xFF7CC4FF), Color(0xFF2F80ED))
    else -> listOf(Color(0xFFB8C0CC), Color(0xFF8A94A3))
}

@Composable
private fun ProfileCard(name: String, plate: String, best: Best50, recordCount: Int) {
    val gradient = ratingGradient(best.total)
    // Dark text on the light tiers (platinum, gold, silver, …), white on the saturated ones.
    val content = if (gradient.map { it.luminance() }.average() > 0.42) Color(0xFF1B1F2A) else Color.White
    Box(
        Modifier
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(gradient))
            .padding(20.dp),
    ) {
        Column {
            Text(name, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (plate.isNotBlank()) {
                Text(plate, fontSize = 13.sp, color = content.copy(alpha = 0.85f), maxLines = 1)
            }
            Spacer(Modifier.height(18.dp))
            Text("DX Rating", fontSize = 13.sp, color = content.copy(alpha = 0.85f))
            AnimatedNumber(best.total, fontSize = 44.sp, color = content, durationMillis = 1200)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                ProfileStat("B35", best.oldTotal, content)
                ProfileStat("B15", best.newTotal, content)
                ProfileStat("已游玩谱面", recordCount, content)
            }
        }
    }
}

@Composable
private fun ProfileStat(label: String, value: Int, color: Color) {
    Column {
        AnimatedNumber(value, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = color)
        Text(label, fontSize = 12.sp, color = color.copy(alpha = 0.85f))
    }
}

@Composable
fun RecordRow(
    rankIndex: Int?,
    record: Record,
    song: Song?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        insideMargin = PaddingValues(10.dp),
        pressFeedbackType = PressFeedbackType.Sink,
        showIndication = true,
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (rankIndex != null) {
                Text(
                    text = "$rankIndex",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.width(26.dp),
                )
            }
            if (song != null) {
                SongCover(song, Modifier.size(52.dp), cornerRadius = 12.dp)
            } else {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(MiuixTheme.colorScheme.surfaceContainerHigh))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = song?.title ?: record.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LevelBadge(formatDs(record.ds), record.difficulty)
                    Text(formatAchievement(record.achievements), fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceSecondary)
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${record.rating}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    RankIcon(record.rank, height = 16.dp)
                    ComboIcon(record.fc, size = 18.dp)
                    ComboIcon(record.fs, size = 18.dp)
                }
            }
        }
    }
}

private fun formatTime(epochMillis: Long): String {
    val t = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    fun Int.p() = toString().padStart(2, '0')
    return "${t.month.ordinal + 1}/${t.day} ${t.hour.p()}:${t.minute.p()}"
}
