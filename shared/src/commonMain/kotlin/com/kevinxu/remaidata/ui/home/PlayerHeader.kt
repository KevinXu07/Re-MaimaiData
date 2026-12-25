package com.kevinxu.remaidata.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.data.model.LookItem
import com.kevinxu.remaidata.data.model.Outfit
import com.kevinxu.remaidata.ui.components.PaneShape
import com.kevinxu.remaidata.ui.scores.rememberBest50

/** What the player shows in the game, as far as the prober knows it. */
@Composable
internal fun gameOutfit(): Outfit {
    val player by LocalAppGraph.current.player.player.collectAsStateWithLifecycle()
    return player?.data?.profile?.outfit ?: Outfit()
}

/** The upper screen of the machine as it looks for this player. Where there is no score yet, the title says why. */
@Composable
internal fun PlayerHeader(modifier: Modifier) {
    val graph = LocalAppGraph.current
    val settings by graph.settings.settings.collectAsStateWithLifecycle()
    val player by graph.player.player.collectAsStateWithLifecycle()
    val syncing by graph.player.syncing.collectAsStateWithLifecycle()
    val best = rememberBest50()
    val signedIn = settings.token != null
    val outfit = settings.outfit.orElse(gameOutfit())
    UpperScreen(
        name = when {
            !signedIn -> "ＧＵＥＳＴ"
            else -> player?.data?.profile?.run { nickname.ifBlank { username } } ?: settings.currentAccount?.label.orEmpty()
        },
        rating = best?.total ?: 0,
        outfit = outfit,
        title = settings.outfit.title ?: when {
            !signedIn -> LookItem(0, "点这里登录查分器")
            best != null -> outfit.title ?: Outfit.Default.title!!
            else -> LookItem(0, if (syncing) "正在同步成绩" else "还没有成绩")
        },
        modifier = modifier.clip(PaneShape),
    )
}
