package com.kevinxu.remaidata.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The parts of the machine's upper screen that every player sets up or earns for themselves. */
enum class Look(val label: String, /** What LXNS calls them; null for the ranks, which come with the app. */ internal val collection: String? = null) {
    Board("背景板", "frame"),
    Plate("姓名框", "plate"),
    Avatar("头像", "icon"),
    Title("称号", "trophy"),
    Course("段位"),
    Grade("阶级");

    fun url(id: Int): String = "https://assets2.lxns.net/maimai/$collection/$id.png"
}

/** One of the things to choose from for a [Look]. */
@Immutable
@Serializable
data class LookItem(
    val id: Int,
    val name: String = "",
    val genre: String = "",
    /** ISO date, so that dates sort as text. */
    @SerialName("release_date") val releasedOn: String = "",
    /** How rare a title is, from "Normal" to "Rainbow". */
    val color: String = "",
)

/** What a player shows on the upper screen; null for what is not known. */
@Immutable
@Serializable
data class Outfit(
    val board: Int? = null,
    val plate: Int? = null,
    val avatar: Int? = null,
    val title: LookItem? = null,
    /** Place in [COURSES]. */
    val course: Int? = null,
    /** Place in [GRADES]. */
    val grade: Int? = null,
) {
    fun id(look: Look): Int? = when (look) {
        Look.Board -> board
        Look.Plate -> plate
        Look.Avatar -> avatar
        Look.Title -> title?.id
        Look.Course -> course
        Look.Grade -> grade
    }

    fun with(look: Look, item: LookItem?): Outfit = when (look) {
        Look.Board -> copy(board = item?.id)
        Look.Plate -> copy(plate = item?.id)
        Look.Avatar -> copy(avatar = item?.id)
        Look.Title -> copy(title = item)
        Look.Course -> copy(course = item?.id)
        Look.Grade -> copy(grade = item?.id)
    }

    /** This one, and [other] where it has nothing. */
    fun orElse(other: Outfit) = Outfit(
        board ?: other.board,
        plate ?: other.plate,
        avatar ?: other.avatar,
        title ?: other.title,
        course ?: other.course,
        grade ?: other.grade,
    )

    companion object {
        /** Pictures that come with the app, and otherwise what the game gives to a new player. */
        val Default = Outfit(250745, 1, 209502, LookItem(1, "新人出道", color = "Normal"), 0, 0)
    }
}

private const val STEPS = "初二三四五六七八九十"

/** 段位, in the order of the game. */
val COURSES: List<String> =
    listOf("初学者") + STEPS.map { "${it}段" } + "真传" + STEPS.map { "真${it}段" } + "真皆传" + "里皆传"

/** 阶级 of the matches against friends, in the order of the game. */
val GRADES: List<String> = listOf("B", "A", "S", "SS", "SSS").flatMap { c -> (5 downTo 1).map { "$c$it" } } + "LEGEND"

/** The frames of the total, each from [from] on. */
enum class RatingFrame(val from: Int) {
    White(0),
    Blue(1000),
    Green(2000),
    Yellow(4000),
    Red(7000),
    Purple(10000),
    Bronze(12000),
    Silver(13000),
    Gold(14000),
    Platinum(14500),
    Rainbow(15000);

    companion object {
        fun of(rating: Int): RatingFrame = entries.last { rating >= it.from || it == White }
    }
}

private val SIMPLIFIED = mapOf(
    '極' to '极', '將' to '将', '曉' to '晓', '暁' to '晓', '櫻' to '樱', '桜' to '樱', '菫' to '堇', '輝' to '辉',
    '覇' to '霸', '華' to '华', '雙' to '双', '鏡' to '镜',
)

/** The plate that [name] stands for. Plates for a version go by the same name everywhere, if not always in the same script. */
fun List<LookItem>.plateNamed(name: String): LookItem? {
    fun String.folded() = trim().map { SIMPLIFIED[it] ?: it }.joinToString("")
    val wanted = name.folded().ifEmpty { return null }
    return firstOrNull { it.name.folded() == wanted }
}
