package com.kevinxu.remaidata.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.rememberAsyncImagePainter
import com.kevinxu.remaidata.data.model.ChartType
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.GameVersion
import com.kevinxu.remaidata.data.model.Rank
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.resources.Res
import com.kevinxu.remaidata.resources.combo_ap
import com.kevinxu.remaidata.resources.combo_app
import com.kevinxu.remaidata.resources.combo_fc
import com.kevinxu.remaidata.resources.combo_fcp
import com.kevinxu.remaidata.resources.combo_fs
import com.kevinxu.remaidata.resources.combo_fsd
import com.kevinxu.remaidata.resources.combo_fsdp
import com.kevinxu.remaidata.resources.combo_fsp
import com.kevinxu.remaidata.resources.jacket_placeholder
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
import com.kevinxu.remaidata.resources.type_dx
import com.kevinxu.remaidata.resources.type_sd
import com.kevinxu.remaidata.resources.ver_maimai
import com.kevinxu.remaidata.resources.ver_maimai_finale
import com.kevinxu.remaidata.resources.ver_maimai_green
import com.kevinxu.remaidata.resources.ver_maimai_green_plus
import com.kevinxu.remaidata.resources.ver_maimai_milk
import com.kevinxu.remaidata.resources.ver_maimai_milk_plus
import com.kevinxu.remaidata.resources.ver_maimai_murasaki
import com.kevinxu.remaidata.resources.ver_maimai_murasaki_plus
import com.kevinxu.remaidata.resources.ver_maimai_orange
import com.kevinxu.remaidata.resources.ver_maimai_orange_plus
import com.kevinxu.remaidata.resources.ver_maimai_pink
import com.kevinxu.remaidata.resources.ver_maimai_pink_plus
import com.kevinxu.remaidata.resources.ver_maimai_plus
import com.kevinxu.remaidata.resources.ver_maimaidx_2021
import com.kevinxu.remaidata.resources.ver_maimaidx_2022
import com.kevinxu.remaidata.resources.ver_maimaidx_2023
import com.kevinxu.remaidata.resources.ver_maimaidx_2024
import com.kevinxu.remaidata.resources.ver_maimaidx_2025
import com.kevinxu.remaidata.resources.ver_maimaidx_2026
import com.kevinxu.remaidata.resources.ver_maimaidx_2027
import com.kevinxu.remaidata.resources.ver_maimaidx_cn
import com.kevinxu.remaidata.ui.theme.MaiColors
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt

private val GrayscaleFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

/** Song jacket: official cover first, Diving-Fish cover as fallback, local placeholder while loading. */
@Composable
fun SongCover(
    song: Song,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    large: Boolean = false,
    grayscale: Boolean = false,
) {
    val placeholder = painterResource(Res.drawable.jacket_placeholder)
    val fallback = rememberAsyncImagePainter(model = song.largeCoverUrl, placeholder = placeholder, error = placeholder)
    AsyncImage(
        model = if (large) song.largeCoverUrl else song.coverUrl,
        contentDescription = song.title,
        placeholder = placeholder,
        error = if (large) rememberAsyncImagePainter(song.coverUrl, error = placeholder) else fallback,
        contentScale = ContentScale.Crop,
        colorFilter = if (grayscale) GrayscaleFilter else null,
        alpha = if (grayscale) 0.55f else 1f,
        modifier = modifier.squircleClip(cornerRadius),
    )
}

@Composable
fun LevelBadge(
    level: String,
    difficulty: Difficulty,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
) {
    val color = MaiColors.difficulty(difficulty)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (filled) color else color.copy(alpha = 0.14f))
            .padding(horizontal = 6.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = level,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (filled) Color.White else color,
            maxLines = 1,
        )
    }
}

@Composable
fun TypeIcon(type: ChartType, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(if (type == ChartType.DX) Res.drawable.type_dx else Res.drawable.type_sd),
        contentDescription = type.label,
        modifier = modifier.height(16.dp),
        contentScale = ContentScale.Fit,
    )
}

@Composable
fun RankIcon(rank: Rank, modifier: Modifier = Modifier, height: Dp = 22.dp) {
    Image(
        painter = painterResource(rankDrawable(rank)),
        contentDescription = rank.label,
        modifier = modifier.height(height),
        contentScale = ContentScale.Fit,
    )
}

@Composable
fun ComboIcon(code: String, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    val res = comboDrawable(code) ?: return
    Image(
        painter = painterResource(res),
        contentDescription = code,
        modifier = modifier.size(size),
    )
}

@Composable
fun VersionLogo(version: GameVersion, modifier: Modifier = Modifier) {
    Image(
        painter = painterResource(versionDrawable(version)),
        contentDescription = version.title,
        modifier = modifier,
        contentScale = ContentScale.Fit,
    )
}

fun rankDrawable(rank: Rank): DrawableResource = when (rank) {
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

fun comboDrawable(code: String): DrawableResource? = when (code) {
    "fc" -> Res.drawable.combo_fc
    "fcp" -> Res.drawable.combo_fcp
    "ap" -> Res.drawable.combo_ap
    "app" -> Res.drawable.combo_app
    "fs" -> Res.drawable.combo_fs
    "fsp" -> Res.drawable.combo_fsp
    "fsd" -> Res.drawable.combo_fsd
    "fsdp" -> Res.drawable.combo_fsdp
    else -> null
}

fun versionDrawable(version: GameVersion): DrawableResource = when (version) {
    GameVersion.MAIMAI -> Res.drawable.ver_maimai
    GameVersion.MAIMAI_PLUS -> Res.drawable.ver_maimai_plus
    GameVersion.GREEN -> Res.drawable.ver_maimai_green
    GameVersion.GREEN_PLUS -> Res.drawable.ver_maimai_green_plus
    GameVersion.ORANGE -> Res.drawable.ver_maimai_orange
    GameVersion.ORANGE_PLUS -> Res.drawable.ver_maimai_orange_plus
    GameVersion.PINK -> Res.drawable.ver_maimai_pink
    GameVersion.PINK_PLUS -> Res.drawable.ver_maimai_pink_plus
    GameVersion.MURASAKI -> Res.drawable.ver_maimai_murasaki
    GameVersion.MURASAKI_PLUS -> Res.drawable.ver_maimai_murasaki_plus
    GameVersion.MILK -> Res.drawable.ver_maimai_milk
    GameVersion.MILK_PLUS -> Res.drawable.ver_maimai_milk_plus
    GameVersion.FINALE -> Res.drawable.ver_maimai_finale
    GameVersion.DX -> Res.drawable.ver_maimaidx_cn
    GameVersion.DX2021 -> Res.drawable.ver_maimaidx_2021
    GameVersion.DX2022 -> Res.drawable.ver_maimaidx_2022
    GameVersion.DX2023 -> Res.drawable.ver_maimaidx_2023
    GameVersion.DX2024 -> Res.drawable.ver_maimaidx_2024
    GameVersion.DX2025 -> Res.drawable.ver_maimaidx_2025
    GameVersion.DX2026 -> Res.drawable.ver_maimaidx_2026
    GameVersion.DX2027 -> Res.drawable.ver_maimaidx_2027
}

/** Integer that counts up/down to its target with an ease-out when it changes. */
@Composable
fun AnimatedNumber(
    value: Int,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 28.sp,
    fontWeight: FontWeight = FontWeight.Bold,
    color: Color = MiuixTheme.colorScheme.onSurface,
    durationMillis: Int = 900,
) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(value) {
        anim.animateTo(value.toFloat(), tween(durationMillis, easing = FastOutSlowInEasing))
    }
    Text(
        text = anim.value.roundToInt().toString(),
        modifier = modifier,
        fontSize = fontSize,
        fontWeight = fontWeight,
        color = color,
    )
}

/** Small rounded label used for metadata (genre, BPM, id …). */
@Composable
fun InfoChip(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
    container: Color = MiuixTheme.colorScheme.surfaceContainerHigh,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(container)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text = text, fontSize = 12.sp, color = color, maxLines = 1)
    }
}

@Composable
fun GenreDot(color: Color, modifier: Modifier = Modifier, size: Dp = 8.dp) {
    Box(modifier.size(size).clip(CircleShape).background(color))
}

@Composable
fun EmptyState(
    title: String,
    message: String? = null,
    modifier: Modifier = Modifier,
    action: @Composable (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        if (message != null) {
            Text(
                text = message,
                fontSize = 14.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
            )
        }
        if (action != null) {
            Spacer(Modifier.height(8.dp))
            action()
        }
    }
}

/** Launch screen shown while the local library loads: a breathing gradient ring. */
@Composable
fun SplashScreen() {
    val transition = rememberInfiniteTransition(label = "splash")
    val pulse by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    val primary = MiuixTheme.colorScheme.primary
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier
                    .size(72.dp)
                    .scale(pulse)
                    .clip(CircleShape)
                    .background(Brush.sweepGradient(listOf(primary, MaiColors.DxGold, primary))),
            )
            Spacer(Modifier.height(20.dp))
            Text("MaimaiData", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
        }
    }
}

fun formatAchievement(value: Double): String {
    val scaled = (value * 10000).roundToInt()
    val intPart = scaled / 10000
    val frac = (scaled % 10000).toString().padStart(4, '0')
    return "$intPart.$frac%"
}

fun formatDs(value: Double): String {
    val scaled = (value * 10).roundToInt()
    return "${scaled / 10}.${scaled % 10}"
}

fun formatDecimal(value: Double, digits: Int): String {
    var factor = 1
    repeat(digits) { factor *= 10 }
    val scaled = (value * factor).roundToInt()
    val sign = if (scaled < 0) "-" else ""
    val abs = kotlin.math.abs(scaled)
    return if (digits == 0) "$sign$abs" else "$sign${abs / factor}.${(abs % factor).toString().padStart(digits, '0')}"
}
