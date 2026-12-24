package com.kevinxu.remaidata.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.data.remote.MaimaiApi
import com.kevinxu.remaidata.resources.Res
import com.kevinxu.remaidata.resources.app_icon
import com.kevinxu.remaidata.ui.LocalAppVersion
import com.kevinxu.remaidata.ui.components.LineItem
import com.kevinxu.remaidata.ui.components.Num
import com.kevinxu.remaidata.ui.components.PageMargin
import com.kevinxu.remaidata.ui.components.SectionTitle
import com.kevinxu.remaidata.ui.components.SubPage
import com.kevinxu.remaidata.ui.theme.Mai
import org.jetbrains.compose.resources.painterResource

private data class Credit(val title: String, val note: String, val url: String)

private val Credits = listOf(
    Credit("PaperPig/MaimaiData", "原版应用", "https://github.com/PaperPig/MaimaiData"),
    Credit("Diving-Fish/maimaidx-prober", "谱面数据、统计与成绩", "https://github.com/Diving-Fish/maimaidx-prober"),
    Credit("Yuri-YuzuChaN/maimaiDX", "乐曲别名", "https://github.com/Yuri-YuzuChaN/maimaiDX"),
    Credit("bakapiano/maimaidx-prober-updater-android", "传分方案", "https://github.com/bakapiano/maimaidx-prober-updater-android"),
    Credit("compose-miuix-ui/miuix", "界面组件", "https://github.com/compose-miuix-ui/miuix"),
    Credit("EkType/Baloo2", "数字字体，SIL Open Font License 1.1", "https://github.com/EkType/Baloo2"),
)

@Composable
fun AboutScreen() {
    val uriHandler = LocalUriHandler.current
    SubPage("关于") {
        item(key = "header") {
            Row(Modifier.padding(horizontal = PageMargin).padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(Res.drawable.app_icon), contentDescription = null, modifier = Modifier.size(64.dp))
                Spacer(Modifier.width(16.dp))
                Column {
                    Num("MaimaiData", 26.sp)
                    Num(LocalAppVersion.current, 16.sp, Modifier.padding(top = 4.dp), color = Mai.palette.sub)
                }
            }
        }
        item(key = "project") {
            SectionTitle("项目")
            LineItem("源代码", note = "KevinXu07/Re-MaimaiData", onClick = { uriHandler.openUri(MaimaiApi.PROJECT_URL) })
            LineItem("反馈问题", onClick = { uriHandler.openUri("${MaimaiApi.PROJECT_URL}/issues") })
            LineItem("许可", note = "Apache License 2.0", onClick = { uriHandler.openUri("${MaimaiApi.PROJECT_URL}/blob/master/LICENSE") })
        }
        item(key = "credits") {
            SectionTitle("致谢")
            Credits.forEach { c -> LineItem(c.title, note = c.note, onClick = { uriHandler.openUri(c.url) }) }
        }
    }
}
