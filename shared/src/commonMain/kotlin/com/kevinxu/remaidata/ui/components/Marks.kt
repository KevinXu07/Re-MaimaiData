package com.kevinxu.remaidata.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.data.model.Rank
import com.kevinxu.remaidata.data.model.Record
import com.kevinxu.remaidata.resources.Res
import com.kevinxu.remaidata.resources.combo_ap
import com.kevinxu.remaidata.resources.combo_app
import com.kevinxu.remaidata.resources.combo_fc
import com.kevinxu.remaidata.resources.combo_fcp
import com.kevinxu.remaidata.resources.combo_fs
import com.kevinxu.remaidata.resources.combo_fsd
import com.kevinxu.remaidata.resources.combo_fsdp
import com.kevinxu.remaidata.resources.combo_fsp
import com.kevinxu.remaidata.resources.dxstar_1
import com.kevinxu.remaidata.resources.dxstar_2
import com.kevinxu.remaidata.resources.dxstar_3
import com.kevinxu.remaidata.resources.dxstar_4
import com.kevinxu.remaidata.resources.dxstar_5
import com.kevinxu.remaidata.resources.rank_a
import com.kevinxu.remaidata.resources.rank_aa
import com.kevinxu.remaidata.resources.rank_aaa
import com.kevinxu.remaidata.resources.rank_b
import com.kevinxu.remaidata.resources.rank_bb
import com.kevinxu.remaidata.resources.rank_bbb
import com.kevinxu.remaidata.resources.rank_c
import com.kevinxu.remaidata.resources.rank_d
import com.kevinxu.remaidata.resources.rank_s
import com.kevinxu.remaidata.resources.rank_sp
import com.kevinxu.remaidata.resources.rank_ss
import com.kevinxu.remaidata.resources.rank_ssp
import com.kevinxu.remaidata.resources.rank_sss
import com.kevinxu.remaidata.resources.rank_sssp
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/** The game's own picture of a rank, 256 x 120 with the letters in the middle. */
internal val Rank.icon: DrawableResource
    get() = when (this) {
        Rank.SSSP -> Res.drawable.rank_sssp
        Rank.SSS -> Res.drawable.rank_sss
        Rank.SSP -> Res.drawable.rank_ssp
        Rank.SS -> Res.drawable.rank_ss
        Rank.SP -> Res.drawable.rank_sp
        Rank.S -> Res.drawable.rank_s
        Rank.AAA -> Res.drawable.rank_aaa
        Rank.AA -> Res.drawable.rank_aa
        Rank.A -> Res.drawable.rank_a
        Rank.BBB -> Res.drawable.rank_bbb
        Rank.BB -> Res.drawable.rank_bb
        Rank.B -> Res.drawable.rank_b
        Rank.C -> Res.drawable.rank_c
        Rank.D -> Res.drawable.rank_d
    }

/** Width of the letters relative to the height of the picture; the rest of it is empty. */
private val Rank.iconRatio: Float
    get() = when (this) {
        Rank.SSSP -> 238
        Rank.SSS -> 208
        Rank.SSP -> 178
        Rank.SS -> 142
        Rank.SP -> 112
        Rank.S -> 78
        Rank.AAA -> 166
        Rank.AA -> 118
        Rank.A -> 72
        Rank.BBB -> 160
        Rank.BB -> 122
        Rank.B -> 70
        Rank.C -> 66
        Rank.D -> 72
    } / 120f

/** Full combo or all perfect badge. */
internal val Record.comboIcon: DrawableResource?
    get() = when (fc) {
        "fc" -> Res.drawable.combo_fc
        "fcp" -> Res.drawable.combo_fcp
        "ap" -> Res.drawable.combo_ap
        "app" -> Res.drawable.combo_app
        else -> null
    }

/** Full sync badge. A plain "sync" has none. */
internal val Record.syncIcon: DrawableResource?
    get() = when (fs) {
        "fs" -> Res.drawable.combo_fs
        "fsp" -> Res.drawable.combo_fsp
        "fsd" -> Res.drawable.combo_fsd
        "fsdp" -> Res.drawable.combo_fsdp
        else -> null
    }

/** One to five stars for the DX score, 240 x 46 with the stars in the middle: green, orange, then gold. */
private fun starsIcon(stars: Int): DrawableResource = when (stars) {
    1 -> Res.drawable.dxstar_1
    2 -> Res.drawable.dxstar_2
    3 -> Res.drawable.dxstar_3
    4 -> Res.drawable.dxstar_4
    else -> Res.drawable.dxstar_5
}

/** The new mark comes down on the page like a stamp. */
private fun AnimatedContentTransitionScope<*>.stamped(): ContentTransform =
    (fadeIn(tween(200)) + scaleIn(tween(240), initialScale = 1.35f)) togetherWith fadeOut(tween(120)) using SizeTransform(clip = false)

/** The rank alone, as wide as its letters. */
@Composable
fun RankMark(rank: Rank, height: Dp) {
    Image(
        painterResource(rank.icon),
        contentDescription = rank.label,
        modifier = Modifier.size(height * rank.iconRatio, height),
        contentScale = ContentScale.Crop,
    )
}

/** The full combo or all perfect badge alone. Without one its place stays empty, for lists that show them in a column. */
@Composable
fun ComboMark(record: Record, size: Dp) {
    val icon = record.comboIcon
    if (icon == null) Spacer(Modifier.size(size)) else Image(painterResource(icon), contentDescription = record.comboLabel, modifier = Modifier.size(size))
}

/** Rank, combo and sync of a record as the game shows them. Another record stamps its own over them. */
@Composable
fun RecordMarks(record: Record, height: Dp, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = record,
        modifier = modifier,
        transitionSpec = { stamped() },
        contentAlignment = Alignment.CenterEnd,
        contentKey = { Triple(it.rank, it.fc, it.fs) },
        label = "recordMarks",
    ) { shown ->
        Row(
            Modifier.clearAndSetSemantics {
                contentDescription = listOfNotNull(shown.rank.label, shown.comboLabel, shown.syncLabel).joinToString(" ")
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RankMark(shown.rank, height)
            // The badges have an empty rim. Moved by its width, the last one ends where the row does.
            listOfNotNull(shown.comboIcon, shown.syncIcon).forEach { badge ->
                Image(painterResource(badge), contentDescription = null, modifier = Modifier.offset(x = height * 0.08f).size(height))
            }
            if (shown.syncIcon == null) shown.syncLabel?.let { Num(it, 16.sp) }
        }
    }
}

/** Stars of a DX score; nothing for none. */
@Composable
fun DxStars(stars: Int, height: Dp, modifier: Modifier = Modifier) {
    AnimatedContent(
        targetState = stars,
        modifier = modifier,
        transitionSpec = { stamped() },
        contentAlignment = Alignment.CenterStart,
        label = "dxStars",
    ) { shown ->
        if (shown > 0) {
            Image(
                painterResource(starsIcon(shown)),
                contentDescription = "$shown 星",
                modifier = Modifier.size(height * ((47 * shown + 1) / 46f), height),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
