package com.kevinxu.remaidata.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

/** Something a chart asks of the player's hands, such as trills or sweeps. */
@Immutable
@Serializable
data class Pattern(val id: Int, val name: String, val about: String = "")

/** Which [Pattern]s occur in which charts, as tagged by the players of DXRating. */
@Immutable
@Serializable
data class ChartPatterns(
    val patterns: List<Pattern> = emptyList(),
    /** Pattern ids by [key]; a chart that was looked at but has none of them is listed with none. */
    private val charts: Map<String, List<Int>> = emptyMap(),
) {
    val isEmpty: Boolean get() = patterns.isEmpty() || charts.isEmpty()

    /** Null if nobody has tagged the chart yet. */
    fun of(song: Song, chart: Chart): List<Int>? =
        if (song.isUtage || song.title == AMBIGUOUS_TITLE) null else charts[key(song.title, song.type, chart.index)]

    fun patternsOf(song: Song, chart: Chart): List<Pattern> {
        val ids = of(song, chart).orEmpty()
        return patterns.filter { it.id in ids }
    }

    companion object {
        /** Two different songs have this name, and the tags do not say which one they are about. */
        private const val AMBIGUOUS_TITLE = "Link"

        /** Titles differ in their spaces, wide ones among them, from one source to the next. */
        fun key(title: String, type: ChartType, chart: Int): String =
            "${title.filterNot { it.isWhitespace() }.lowercase()}|${type.name}|$chart"
    }
}
