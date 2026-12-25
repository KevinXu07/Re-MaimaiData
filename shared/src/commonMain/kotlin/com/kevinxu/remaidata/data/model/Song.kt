package com.kevinxu.remaidata.data.model

import androidx.compose.runtime.Immutable

enum class ChartType(val label: String) {
    SD("标准"),
    DX("DX"),
    ;

    companion object {
        fun of(raw: String): ChartType = if (raw.equals("DX", ignoreCase = true)) DX else SD
    }
}

enum class Difficulty(val label: String, val short: String) {
    BASIC("BASIC", "BAS"),
    ADVANCED("ADVANCED", "ADV"),
    EXPERT("EXPERT", "EXP"),
    MASTER("MASTER", "MAS"),
    REMASTER("Re:MASTER", "ReM"),
    UTAGE("宴会场", "宴"),
    UTAGE_2P("宴会场 2P", "2P"),
    ;

    companion object {
        /** Standard difficulties in level-index order (0 = Basic … 4 = Re:Master). */
        val standard = listOf(BASIC, ADVANCED, EXPERT, MASTER, REMASTER)

        fun fromLevelIndex(index: Int): Difficulty = standard.getOrElse(index) { REMASTER }
    }
}

@Immutable
data class Notes(
    val tap: Int,
    val hold: Int,
    val slide: Int,
    val touch: Int,
    val brk: Int,
) {
    val total: Int get() = tap + hold + slide + touch + brk
}

@Immutable
data class Chart(
    /** Index within the song's chart list; equals Diving-Fish `level_index` for standard songs. */
    val index: Int,
    val difficulty: Difficulty,
    val ds: Double,
    val oldDs: Double?,
    val level: String,
    val charter: String,
    val notes: Notes,
) {
    val isUtage: Boolean get() = difficulty == Difficulty.UTAGE || difficulty == Difficulty.UTAGE_2P
}

@Immutable
data class Song(
    val id: Int,
    val title: String,
    val titleKana: String,
    val artist: String,
    val imageUrl: String,
    val genre: Genre,
    val bpm: Int,
    /** Chinese-server version the song was added in, e.g. "舞萌DX 2026". */
    val version: String,
    val type: ChartType,
    val isNew: Boolean,
    val utageKanji: String?,
    val utageComment: String?,
    val isBuddy: Boolean,
    val aliases: List<String>,
    val charts: List<Chart>,
    /** Song whose jacket Diving-Fish has: this one, or the original a utage chart is based on. */
    val jacketId: Int = id,
) {
    val isUtage: Boolean get() = genre == Genre.UTAGE

    /** Fast from China, but lags behind on songs that have just come out. */
    val coverUrl: String get() = "https://www.diving-fish.com/covers/${jacketId.toString().padStart(5, '0')}.png"

    /** Has every song, in a smaller size and often very slow to reach from China. */
    val officialCoverUrl: String get() = "https://maimaidx.jp/maimai-mobile/img/Music/$imageUrl"

    val maxDs: Double get() = charts.maxOfOrNull { it.ds } ?: 0.0

    fun chart(difficulty: Difficulty): Chart? = charts.firstOrNull { it.difficulty == difficulty }
}

/** A song together with the one of its charts that is meant. */
@Immutable
data class SongHit(val song: Song, val chart: Chart)

enum class Genre(val label: String, val raw: String) {
    POPS("流行&动漫", "流行&动漫"),
    NICONICO("niconico & VOCALOID", "niconico & VOCALOID"),
    TOUHOU("东方Project", "东方Project"),
    VARIETY("其他游戏", "其他游戏"),
    MAIMAI("舞萌", "舞萌"),
    ONGEKI_CHUNI("音击&中二节奏", "音击&中二节奏"),
    UTAGE("宴会场", "宴会場"),
    ;

    companion object {
        fun of(raw: String): Genre = entries.firstOrNull { it.raw == raw } ?: ONGEKI_CHUNI
    }
}

/** Chinese-server versions in release order, with the drawable used as their logo. */
enum class GameVersion(val title: String, val shortTitle: String) {
    MAIMAI("maimai", "初代"),
    MAIMAI_PLUS("maimai PLUS", "PLUS"),
    GREEN("maimai GreeN", "GreeN"),
    GREEN_PLUS("maimai GreeN PLUS", "GreeN+"),
    ORANGE("maimai ORANGE", "ORANGE"),
    ORANGE_PLUS("maimai ORANGE PLUS", "ORANGE+"),
    PINK("maimai PiNK", "PiNK"),
    PINK_PLUS("maimai PiNK PLUS", "PiNK+"),
    MURASAKI("maimai MURASAKi", "MURASAKi"),
    MURASAKI_PLUS("maimai MURASAKi PLUS", "MURASAKi+"),
    MILK("maimai MiLK", "MiLK"),
    MILK_PLUS("maimai MiLK PLUS", "MiLK+"),
    FINALE("maimai FiNALE", "FiNALE"),
    DX("舞萌DX", "舞萌DX"),
    DX2021("舞萌DX 2021", "2021"),
    DX2022("舞萌DX 2022", "2022"),
    DX2023("舞萌DX 2023", "2023"),
    DX2024("舞萌DX 2024", "2024"),
    DX2025("舞萌DX 2025", "2025"),
    DX2026("舞萌DX 2026", "2026"),
    DX2027("舞萌DX 2027", "2027"),
    ;

    companion object {
        fun of(title: String): GameVersion? = entries.firstOrNull { it.title == title }
    }
}

/** Official level labels used for level filters and the level progress table. */
val LevelLabels: List<String> = listOf(
    "1", "2", "3", "4", "5", "6", "7", "7+", "8", "8+", "9", "9+", "10", "10+",
    "11", "11+", "12", "12+", "13", "13+", "14", "14+", "15",
)
