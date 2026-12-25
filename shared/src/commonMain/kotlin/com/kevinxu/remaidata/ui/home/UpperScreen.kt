package com.kevinxu.remaidata.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.data.model.COURSES
import com.kevinxu.remaidata.data.model.GRADES
import com.kevinxu.remaidata.data.model.Look
import com.kevinxu.remaidata.data.model.LookItem
import com.kevinxu.remaidata.data.model.Outfit
import com.kevinxu.remaidata.data.model.RatingFrame
import com.kevinxu.remaidata.resources.*
import com.kevinxu.remaidata.ui.components.LookPicture
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.imageResource
import org.jetbrains.compose.resources.painterResource
import kotlin.math.roundToInt

/** Size of the upper screen in its own pixels. Everything below is placed in these, written as dp. */
private const val SCREEN_WIDTH = 1080
private const val SCREEN_HEIGHT = 452

/** Width to height. */
internal const val ScreenRatio = SCREEN_WIDTH.toFloat() / SCREEN_HEIGHT

/** What lies below the board while it loads. */
private val ScreenBase = Color(0xFF25272B)

/**
 * The upper screen of the machine: the board of the player, and on it their plate with avatar, total, name, ranks and
 * title, each where the game has it and as large. Boards are drawn to have nobody's face behind the plate.
 */
@Composable
internal fun UpperScreen(name: String, rating: Int, outfit: Outfit, title: LookItem, modifier: Modifier) {
    val look = outfit.orElse(Outfit.Default)
    BoxWithConstraints(
        modifier.aspectRatio(ScreenRatio).background(ScreenBase).clearAndSetSemantics {
            contentDescription = "$name，Rating $rating，${title.name}"
        },
    ) {
        LookPicture(Look.Board, look.board!!, null, Modifier.matchParentSize())
        // From here on a dp is a pixel of the machine.
        CompositionLocalProvider(LocalDensity provides Density(constraints.maxWidth / SCREEN_WIDTH.toFloat(), fontScale = 1f)) {
            NamePlate(name, rating, look, title, Modifier.offset(25.dp, 25.dp))
        }
    }
}

@Composable
private fun NamePlate(name: String, rating: Int, look: Outfit, title: LookItem, modifier: Modifier) {
    Box(modifier.requiredSize(720.dp, 120.dp)) {
        LookPicture(Look.Plate, look.plate!!, null, Modifier.at(0, 2, 720, 116))
        LookPicture(Look.Avatar, look.avatar!!, null, Modifier.at(8, 10, 100, 100))
        Total(rating, Modifier.at(110, 7, 174, 34))
        Image(painterResource(gradeBadge(look.grade!!)), null, Modifier.at(284, -8, 100, 60))
        Box(Modifier.at(113, 44, 270, 40).clip(RoundedCornerShape(5.dp)).background(Color.White), contentAlignment = Alignment.CenterStart) {
            BasicText(
                name.asInGame(),
                style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium, color = Color.Black),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 7.dp).width(172.dp),
            )
        }
        Image(painterResource(courseBadge(look.course!!)), null, Modifier.at(290, 44, 94, 40))
        TitleBar(title, Modifier.at(113, 84, 268, 25), moving = true)
    }
}

private fun Modifier.at(x: Int, y: Int, width: Int, height: Int) = offset(x.dp, y.dp).requiredSize(width.dp, height.dp)

/** The total in its frame, whose colour goes by how high it is. */
@Composable
private fun Total(rating: Int, modifier: Modifier) {
    val digits = imageResource(Res.drawable.rating_digits)
    val shown = remember { Animatable(0f) }
    LaunchedEffect(rating) { shown.animateTo(rating.toFloat(), tween(700, easing = FastOutSlowInEasing)) }
    Box(modifier) {
        Image(painterResource(ratingFrame(RatingFrame.of(rating))), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        Canvas(Modifier.fillMaxSize()) {
            // One row with all ten; not there yet in the first frame on some platforms.
            val cell = digits.width / 10
            if (cell == 0) return@Canvas
            val width = 20.dp.toPx()
            val height = width * digits.height / cell
            shown.value.roundToInt().toString().reversed().forEachIndexed { i, digit ->
                drawImage(
                    digits,
                    srcOffset = IntOffset((digit - '0') * cell, 0),
                    srcSize = IntSize(cell, digits.height),
                    dstOffset = IntOffset(
                        ((LAST_DIGIT - i * DIGIT_STEP).dp.toPx() - width / 2).roundToInt(),
                        (DIGIT_MIDDLE.dp.toPx() - height / 2).roundToInt(),
                    ),
                    dstSize = IntSize(width.roundToInt(), height.roundToInt()),
                    filterQuality = FilterQuality.Medium,
                )
            }
        }
    }
}

/** Middle of the last of the five fields in a frame, how far apart they are, and their middle from the top. */
private const val LAST_DIGIT = 143.4f
private const val DIGIT_STEP = 13.9f
private const val DIGIT_MIDDLE = 17f

/** A title on the bar in its colour. Titles that are too long pass by if [moving], and are cut off otherwise. */
@Composable
internal fun TitleBar(title: LookItem, modifier: Modifier, moving: Boolean = false, size: Dp = 14.dp) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Image(painterResource(titleBar(title.color)), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
        Box(Modifier.padding(horizontal = 14.dp).padding(bottom = 1.dp).then(if (moving) Modifier.basicMarquee() else Modifier)) {
            val fontSize = with(LocalDensity.current) { size.toSp() }
            val outline = with(LocalDensity.current) { (size * 0.2f).toPx() }
            val style = TextStyle(fontSize = fontSize, fontWeight = FontWeight.Bold, letterSpacing = fontSize * 0.04f)
            listOf(
                style.copy(color = Color.Black, drawStyle = Stroke(outline, join = StrokeJoin.Round)),
                style.copy(color = Color.White),
            ).forEach { BasicText(title.name, style = it, maxLines = 1, softWrap = false, overflow = if (moving) TextOverflow.Clip else TextOverflow.Ellipsis) }
        }
    }
}

/** Names have up to eight letters in the game, all of them as wide as they are high. Anything longer is a prober's user name. */
private fun String.asInGame(): String =
    if (length > 8) this else map { if (it == ' ') '\u3000' else if (it in '!'..'~') it + 0xFEE0 else it }.joinToString("")

internal fun courseBadge(course: Int): DrawableResource = numbered("course", course.coerceIn(COURSES.indices))

internal fun gradeBadge(grade: Int): DrawableResource = numbered("class", grade.coerceIn(GRADES.indices))

private fun numbered(kind: String, number: Int): DrawableResource =
    Res.allDrawableResources.getValue("${kind}_${number.toString().padStart(2, '0')}")

private fun titleBar(color: String): DrawableResource = when (color.lowercase()) {
    "bronze" -> Res.drawable.title_bronze
    "silver" -> Res.drawable.title_silver
    "gold" -> Res.drawable.title_gold
    "rainbow" -> Res.drawable.title_rainbow
    else -> Res.drawable.title_normal
}

private fun ratingFrame(frame: RatingFrame): DrawableResource = when (frame) {
    RatingFrame.White -> Res.drawable.rating_white
    RatingFrame.Blue -> Res.drawable.rating_blue
    RatingFrame.Green -> Res.drawable.rating_green
    RatingFrame.Yellow -> Res.drawable.rating_yellow
    RatingFrame.Red -> Res.drawable.rating_red
    RatingFrame.Purple -> Res.drawable.rating_purple
    RatingFrame.Bronze -> Res.drawable.rating_bronze
    RatingFrame.Silver -> Res.drawable.rating_silver
    RatingFrame.Gold -> Res.drawable.rating_gold
    RatingFrame.Platinum -> Res.drawable.rating_platinum
    RatingFrame.Rainbow -> Res.drawable.rating_rainbow
}
