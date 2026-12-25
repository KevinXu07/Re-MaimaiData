package com.kevinxu.remaidata.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.local.Prober
import com.kevinxu.remaidata.data.local.ThemeMode
import com.kevinxu.remaidata.data.remote.DataUpdateInfo
import com.kevinxu.remaidata.ui.LocalAppVersion
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.scores.rememberBest50
import com.kevinxu.remaidata.ui.theme.DarkPalette
import com.kevinxu.remaidata.ui.theme.LightPalette
import com.kevinxu.remaidata.ui.theme.Mai
import com.kevinxu.remaidata.ui.theme.Palette
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.utils.overScrollVertical

@Composable
fun SettingsPage(bottomInset: Dp) {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val toaster = LocalToaster.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val stats by graph.songs.chartStats.collectAsStateWithLifecycle()
    val appVersion = LocalAppVersion.current

    var busy by remember { mutableStateOf<String?>(null) }
    var pendingUpdate by remember { mutableStateOf<DataUpdateInfo?>(null) }
    var leaving by remember { mutableStateOf(false) }

    fun <T> run(id: String, failure: String, block: suspend () -> T, onSuccess: (T) -> Unit) {
        if (busy != null) return
        busy = id
        scope.launch {
            runCatching { block() }
                .onSuccess(onSuccess)
                .onFailure { toaster.show("$failure：${it.message ?: "网络错误"}") }
            busy = null
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding().overScrollVertical(),
        contentPadding = pagePadding(ReadingWidth, bottomInset + 16.dp),
    ) {
        item(key = "title") { PageTitle("设置") }
        item(key = "account") {
            Account(
                name = if (settings.token == null) null else settings.currentAccount?.label ?: settings.currentUser,
                prober = settings.prober,
                rating = rememberBest50()?.total,
                syncedAt = player?.data?.syncedAt,
                onLogin = { navigator.push(Route.Login) },
                onLogout = { leaving = true },
            )
        }
        item(key = "appearance") {
            BlockTitle("外观")
            Block {
                Row(Modifier.fillMaxWidth().selectableGroup().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        ThemeOption(mode, settings.themeMode == mode, Modifier.weight(1f)) { graph.settings.update { it.copy(themeMode = mode) } }
                    }
                }
                LineItem("机台上屏", note = "主页的背景板、姓名框、头像和称号", onClick = { navigator.push(Route.Looks) }) { Chevron() }
            }
        }
        item(key = "search") {
            BlockTitle("搜索")
            Block {
                ToggleItem("匹配别名", settings.searchAliases, { v -> graph.settings.update { it.copy(searchAliases = v) } }, note = "用俗称也能搜到歌")
                ToggleItem("匹配谱师", settings.searchCharter, { v -> graph.settings.update { it.copy(searchCharter = v) } }, note = "用谱师的名字也能搜到歌")
            }
        }
        item(key = "data") {
            BlockTitle("数据")
            Block {
                ActionItem(
                    title = "曲目",
                    note = "${library?.songs?.size ?: 0} 首，版本 ${library?.dataVersion.orEmpty()}",
                    action = "更新",
                    busy = busy == "songs",
                    onClick = {
                        run("songs", "检查失败", { graph.songs.checkDataUpdate() }) { info ->
                            if (info == null) toaster.show("曲目已是最新") else pendingUpdate = info
                        }
                    },
                )
                ActionItem(
                    title = "谱面统计",
                    note = if (stats.isEmpty()) "拟合定数和达成率分布" else "更新于 ${formatDate(settings.chartStatsUpdatedAt)}",
                    action = if (stats.isEmpty()) "下载" else "更新",
                    busy = busy == "stats",
                    onClick = { run("stats", "更新失败", { graph.songs.refreshAnalysisData() }) { toaster.show("谱面统计已更新") } },
                )
            }
        }
        item(key = "app") {
            BlockTitle("应用")
            Block {
                ActionItem(
                    title = "版本",
                    note = appVersion,
                    action = "检查更新",
                    busy = busy == "app",
                    onClick = {
                        run("app", "检查失败", { graph.api.fetchAppUpdateInfo() }) { info ->
                            val remote = info.version
                            if (remote != null && isNewer(remote, appVersion) && !info.url.isNullOrBlank()) {
                                toaster.show("发现新版本 $remote")
                                uriHandler.openUri(info.url)
                            } else {
                                toaster.show("已是最新版本")
                            }
                        }
                    },
                )
                LineItem("关于", onClick = { navigator.push(Route.About) }) { Chevron() }
            }
        }
    }
    DataUpdateDialog(pendingUpdate) { pendingUpdate = null }
    LogoutDialog(leaving, onDismiss = { leaving = false }) {
        leaving = false
        scope.launch { graph.player.logout() }
    }
}

/** Who is signed in, with everything that can be done about it. [name] is null when nobody is. */
@Composable
private fun Account(name: String?, prober: Prober, rating: Int?, syncedAt: Long?, onLogin: () -> Unit, onLogout: () -> Unit) {
    val p = Mai.palette
    if (name == null) {
        Block(Modifier.padding(top = 4.dp)) {
            LineItem("登录查分器", note = "从水鱼或落雪同步成绩", onClick = onLogin) { Chevron() }
        }
        return
    }
    Block(Modifier.padding(top = 4.dp)) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (syncedAt == null) "${prober.label}，还没有同步成绩" else "${prober.label}，${formatTime(syncedAt)} 同步",
                    fontSize = 13.sp,
                    color = p.sub,
                    modifier = Modifier.padding(top = 3.dp),
                )
            }
            if (rating != null) Num("$rating", 26.sp, Modifier.padding(start = 12.dp))
        }
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AccountAction("切换账号", p.ink, onLogin)
            AccountAction("退出登录", p.alert, onLogout)
        }
    }
}

@Composable
private fun RowScope.AccountAction(text: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.weight(1f).height(40.dp).clip(RoundedCornerShape(8.dp)).background(Mai.palette.ink.copy(alpha = 0.08f))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = color) }
}

/** Theme choice drawn as the page it leads to; "follow system" shows half of each. */
@Composable
private fun ThemeOption(mode: ThemeMode, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = Mai.palette
    val ring by animateColorAsState(if (selected) p.ink else p.ink.copy(alpha = 0f), tween(160), label = "themeRing")
    val label by animateColorAsState(if (selected) p.ink else p.sub, tween(160), label = "themeLabel")
    Column(
        modifier.selectable(
            selected = selected,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.RadioButton,
            onClick = onClick,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(
            // The ring stands off the picture, or the dark one would look ringed all the time.
            Modifier.fillMaxWidth().height(72.dp).border(2.dp, ring, RoundedCornerShape(10.dp)).padding(4.dp).clip(RoundedCornerShape(6.dp)),
        ) {
            if (mode != ThemeMode.Dark) miniature(LightPalette)
            if (mode == ThemeMode.Dark) miniature(DarkPalette)
            if (mode == ThemeMode.System) clipRect(left = size.width / 2) { miniature(DarkPalette) }
        }
        Text(mode.label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = label, modifier = Modifier.padding(top = 6.dp))
    }
}

/** A page in small: a title over two blocks. */
private fun DrawScope.miniature(colors: Palette) {
    drawRect(colors.page)
    val left = 12.dp.toPx()
    val corner = CornerRadius(3.dp.toPx())
    drawRoundRect(colors.ink, Offset(left, 12.dp.toPx()), Size(size.width * 0.36f, 6.dp.toPx()), corner)
    for (top in listOf(25.dp, 41.dp)) {
        drawRoundRect(colors.fill, Offset(left, top.toPx()), Size(size.width - left * 2, 12.dp.toPx()), corner)
    }
}

@Composable
private fun LogoutDialog(show: Boolean, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    Question(show, "退出登录", "本机的成绩会删除，重新登录后再同步", onDismiss) {
        QuietButton("取消", onDismiss, Modifier.weight(1f))
        PrimaryButton("退出", onConfirm, Modifier.weight(1f))
    }
}

internal fun isNewer(remote: String, local: String): Boolean {
    val r = remote.split(".").map { it.toIntOrNull() ?: 0 }
    val l = local.split(".").map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(r.size, l.size)) {
        val a = r.getOrElse(i) { 0 }
        val b = l.getOrElse(i) { 0 }
        if (a != b) return a > b
    }
    return false
}

/** Date and time, or only the time if that was today and [shortToday] is set. */
internal fun formatTime(epochMillis: Long, shortToday: Boolean = false): String {
    val zone = TimeZone.currentSystemDefault()
    val t = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(zone)
    fun Int.p() = toString().padStart(2, '0')
    val time = "${t.hour.p()}:${t.minute.p()}"
    return if (shortToday && t.date == Clock.System.todayIn(zone)) time else "${t.month.ordinal + 1}月${t.day}日 $time"
}

private fun formatDate(epochMillis: Long): String {
    val t = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    return "${t.month.ordinal + 1}月${t.day}日"
}
