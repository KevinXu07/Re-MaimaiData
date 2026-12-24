package com.kevinxu.remaidata.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.data.remote.MaimaiApi
import com.kevinxu.remaidata.platform.platformName
import com.kevinxu.remaidata.ui.LocalAppVersion
import com.kevinxu.remaidata.ui.components.ListPage
import com.kevinxu.remaidata.ui.components.enterAnimation
import com.kevinxu.remaidata.ui.components.section
import com.kevinxu.remaidata.ui.theme.MaiColors
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class Credit(val title: String, val summary: String, val url: String)

private val Credits = listOf(
    Credit("PaperPig/MaimaiData", "原版 MaimaiData，本应用的前身", "https://github.com/PaperPig/MaimaiData"),
    Credit("Diving-Fish 查分器", "谱面数据、谱面统计与成绩查询", "https://github.com/Diving-Fish/maimaidx-prober"),
    Credit("Yuri-YuzuChaN/maimaiDX", "乐曲别名库", "https://github.com/Yuri-YuzuChaN/maimaiDX"),
    Credit("bakapiano", "传分方案", "https://github.com/bakapiano/maimaidx-prober-updater-android"),
    Credit("compose-miuix-ui", "MiuiX 界面组件库", "https://github.com/compose-miuix-ui/miuix"),
)

@Composable
fun AboutScreen() {
    val uriHandler = LocalUriHandler.current
    ListPage(title = "关于", showBack = true) {
        item(key = "header") {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 28.dp).enterAnimation(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(Brush.sweepGradient(listOf(MiuixTheme.colorScheme.primary, MaiColors.DxGold, MiuixTheme.colorScheme.primary))),
                )
                Spacer(Modifier.height(16.dp))
                Text("MaimaiData", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                Text(
                    "v${LocalAppVersion.current} · $platformName",
                    fontSize = 14.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    "为舞萌DX 玩家打造的曲目与成绩工具",
                    fontSize = 14.sp,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
        }
        section(key = "project", title = "项目") {
            ArrowPreference(title = "GitHub", summary = "KevinXu07/Re-MaimaiData", onClick = { uriHandler.openUri(MaimaiApi.PROJECT_URL) })
            ArrowPreference(title = "问题反馈", summary = "提交 Issue", onClick = { uriHandler.openUri("${MaimaiApi.PROJECT_URL}/issues") })
            ArrowPreference(title = "开源许可", summary = "Apache License 2.0", onClick = { uriHandler.openUri("${MaimaiApi.PROJECT_URL}/blob/master/LICENSE") })
        }
        section(key = "credits", title = "致谢") {
            Credits.forEach { c ->
                ArrowPreference(title = c.title, summary = c.summary, onClick = { uriHandler.openUri(c.url) })
            }
        }
    }
}
