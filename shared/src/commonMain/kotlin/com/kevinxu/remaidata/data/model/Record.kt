package com.kevinxu.remaidata.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A single chart record, in the form the Diving-Fish prober returns it. */
@Immutable
@Serializable
data class Record(
    val achievements: Double,
    val ds: Double,
    @SerialName("dxScore") val dxScore: Int = 0,
    val fc: String = "",
    val fs: String = "",
    val level: String = "",
    @SerialName("level_index") val levelIndex: Int,
    @SerialName("level_label") val levelLabel: String = "",
    val ra: Int = 0,
    val rate: String = "",
    @SerialName("song_id") val songId: Int,
    val title: String = "",
    val type: String = "",
) {
    val difficulty: Difficulty get() = Difficulty.fromLevelIndex(levelIndex)

    val isUtage: Boolean get() = songId >= UTAGE_ID_START

    val isAllPerfect: Boolean get() = fc == "ap" || fc == "app"

    /** Rating recomputed with the current formula (the server value can lag behind); utage charts give none. */
    val rating: Int get() = if (isUtage) 0 else Rating.single(ds, achievements, isAllPerfect)

    val rank: Rank get() = Rank.of(achievements)

    val comboLabel: String?
        get() = when (fc) {
            "fc" -> "FC"
            "fcp" -> "FC+"
            "ap" -> "AP"
            "app" -> "AP+"
            else -> null
        }

    val syncLabel: String?
        get() = when (fs) {
            "sync" -> "SYNC"
            "fs" -> "FS"
            "fsp" -> "FS+"
            "fsd" -> "FDX"
            "fsdp" -> "FDX+"
            else -> null
        }

    /**
     * Stars, 0 to 5, that the game gives for the DX score. [maxDxScore] is three times the notes of the chart.
     * A score above it belongs to another chart, or to several players in utage, and gets none.
     */
    fun dxStars(maxDxScore: Int): Int =
        if (dxScore in 1..maxDxScore) DX_STAR_PERCENTS.count { dxScore * 100L >= maxDxScore * it.toLong() } else 0

    private companion object {
        const val UTAGE_ID_START = 100_000
        val DX_STAR_PERCENTS = listOf(85, 90, 93, 95, 97)
    }
}

@Serializable
data class PlayerProfile(
    val username: String = "",
    val nickname: String = "",
    val plate: String = "",
    val rating: Int = 0,
    @SerialName("additional_rating") val additionalRating: Int = 0,
    /** What the player shows in the game. LXNS knows all of it, Diving-Fish the plate and the course. */
    val outfit: Outfit = Outfit(),
)

@Serializable
data class PlayerData(
    val profile: PlayerProfile,
    val records: List<Record>,
    /** Epoch millis of the last successful sync. */
    val syncedAt: Long,
)

/** Achievement ranks from D to SSS+, with their lower bounds. */
enum class Rank(val label: String, val minAchievement: Double) {
    SSSP("SSS+", 100.5),
    SSS("SSS", 100.0),
    SSP("SS+", 99.5),
    SS("SS", 99.0),
    SP("S+", 98.0),
    S("S", 97.0),
    AAA("AAA", 94.0),
    AA("AA", 90.0),
    A("A", 80.0),
    BBB("BBB", 75.0),
    BB("BB", 70.0),
    B("B", 60.0),
    C("C", 50.0),
    D("D", 0.0),
    ;

    companion object {
        fun of(achievement: Double): Rank = entries.first { achievement >= it.minAchievement }
    }
}
