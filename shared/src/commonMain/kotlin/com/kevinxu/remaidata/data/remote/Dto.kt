package com.kevinxu.remaidata.data.remote

import com.kevinxu.remaidata.data.model.Chart
import com.kevinxu.remaidata.data.model.ChartStat
import com.kevinxu.remaidata.data.model.ChartType
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.Genre
import com.kevinxu.remaidata.data.model.Notes
import com.kevinxu.remaidata.data.model.PlayerProfile
import com.kevinxu.remaidata.data.model.Record
import com.kevinxu.remaidata.data.model.Song
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

val AppJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
    explicitNulls = false
}

@Serializable
data class SongDto(
    val id: String,
    val title: String,
    @SerialName("title_kana") val titleKana: String = "",
    val type: String,
    val ds: List<Double>,
    @SerialName("old_ds") val oldDs: List<Double> = emptyList(),
    val level: List<String>,
    val charts: List<ChartDto>,
    @SerialName("basic_info") val basicInfo: BasicInfoDto,
    val alias: List<String>? = null,
)

@Serializable
data class BasicInfoDto(
    val title: String = "",
    val artist: String = "",
    val genre: String = "",
    val catcode: String = "",
    val bpm: Int = 0,
    val from: String = "",
    val version: String = "",
    @SerialName("image_url") val imageUrl: String = "",
    @SerialName("is_new") val isNew: Boolean = false,
    val kanji: String? = null,
    val comment: String? = null,
    val buddy: String? = null,
)

@Serializable
data class ChartDto(
    val charter: String = "-",
    val notes: List<Int> = emptyList(),
)

fun SongDto.toSong(): Song {
    val genre = Genre.of(basicInfo.genre)
    val chartType = ChartType.of(type)
    return Song(
        id = id.toInt(),
        title = title,
        titleKana = titleKana,
        artist = basicInfo.artist,
        imageUrl = basicInfo.imageUrl,
        genre = genre,
        bpm = basicInfo.bpm,
        version = basicInfo.from,
        type = chartType,
        isNew = basicInfo.isNew,
        utageKanji = basicInfo.kanji,
        utageComment = basicInfo.comment,
        isBuddy = !basicInfo.buddy.isNullOrBlank(),
        aliases = alias.orEmpty().distinct(),
        charts = charts.mapIndexed { i, chart ->
            val difficulty = if (genre == Genre.UTAGE) {
                if (i == 0) Difficulty.UTAGE else Difficulty.UTAGE_2P
            } else {
                Difficulty.standard.getOrElse(i) { Difficulty.REMASTER }
            }
            val n = chart.notes
            // Standard charts have no TOUCH notes: [tap, hold, slide, break].
            val notes = if (chartType == ChartType.SD && n.size == 4) {
                Notes(n[0], n[1], n[2], 0, n[3])
            } else {
                Notes(n.getOrElse(0) { 0 }, n.getOrElse(1) { 0 }, n.getOrElse(2) { 0 }, n.getOrElse(3) { 0 }, n.getOrElse(4) { 0 })
            }
            Chart(
                index = i,
                difficulty = difficulty,
                ds = ds.getOrElse(i) { 0.0 },
                oldDs = oldDs.getOrNull(i),
                level = level.getOrElse(i) { "?" },
                charter = chart.charter,
                notes = notes,
            )
        },
    )
}

@Serializable
data class DataUpdateInfo(
    @SerialName("apk_version") val appVersion: String? = null,
    @SerialName("apk_url") val appUrl: String? = null,
    @SerialName("apk_info") val appInfo: String? = null,
    @SerialName("data_version_5") val dataVersion: String? = null,
    @SerialName("data_url_5") val dataUrl: String? = null,
)

@Serializable
data class AppUpdateInfo(
    @SerialName("apk_version") val version: String? = null,
    @SerialName("apk_url") val url: String? = null,
    @SerialName("apk_info") val info: String? = null,
)

@Serializable
data class ChartStatsResponse(
    val charts: Map<String, List<ChartStat>> = emptyMap(),
)

@Serializable
data class PlayerRecordsResponse(
    val username: String = "",
    val nickname: String = "",
    val plate: String = "",
    val rating: Int = 0,
    @SerialName("additional_rating") val additionalRating: Int = 0,
    val records: List<Record> = emptyList(),
) {
    fun profile() = PlayerProfile(username, nickname, plate, rating, additionalRating)
}

@Serializable
data class LoginRequest(val username: String, val password: String)

@Serializable
data class ErrorResponse(val message: String? = null)
