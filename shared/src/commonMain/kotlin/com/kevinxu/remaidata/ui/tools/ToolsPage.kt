package com.kevinxu.remaidata.ui.tools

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.ui.components.ListPage
import com.kevinxu.remaidata.ui.components.enterAnimation
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.ConvertFile
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.icon.extended.Layers
import top.yukonga.miuix.kmp.icon.extended.Stopwatch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

private data class Tool(
    val title: String,
    val summary: String,
    val icon: ImageVector,
    val colors: List<Color>,
    val route: Route,
    val needsLogin: Boolean = false,
)

private val Calculators = listOf(
    Tool("Rating 计算", "单曲 Rating 与目标反推", MiuixIcons.Stopwatch, listOf(Color(0xFF7A5CFA), Color(0xFFB07CFF)), Route.RatingCalculator),
    Tool("FiNALE → DX", "旧框成绩换算达成率", MiuixIcons.ConvertFile, listOf(Color(0xFFFF8A3D), Color(0xFFFFB86B)), Route.FinaleConverter),
)

private val Progress = listOf(
    Tool("版本完成度", "按版本查看牌子进度", MiuixIcons.Layers, listOf(Color(0xFF2F80ED), Color(0xFF56CCF2)), Route.VersionProgress, needsLogin = true),
    Tool("等级完成度", "按等级查看定数分布", MiuixIcons.GridView, listOf(Color(0xFF1FB58F), Color(0xFF6FE3B8)), Route.LevelProgress, needsLogin = true),
)

@Composable
fun ToolsPage(bottomInset: Dp) {
    val navigator = LocalNavigator.current
    val graph = LocalAppGraph.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val loggedIn = settings.token != null

    ListPage(title = "工具", bottomInset = bottomInset) {
        item(key = "calc-title") { SmallTitle("计算") }
        item(key = "calc") { ToolRow(Calculators, 0, loggedIn) { navigator.push(it) } }
        item(key = "progress-title") { SmallTitle("完成度") }
        item(key = "progress") { ToolRow(Progress, 2, loggedIn) { navigator.push(if (!loggedIn) Route.Login else it) } }
        if (!loggedIn) {
            item(key = "hint") {
                Text(
                    text = "完成度需要先在「成绩」页登录水鱼查分器",
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ToolRow(tools: List<Tool>, baseIndex: Int, loggedIn: Boolean, onOpen: (Route) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        tools.forEachIndexed { i, tool ->
            ToolTile(
                tool = tool,
                enabled = loggedIn || !tool.needsLogin,
                onClick = { onOpen(tool.route) },
                modifier = Modifier.weight(1f).enterAnimation(baseIndex + i),
            )
        }
    }
}

@Composable
private fun ToolTile(tool: Tool, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    Card(
        modifier = modifier,
        insideMargin = PaddingValues(16.dp),
        pressFeedbackType = PressFeedbackType.Tilt,
        onClick = onClick,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(if (enabled) tool.colors else tool.colors.map { it.copy(alpha = 0.4f) })),
            contentAlignment = Alignment.Center,
        ) {
            Icon(tool.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(14.dp))
        Column {
            Text(tool.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
            Spacer(Modifier.height(2.dp))
            Text(tool.summary, fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, maxLines = 2)
        }
    }
}
