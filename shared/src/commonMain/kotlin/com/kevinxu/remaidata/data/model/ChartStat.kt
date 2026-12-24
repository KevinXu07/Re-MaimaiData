package com.kevinxu.remaidata.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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
}
