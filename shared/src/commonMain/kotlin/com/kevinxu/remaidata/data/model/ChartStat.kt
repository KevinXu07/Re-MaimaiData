package com.kevinxu.remaidata.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.exp
import kotlin.math.ln

/** Aggregated play statistics for one chart from Diving-Fish `chart_stats`. */
@Immutable
@Serializable
data class ChartStat(
    val cnt: Double? = null,
    val diff: String? = null,
    @SerialName("fit_diff") val fitDiff: Double? = null,
    val avg: Double? = null,
    @SerialName("std_dev") val stdDev: Double? = null,
    /** Count per rank, ordered D … SSS+. */
    val dist: List<Double>? = null,
    /** Count per combo state: none, FC, FC+, AP, AP+. */
    @SerialName("fc_dist") val fcDist: List<Double>? = null,
) {
    /** Share of plays that are FC or better. */
    val fullComboRate: Double?
        get() {
            val total = fcDist?.sum()?.takeIf { it > 0 } ?: return null
            return 1 - fcDist.first() / total
        }

    /** Share of players with less than [achievement], or null if too few have played the chart to tell. */
    fun shareBelow(achievement: Double): Double? {
        val dist = distribution() ?: return null
        val rank = Bounds.indexOfLast { achievement >= it }.coerceIn(dist.indices)
        val within = (closeness(achievement) - closeness(Bounds[rank])) / (closeness(Bounds[rank + 1]) - closeness(Bounds[rank]))
        return (dist.take(rank).sum() + dist[rank] * within.coerceIn(0.0, 1.0)) / dist.sum()
    }

    /** The achievement that [share] of the players have not reached; the inverse of [shareBelow]. */
    fun achievementAt(share: Double): Double? {
        val dist = distribution() ?: return null
        var left = share.coerceIn(0.0, 1.0) * dist.sum()
        for (rank in dist.indices) {
            if (dist[rank] > 0 && left <= dist[rank]) {
                val low = closeness(Bounds[rank])
                return (PERFECT + BLUR - exp(-(low + left / dist[rank] * (closeness(Bounds[rank + 1]) - low)))).coerceIn(0.0, PERFECT)
            }
            left -= dist[rank]
        }
        return PERFECT
    }

    private fun distribution(): List<Double>? = dist?.takeIf { it.size == Bounds.size - 1 && it.sum() >= MIN_PLAYERS }

    private companion object {
        const val MIN_PLAYERS = 200.0
        const val PERFECT = 101.0
        const val BLUR = 0.05

        /** Where the ranks begin, D … SSS+, and where the last one ends. */
        val Bounds: List<Double> = Rank.entries.reversed().map { it.minAchievement } + PERFECT

        /** Only counts per rank are known. Within one, players thin out with the points still lost, not evenly. */
        fun closeness(achievement: Double): Double = -ln((PERFECT - achievement).coerceAtLeast(0.0) + BLUR)
    }
}
