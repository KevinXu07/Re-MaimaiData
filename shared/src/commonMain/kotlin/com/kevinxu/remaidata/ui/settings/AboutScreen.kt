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
import com.kevinxu.remaidata.ui.components.Block
import com.kevinxu.remaidata.ui.components.BlockTitle
import com.kevinxu.remaidata.ui.components.Chevron
import com.kevinxu.remaidata.ui.components.LineItem
import com.kevinxu.remaidata.ui.components.Num
import com.kevinxu.remaidata.ui.components.PageMargin
import com.kevinxu.remaidata.ui.components.SubPage
import com.kevinxu.remaidata.ui.theme.Mai
import org.jetbrains.compose.resources.painterResource

private data class Credit(val title: String, val note: String, val url: String)

private val Credits = listOf(
    Credit("PaperPig/MaimaiData", "原版应用", "https://github.com/PaperPig/MaimaiData"),
    Credit("Diving-Fish/maimaidx-prober", "谱面数据、统计与成绩", "https://github.com/Diving-Fish/maimaidx-prober"),
    Credit("落雪咖啡屋 maimai DX 查分器", "成绩、机台上屏的收藏品", "https://maimai.lxns.net"),
    Credit("HoshinoStarry/maicard", "机台上屏的布局", "https://github.com/HoshinoStarry/maicard"),
    Credit("bakapiano/maimai-b50-video-template", "Rating 框图片", "https://github.com/bakapiano/maimai-b50-video-template"),
    Credit("DXRating", "谱面配置标签", "https://dxrating.net"),
    Credit("Yuri-YuzuChaN/maimaiDX", "乐曲别名", "https://github.com/Yuri-YuzuChaN/maimaiDX"),
    Credit("bakapiano/maimaidx-prober-updater-android", "传分方案", "https://github.com/bakapiano/maimaidx-prober-updater-android"),
    Credit("compose-miuix-ui/miuix", "界面组件", "https://github.com/compose-miuix-ui/miuix"),
    Credit("EkType/Baloo2", "数字字体，SIL Open Font License 1.1", "https://github.com/EkType/Baloo2"),
)

@Composable
fun AboutScreen() {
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
            BlockTitle("项目", top = 28.dp)
            Block {
                LinkItem("源代码", "KevinXu07/Re-MaimaiData", MaimaiApi.PROJECT_URL)
                LinkItem("反馈问题", null, "${MaimaiApi.PROJECT_URL}/issues")
                LinkItem("许可", "Apache License 2.0", "${MaimaiApi.PROJECT_URL}/blob/master/LICENSE")
            }
        }
        item(key = "credits") {
            BlockTitle("致谢")
            Block { Credits.forEach { LinkItem(it.title, it.note, it.url) } }
        }
    }
}

@Composable
private fun LinkItem(title: String, note: String?, url: String) {
    val uriHandler = LocalUriHandler.current
    LineItem(title, note = note, onClick = { uriHandler.openUri(url) }) { Chevron() }
}
