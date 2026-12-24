package com.kevinxu.remaidata.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.local.AccentPalette
import com.kevinxu.remaidata.data.local.ThemeMode
import com.kevinxu.remaidata.data.remote.DataUpdateInfo
import com.kevinxu.remaidata.platform.platformName
import com.kevinxu.remaidata.ui.LocalAppVersion
import com.kevinxu.remaidata.ui.components.ListPage
import com.kevinxu.remaidata.ui.components.LocalToaster
import com.kevinxu.remaidata.ui.components.clickableNoRipple
import com.kevinxu.remaidata.ui.components.section
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.OverlayDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.time.Instant

@Composable
fun SettingsPage(bottomInset: Dp) {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val toaster = LocalToaster.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val stats by graph.songs.chartStats.collectAsStateWithLifecycle()
    val appVersion = LocalAppVersion.current

    var checkingData by remember { mutableStateOf(false) }
    var refreshingStats by remember { mutableStateOf(false) }
    var checkingApp by remember { mutableStateOf(false) }
    var pendingUpdate by remember { mutableStateOf<DataUpdateInfo?>(null) }

    val palettes = AccentPalette.entries.filter { it != AccentPalette.Wallpaper || platformName == "Android" }

    ListPage(
        title = "设置",
        bottomInset = bottomInset,
        overlay = { DataUpdateDialog(pendingUpdate) { pendingUpdate = null } },
    ) {
        section(key = "appearance", title = "外观") {
            OverlayDropdownPreference(
                title = "深色模式",
                items = ThemeMode.entries.map { it.label },
                selectedIndex = settings.themeMode.ordinal,
                onSelectedIndexChange = { i -> graph.settings.update { it.copy(themeMode = ThemeMode.entries[i]) } },
            )
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("主题色", fontSize = 16.sp, color = MiuixTheme.colorScheme.onSurface)
                Text(
                    settings.accent.label,
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                    items(palettes, key = { it.name }) { palette ->
                        AccentSwatch(palette, selected = palette == settings.accent) {
                            graph.settings.update { it.copy(accent = palette) }
                        }
                    }
                }
            }
        }

        section(key = "search", title = "搜索") {
            SwitchPreference(
                checked = settings.searchAliases,
                onCheckedChange = { v -> graph.settings.update { it.copy(searchAliases = v) } },
                title = "搜索别名",
                summary = "按社区别名匹配乐曲",
            )
            SwitchPreference(
                checked = settings.searchCharter,
                onCheckedChange = { v -> graph.settings.update { it.copy(searchCharter = v) } },
                title = "搜索谱师",
                summary = "按谱面作者匹配乐曲",
            )
        }

        section(key = "data", title = "数据") {
            ArrowPreference(
                title = "曲目数据",
                summary = if (checkingData) "正在检查…" else "版本 ${library?.dataVersion.orEmpty()} · ${library?.songs?.size ?: 0} 首 · 点按检查更新",
                onClick = {
                    if (checkingData) return@ArrowPreference
                    checkingData = true
                    scope.launch {
                        runCatching { graph.songs.checkDataUpdate() }
                            .onSuccess { info -> if (info == null) toaster.show("已是最新数据") else pendingUpdate = info }
                            .onFailure { toaster.show("检查失败：${it.message ?: "网络错误"}") }
                        checkingData = false
                    }
                },
            )
            ArrowPreference(
                title = "谱面统计",
                summary = when {
                    refreshingStats -> "正在更新…"
                    stats.isEmpty() -> "尚未下载 · 点按更新"
                    else -> "更新于 ${formatDate(settings.chartStatsUpdatedAt)} · 点按刷新"
                },
                onClick = {
                    if (refreshingStats) return@ArrowPreference
                    refreshingStats = true
                    scope.launch {
                        runCatching { graph.songs.refreshChartStats(force = true) }
                            .onSuccess { toaster.show("谱面统计已更新") }
                            .onFailure { toaster.show("更新失败：${it.message ?: "网络错误"}") }
                        refreshingStats = false
                    }
                },
            )
        }

        section(key = "about", title = "关于") {
            ArrowPreference(
                title = "检查应用更新",
                summary = if (checkingApp) "正在检查…" else "当前版本 $appVersion",
                onClick = {
                    if (checkingApp) return@ArrowPreference
                    checkingApp = true
                    scope.launch {
                        runCatching { graph.api.fetchAppUpdateInfo() }
                            .onSuccess { info ->
                                val remote = info.version
                                if (remote != null && isNewer(remote, appVersion) && !info.url.isNullOrBlank()) {
                                    toaster.show("发现新版本 $remote")
                                    uriHandler.openUri(info.url)
                                } else {
                                    toaster.show("已是最新版本")
                                }
                            }
                            .onFailure { toaster.show("检查失败：${it.message ?: "网络错误"}") }
                        checkingApp = false
                    }
                },
            )
            ArrowPreference(
                title = "关于 MaimaiData",
                summary = "开源许可、致谢与反馈",
                onClick = { navigator.push(Route.About) },
            )
        }
    }
}

@Composable
private fun AccentSwatch(palette: AccentPalette, selected: Boolean, onClick: () -> Unit) {
    val isSelected = selected
    val ring by animateColorAsState(if (selected) MiuixTheme.colorScheme.onSurface else Color.Transparent, label = "swatchRing")
    val inner by animateDpAsState(
        if (selected) 30.dp else 36.dp,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "swatchSize",
    )
    val brush = when (palette) {
        AccentPalette.Wallpaper -> Brush.sweepGradient(listOf(Color(0xFFFF6FA8), Color(0xFFFFC93C), Color(0xFF5BE3B4), Color(0xFF6C8CFF), Color(0xFFFF6FA8)))
        AccentPalette.Classic -> Brush.linearGradient(listOf(Color(0xFF3482FF), Color(0xFF3482FF)))
        else -> Brush.linearGradient(listOf(Color(palette.argb!!), Color(palette.argb).copy(alpha = 0.7f)))
    }
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .border(2.dp, ring, CircleShape)
            .clickableNoRipple(onClick)
            .semantics {
                contentDescription = palette.label
                this.selected = isSelected
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(inner).clip(CircleShape).background(brush))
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

private fun formatDate(epochMillis: Long): String {
    if (epochMillis <= 0) return "-"
    val t = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.currentSystemDefault())
    return "${t.year}/${t.month.ordinal + 1}/${t.day}"
}
