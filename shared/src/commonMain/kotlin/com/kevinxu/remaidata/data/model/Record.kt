package com.kevinxu.remaidata.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A single chart record as returned by the Diving-Fish prober. */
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

    private companion object {
        const val UTAGE_ID_START = 100_000
    }
}

@Serializable
data class PlayerProfile(
    val username: String = "",
    val nickname: String = "",
    val plate: String = "",
    val rating: Int = 0,
    @SerialName("additional_rating") val additionalRating: Int = 0,
)

@Serializable
data class PlayerData(
    val profile: PlayerProfile,
    val records: List<Record>,
    /** Epoch millis of the last successful sync. */
    val syncedAt: Long,
)

/** Achievement ranks from D to SSS+, with their lower bounds. */
enum class Rank(val label: String, val minAchievement: Double, val icon: String) {
    SSSP("SSS+", 100.5, "sssp"),
    SSS("SSS", 100.0, "sss"),
    SSP("SS+", 99.5, "ssp"),
    SS("SS", 99.0, "ss"),
    SP("S+", 98.0, "sp"),
    S("S", 97.0, "s"),
    AAA("AAA", 94.0, "aaa"),
    AA("AA", 90.0, "aa"),
    A("A", 80.0, "a"),
    BBB("BBB", 75.0, "bbb"),
    BB("BB", 70.0, "bb"),
    B("B", 60.0, "b"),
    C("C", 50.0, "c"),
    D("D", 0.0, "d"),
    ;

    companion object {
        fun of(achievement: Double): Rank = entries.first { achievement >= it.minAchievement }
    }
}
