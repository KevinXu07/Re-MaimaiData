package com.kevinxu.remaidata.ui.home

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.COURSES
import com.kevinxu.remaidata.data.model.GRADES
import com.kevinxu.remaidata.data.model.Look
import com.kevinxu.remaidata.data.model.LookItem
import com.kevinxu.remaidata.data.model.Outfit
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.theme.Mai
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.painterResource
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.utils.overScrollVertical

/** Sets up the upper screen of the home page with anything the game has for it. */
@Composable
fun LooksScreen() {
    var look by rememberSaveable { mutableStateOf(Look.Board) }
    val tabs = @Composable { Look.entries.forEach { Choice(it.label, it == look, { look = it }) } }
    SubPageFrame("机台上屏") {
        if (isWide()) {
            Row(Modifier.fillMaxWidth().weight(1f).padding(pagePadding()).padding(start = PageMargin)) {
                Column(Modifier.weight(1f).padding(top = 8.dp)) {
                    PlayerHeader(Modifier.fillMaxWidth())
                    ChoiceFlow(Modifier.padding(top = 14.dp)) { tabs() }
                }
                key(look) { Looks(look, Modifier.weight(1f), PaddingValues(start = PageMargin, end = PageMargin, top = 8.dp, bottom = subPageBottom())) }
            }
        } else {
            PlayerHeader(Modifier.padding(horizontal = PageMargin).padding(top = 8.dp).fillMaxWidth())
            // Six are a little too wide for a phone.
            val scroll = rememberScrollState()
            LaunchedEffect(look) {
                if (look == Look.entries.last()) scroll.animateScrollTo(scroll.maxValue) else if (look == Look.entries.first()) scroll.animateScrollTo(0)
            }
            Row(
                Modifier.padding(top = 14.dp, bottom = 10.dp).horizontalScroll(scroll).padding(horizontal = PageMargin),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) { tabs() }
            key(look) { Looks(look, Modifier.weight(1f), PaddingValues(start = PageMargin, end = PageMargin, top = 2.dp, bottom = subPageBottom())) }
        }
    }
}

/** What there is for [look], in the order to show it. Asks LXNS for all but the ranks. */
private suspend fun itemsOf(look: Look, load: suspend (Look) -> List<LookItem>): List<LookItem> = when (look) {
    Look.Course -> COURSES.mapIndexed { i, name -> LookItem(i, name) }
    Look.Grade -> GRADES.mapIndexed { i, name -> LookItem(i, name) }
    else -> load(look)
}

@Composable
private fun Looks(look: Look, modifier: Modifier, padding: PaddingValues) {
    val graph = LocalAppGraph.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val game = gameOutfit()
    var attempt by remember { mutableIntStateOf(0) }
    // Null while loading, and a failure if there is no connection.
    val items by produceState<Result<List<LookItem>>?>(null, attempt) {
        value = null
        value = try {
            Result.success(itemsOf(look, graph.player::looks))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    val list = items?.getOrNull()
    if (list == null) {
        Box(modifier.fillMaxSize(), contentAlignment = if (items == null) Alignment.Center else Alignment.TopStart) {
            if (items == null) {
                Ring(26.dp)
            } else {
                EmptyNote("没有加载出来", message = "数据来自落雪，请检查网络。") { PrimaryButton("重试", { attempt++ }, Modifier.width(120.dp)) }
            }
        }
        return
    }
    var query by rememberSaveable { mutableStateOf("") }
    val found = remember(list, query) { query.trim().let { q -> if (q.isEmpty()) list else list.filter { it.name.contains(q, ignoreCase = true) } } }
    val picked = settings.outfit.id(look)
    val pick = { item: LookItem? -> graph.settings.update { it.copy(outfit = it.outfit.with(look, item?.run { LookItem(id, name, color = color) })) } }
    LazyVerticalGrid(
        columns = GridCells.Adaptive(look.cellWidth),
        modifier = modifier.fillMaxSize().overScrollVertical(),
        contentPadding = padding,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Thousands of them, and nothing but text to tell them apart.
        if (look == Look.Title) {
            item(key = "search", span = { GridItemSpan(maxLineSpan) }) { TextInput(query, { query = it }, "搜索称号", Modifier.padding(bottom = 6.dp)) }
        }
        if (query.isBlank()) {
            item(key = "default") {
                val own = if (look == Look.Title) game.title else game.id(look)?.let { LookItem(it) }
                val item = own ?: if (look == Look.Title) Outfit.Default.title!! else LookItem(Outfit.Default.id(look)!!)
                LookCell(look, item, picked == null, if (own != null) "同游戏" else "默认") { pick(null) }
            }
        }
        items(found, key = { it.id }) { item -> LookCell(look, item, picked == item.id) { pick(item) } }
    }
}

private val Look.cellWidth: Dp
    get() = when (this) {
        Look.Board -> 150.dp
        Look.Plate, Look.Title -> 280.dp
        Look.Avatar -> 60.dp
        Look.Course -> 100.dp
        Look.Grade -> 80.dp
    }

/** Width to height, as in the game. */
private val Look.ratio: Float
    get() = when (this) {
        Look.Board -> ScreenRatio
        Look.Plate -> 720f / 116f
        Look.Avatar -> 1f
        Look.Title -> 268f / 25f
        Look.Course -> 94f / 40f
        Look.Grade -> 100f / 60f
    }

/** One to choose. [label] is for the first, which goes back to what would be there without a choice. */
@Composable
private fun LookCell(look: Look, item: LookItem, selected: Boolean, label: String? = null, onClick: () -> Unit) {
    val ink = Mai.palette.ink
    val ring by animateColorAsState(if (selected) ink else ink.copy(alpha = 0f), tween(160), label = "lookRing")
    val picture = look == Look.Board || look == Look.Plate || look == Look.Avatar
    Box(
        Modifier.fillMaxWidth().border(2.dp, ring, RoundedCornerShape(10.dp)).padding(4.dp).clip(RoundedCornerShape(7.dp))
            .background(if (look == Look.Title) Color.Transparent else Mai.palette.fill)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            // Titles and the first one have text of their own.
            .semantics { if (label == null && look != Look.Title) contentDescription = item.name },
    ) {
        val size = Modifier.fillMaxWidth().aspectRatio(look.ratio)
        when {
            picture -> LookPicture(look, item.id, null, size)
            look == Look.Title -> TitleBar(item, size, size = 16.dp)
            else -> Image(painterResource(if (look == Look.Course) courseBadge(item.id) else gradeBadge(item.id)), null, Modifier.padding(6.dp).then(size))
        }
        if (label != null) {
            Text(
                label,
                fontSize = 11.sp,
                color = Color.White,
                maxLines = 1,
                modifier = Modifier.align(Alignment.BottomStart).padding(4.dp).clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 5.dp, vertical = 2.dp),
            )
        }
    }
}
