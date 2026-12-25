package com.kevinxu.remaidata.ui.tools

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.LocalPlatformContext
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.Genre
import com.kevinxu.remaidata.data.model.LevelLabels
import com.kevinxu.remaidata.data.model.PickRules
import com.kevinxu.remaidata.data.model.Record
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.data.model.SongHit
import com.kevinxu.remaidata.data.model.pick
import com.kevinxu.remaidata.ui.components.*
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import com.kevinxu.remaidata.ui.navigation.Route
import com.kevinxu.remaidata.ui.songs.toggle
import com.kevinxu.remaidata.ui.theme.Mai
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign

/** How many different jackets go by. */
private const val DECK = 16

/** How many are in sight on either side of the one in the middle. */
private const val AROUND = 2

/** How many draws to remember, so that songs do not come up again right away. */
private const val MEMORY = 40

/** Jackets per second at full speed. */
private const val SPEED = 16f

/** Seconds until the reel has got there. */
private const val SPIN_UP = 0.45f

/** Seconds it turns at most before it starts to slow down, even if the jacket it waits for has not come. */
private const val PATIENCE = 3.5f

/** Jackets it still passes while it slows down, and how much more gently it does so towards the end. */
private const val COAST = 8f
private const val EASE = 3

/** Milliseconds for the block below the jackets to open up. */
private const val UNFOLD = 460

private val JacketRadius = 10.dp

@Composable
fun RandomPickScreen() {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val toaster = LocalToaster.current
    val context = LocalPlatformContext.current
    val scope = rememberCoroutineScope()
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()

    val rules = settings.pickRules
    val songs = library?.songs.orEmpty()
    val pool = remember(songs, rules) { rules.pool(songs) }

    // Ids of the songs drawn so far, latest last, and which chart of the latest one was meant.
    var drawn by rememberSaveable { mutableStateOf(listOf<Int>()) }
    var chart by rememberSaveable { mutableIntStateOf(0) }
    val latest = remember(library, drawn, chart) {
        drawn.lastOrNull()?.let { library?.byId?.get(it) }?.let { song -> SongHit(song, song.charts.getOrElse(chart) { song.charts.first() }) }
    }
    val reel = remember { Reel() }

    suspend fun deck() = coversAtHand(context, preferred = pool.map { it.song }, others = songs, DECK)

    // Drawn ahead of time, because its jacket can take longer to load than the reel takes to stop.
    var next by remember { mutableStateOf<SongHit?>(null) }
    LaunchedEffect(pool, drawn, reel.rolling) {
        next = null
        if (reel.rolling) return@LaunchedEffect
        // Rules are often changed several at a time.
        if (drawn.isNotEmpty()) delay(600)
        next = pool.pick(drawn)
    }
    val loading = if (reel.rolling) latest?.song else next?.song
    var loaded by remember { mutableStateOf<Int?>(null) }

    fun draw() {
        if (reel.rolling) return
        val hit = next ?: pool.pick(drawn)
        if (hit == null) {
            toaster.show("没有符合条件的谱面")
            return
        }
        drawn = (drawn + hit.song.id).takeLast(MEMORY)
        chart = hit.chart.index
        reel.rolling = true
        scope.launch { reel.roll(deck(), hit.song) { loaded == hit.song.id } }
    }

    // Whether it is up to the player to draw, rather than about to happen by itself.
    var waiting by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (songs.isEmpty()) return@LaunchedEffect
        reel.fill(deck(), latest?.song)
        if (latest == null) {
            // Once the page has slid in.
            delay(420)
            if (pool.isEmpty()) waiting = true else draw()
        }
    }

    // What is told of the draw, which is nothing new until the reel has stopped.
    var shown by remember { mutableStateOf(latest) }
    LaunchedEffect(latest, reel.rolling) { if (!reel.rolling) shown = latest }

    val open = { shown?.let { navigator.push(Route.SongDetail(it.song.id, it.chart.index)) } ?: Unit }
    val covers = @Composable { size: Dp, modifier: Modifier ->
        Box(modifier) {
            // Not to be seen, only to have the jacket loaded.
            if (loading != null) SongCover(loading, Modifier.size(size).graphicsLayer { alpha = 0f }, onSettled = { loaded = loading.id })
            Covers(reel, shown, size, open)
        }
    }
    val result = @Composable { modifier: Modifier ->
        val hint = when {
            !waiting || shown != null -> null
            pool.isEmpty() -> "没有符合条件的谱面"
            else -> "可以抽了"
        }
        // Before the first draw is done there is nothing to tell, so it only opens up then. From there on it stays.
        AnimatedVisibility(
            visible = shown != null || (waiting && !reel.rolling),
            enter = expandVertically(tween(UNFOLD, easing = FastOutSlowInEasing), Alignment.Top) + fadeIn(tween(UNFOLD - 160, delayMillis = 160)),
            exit = shrinkVertically(tween(UNFOLD / 2), Alignment.Top) + fadeOut(tween(UNFOLD / 3)),
        ) { Result(shown, shown?.let { player?.record(it.song.id, it.chart.index) }, reel.rolling, hint, modifier, open) }
    }
    val ruleSheet = @Composable { modifier: Modifier ->
        Rules(rules, modifier) { change ->
            if (change(rules) != rules) graph.settings.update { it.copy(pickRules = change(it.pickRules)) }
        }
    }
    val button = @Composable { modifier: Modifier -> DrawButton(pool.size, first = drawn.isEmpty(), modifier, ::draw) }

    val height = LocalWindowInfo.current.containerDpSize.height
    SubPageFrame("随机选曲") {
        if (isWide()) {
            Row(Modifier.fillMaxWidth().weight(1f).padding(pagePadding(BoardWidth))) {
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.Center) {
                    covers((height - 270.dp).coerceIn(96.dp, 320.dp), Modifier.fadingSides())
                    result(Modifier.padding(top = 14.dp))
                    button(Modifier.padding(top = 12.dp, bottom = subPageBottom() - 12.dp))
                }
                ruleSheet(Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()).padding(bottom = subPageBottom()))
            }
        } else {
            Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
                covers((height * 0.225f).coerceIn(150.dp, 240.dp), Modifier.padding(top = 8.dp))
                result(Modifier.padding(top = 16.dp))
                ruleSheet(Modifier.padding(bottom = 12.dp))
            }
            button(Modifier.padding(top = 8.dp, bottom = subPageBottom() - 12.dp))
        }
    }
}

/** A row of jackets that rolls on to the next one drawn. It only ever gets longer, so whatever is in sight stays. */
@Stable
private class Reel {
    val slots = mutableStateListOf<Song>()

    /** The slot in the middle; between two of them while [rolling]. */
    var position by mutableFloatStateOf(AROUND.toFloat())
        private set
    var rolling by mutableStateOf(false)

    fun fill(deck: List<Song>, middle: Song?) {
        slots.clear()
        extend(deck, AROUND * 2 + 1)
        if (middle != null) slots[AROUND] = middle
    }

    private fun extend(deck: List<Song>, size: Int) {
        while (slots.size < size) slots += deck[slots.size % deck.size]
    }

    /** Gets going with jackets from the [deck], turns until all is [ready], and comes to a stop at [to] without going past it. */
    suspend fun roll(deck: List<Song>, to: Song, ready: () -> Boolean) {
        rolling = true
        try {
            val others = deck.filter { it.id != to.id }.ifEmpty { listOf(to) }
            val start = withFrameNanos { it }
            var last = start
            do {
                val now = withFrameNanos { it }
                val turning = (now - start) / 1e9f
                val speed = SPEED * (turning / SPIN_UP).coerceAtMost(1f).pow(2)
                position += speed * ((now - last) / 1e9f).coerceAtMost(0.05f)
                last = now
                extend(others, (position + COAST).toInt() + AROUND + 3)
            } while (turning < SPIN_UP || (!ready() && turning < PATIENCE))

            // Still out of sight, so nobody sees the jacket there being changed.
            val stop = ceil(position + COAST).toInt()
            slots[stop] = to
            val way = stop - position
            // Just as long as it takes to begin at full speed.
            val seconds = way * EASE / SPEED
            do {
                val time = ((withFrameNanos { it } - last) / 1e9f / seconds).coerceAtMost(1f)
                position = stop - way * (1f - time).pow(EASE)
            } while (time < 1f)
        } finally {
            rolling = false
        }
    }
}

@Composable
private fun Covers(reel: Reel, shown: SongHit?, size: Dp, onOpen: () -> Unit) {
    val middle by remember { derivedStateOf { floor(reel.position).toInt() } }
    // The others step back once the reel stands still.
    val still by animateFloatAsState(if (reel.rolling) 0f else 1f, tween(if (reel.rolling) 160 else 420), label = "reelStill")
    Box(Modifier.fillMaxWidth().height(size).clipToBounds(), contentAlignment = Alignment.Center) {
        for (index in middle - AROUND..middle + AROUND + 1) {
            val song = reel.slots.getOrNull(index) ?: continue
            key(index) {
                SongCover(
                    song,
                    Modifier.size(size).graphicsLayer {
                        val away = index - reel.position
                        val near = abs(away).coerceAtMost(1f)
                        val scale = 1f - 0.2f * near
                        scaleX = scale
                        scaleY = scale
                        // Jackets are smaller off the middle, and have to move up for the gaps to stay the same.
                        val step = this.size.width * 0.8f + 12.dp.toPx()
                        translationX = away.sign * (near * this.size.width * 0.1f) + away * step
                        // Nor does the one in the middle stand out when it has not been drawn.
                        alpha = 1f - near * 0.25f - (if (shown == null) 0.6f - near * 0.25f else near * 0.35f) * still
                    },
                    radius = JacketRadius,
                )
            }
        }
        if (shown != null) {
            Box(
                Modifier.size(size)
                    .graphicsLayer { alpha = still }
                    .border(3.dp, Mai.tone(shown.chart.difficulty).block, RoundedCornerShape(JacketRadius))
                    .then(if (reel.rolling) Modifier else Modifier.clickableNoRipple(onOpen))
                    // Screen readers have the block below, which does the same and has a name.
                    .clearAndSetSemantics {},
            )
        }
    }
}

/** What was drawn. Keeps quiet about it while the reel is [rolling]. [hint] takes its place as long as there is nothing. */
@Composable
private fun Result(shown: SongHit?, record: Record?, rolling: Boolean, hint: String?, modifier: Modifier, onOpen: () -> Unit) {
    val p = Mai.palette
    val told by animateFloatAsState(if (rolling || shown == null) 0f else 1f, tween(if (rolling) 120 else 360), label = "resultTold")
    Box(
        modifier.padding(horizontal = PageMargin).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(p.fill)
            .clickable(enabled = !rolling && shown != null, role = Role.Button, onClick = onOpen)
            .padding(16.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        if (hint != null) Text(hint, fontSize = 15.sp, color = p.sub)
        Row(
            Modifier.graphicsLayer {
                alpha = told
                translationY = (1f - told) * 8.dp.toPx()
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Row { FlexText(shown?.song?.title.orEmpty(), 17.sp, p.ink, FontWeight.Bold) }
                Row(
                    Modifier.padding(top = 7.dp).heightIn(min = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    if (shown != null) {
                        DifficultyTag(formatDs(shown.chart.ds), shown.chart.difficulty)
                        Num(shown.song.type.name, 13.sp, color = p.sub)
                        FlexText(shown.song.artist, 13.sp, p.sub)
                    }
                }
            }
            if (record != null) {
                Column(Modifier.padding(start = 12.dp), horizontalAlignment = Alignment.End) {
                    Achievement(record.achievements, 15.sp)
                    Num(listOfNotNull(record.rank.label, record.comboLabel).joinToString(" "), 12.sp, Modifier.padding(top = 8.dp), color = p.sub)
                }
            }
            Chevron(Modifier.padding(start = 12.dp))
        }
    }
}

/** [onChange] takes a transform of the latest rules, so quick successive edits never overwrite each other. */
@Composable
private fun Rules(rules: PickRules, modifier: Modifier, onChange: ((PickRules) -> PickRules) -> Unit) {
    val levels = rules.levels
    val open = "不限"
    Column(modifier.padding(horizontal = PageMargin)) {
        Rule("难度") { if (rules.difficulties.isEmpty()) Open(open) }
        DifficultyToggles(rules.difficulties, { picked -> onChange { it.copy(difficulties = it.difficulties.toggle(picked)) } })

        Rule("等级", bottom = 0.dp) {
            if (rules.anyLevel) Open(open) else Num(listOf(LevelLabels[levels.first], LevelLabels[levels.last]).distinct().joinToString(" – "), 18.sp)
        }
        RangePicker(
            value = levels.first.toFloat()..levels.last.toFloat(),
            onValueChange = { range -> onChange { it.withLevels(range.start.roundToInt()..range.endInclusive.roundToInt()) } },
            bounds = 0f..LevelLabels.lastIndex.toFloat(),
            label = "等级",
            format = { LevelLabels[it.roundToInt()] },
        )

        Rule("流派", top = 10.dp) { if (rules.genres.isEmpty()) Open(open) }
        ChoiceFlow {
            Genre.entries.filter { it != Genre.UTAGE }.forEach { genre ->
                Choice(genre.label, genre in rules.genres, { onChange { it.copy(genres = it.genres.toggle(genre)) } })
            }
        }
    }
}

@Composable
private fun Rule(title: String, top: Dp = 18.dp, bottom: Dp = 10.dp, value: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = top, bottom = bottom).heightIn(min = 22.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Mai.palette.ink, modifier = Modifier.weight(1f))
        value()
    }
}

@Composable
private fun Open(text: String) = Text(text, fontSize = 14.sp, color = Mai.palette.sub)

/** The button, and how many charts it draws from. */
@Composable
private fun DrawButton(charts: Int, first: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Row(modifier.fillMaxWidth().padding(horizontal = PageMargin), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.widthIn(min = 72.dp).padding(end = 16.dp)) {
            RollingNum("$charts", 22.sp)
            Text("张谱面", fontSize = 12.sp, color = Mai.palette.sub, modifier = Modifier.padding(top = 2.dp))
        }
        PrimaryButton(if (first) "抽一首" else "再抽一首", onClick, Modifier.weight(1f))
    }
}
