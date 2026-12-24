package com.kevinxu.remaidata.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.local.ThemeMode
import com.kevinxu.remaidata.data.remote.DataUpdateInfo
import com.kevinxu.remaidata.ui.LocalAppVersion
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.theme.Mai
import kotlin.time.Instant
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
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
        contentPadding = PaddingValues(bottom = bottomInset + 16.dp),
    ) {
        item(key = "title") { PageTitle("设置") }
        item(key = "account") {
            SectionTitle("账号", top = 8.dp)
            if (settings.token == null) {
                LineItem("登录水鱼", onClick = { navigator.push(Route.Login) }) { Chevron() }
            } else {
                LineItem(
                    title = settings.currentUser.orEmpty(),
                    note = player?.data?.syncedAt?.let { "上次同步 ${formatTime(it)}" },
                    onClick = { navigator.push(Route.Login) },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Value("切换")
                        Chevron(Modifier.padding(start = 2.dp))
                    }
                }
                LineItem("退出登录", titleColor = Mai.palette.alert, onClick = { scope.launch { graph.player.logout() } })
            }
        }
        item(key = "appearance") {
            SectionTitle("外观")
            Row(Modifier.padding(horizontal = PageMargin), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ThemeMode.entries.forEach { mode ->
                    Choice(
                        label = mode.label,
                        selected = settings.themeMode == mode,
                        onClick = { graph.settings.update { it.copy(themeMode = mode) } },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        item(key = "search") {
            SectionTitle("搜索时包含")
            ToggleItem("别名", settings.searchAliases, { v -> graph.settings.update { it.copy(searchAliases = v) } })
            ToggleItem("谱师", settings.searchCharter, { v -> graph.settings.update { it.copy(searchCharter = v) } })
        }
        item(key = "data") {
            SectionTitle("数据")
            LineItem(
                title = "更新曲目",
                note = "${library?.songs?.size ?: 0} 首，版本 ${library?.dataVersion.orEmpty()}",
                onClick = {
                    run("songs", "检查失败", { graph.songs.checkDataUpdate() }) { info ->
                        if (info == null) toaster.show("曲目已是最新") else pendingUpdate = info
                    }
                },
            ) { if (busy == "songs") Ring(20.dp) }
            LineItem(
                title = "更新谱面统计",
                note = if (stats.isEmpty()) "还没有下载" else "更新于 ${formatDate(settings.chartStatsUpdatedAt)}",
                onClick = { run("stats", "更新失败", { graph.songs.refreshChartStats(force = true) }) { toaster.show("谱面统计已更新") } },
            ) { if (busy == "stats") Ring(20.dp) }
        }
        item(key = "app") {
            SectionTitle("应用")
            LineItem(
                title = "检查更新",
                note = "当前版本 $appVersion",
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
            ) { if (busy == "app") Ring(20.dp) }
            LineItem("关于", onClick = { navigator.push(Route.About) }) { Chevron() }
        }
    }
    DataUpdateDialog(pendingUpdate) { pendingUpdate = null }
}

@Composable
private fun Value(text: String) {
    Text(text, fontSize = 15.sp, color = Mai.palette.sub)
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

private fun formatTime(epochMillis: Long): String {
    val t = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    fun Int.p() = toString().padStart(2, '0')
    return "${t.month.ordinal + 1}月${t.day}日 ${t.hour.p()}:${t.minute.p()}"
}

private fun formatDate(epochMillis: Long): String {
    val t = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    return "${t.month.ordinal + 1}月${t.day}日"
}
