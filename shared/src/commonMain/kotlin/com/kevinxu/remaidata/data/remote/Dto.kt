package com.kevinxu.remaidata.data.remote

import com.kevinxu.remaidata.data.model.COURSES
import com.kevinxu.remaidata.data.model.Chart
import com.kevinxu.remaidata.data.model.ChartPatterns
import com.kevinxu.remaidata.data.model.ChartStat
import com.kevinxu.remaidata.data.model.ChartType
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.Genre
import com.kevinxu.remaidata.data.model.Notes
import com.kevinxu.remaidata.data.model.Pattern
import com.kevinxu.remaidata.data.model.Outfit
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
    fun profile() = PlayerProfile(username, nickname, plate, rating, additionalRating, Outfit(course = course))

    /** Diving-Fish counts without the 真传 that comes after the tenth in the game. With 0 there may just be nothing known. */
    private val course: Int?
        get() = (if (additionalRating > 10) additionalRating + 1 else additionalRating).takeIf { it in 1..COURSES.lastIndex }
}

@Serializable
data class LoginRequest(val username: String, val password: String)

@Serializable
data class ErrorResponse(val message: String? = null)

/** Tags of DXRating's players, for all charts at once. */
@Serializable
data class ChartTagsResponse(val tags: List<TagDto>, val tagSongs: List<TaggedSheetDto>) {
    /** Leaves out what is not a pattern. Descriptions are kept from [known] ones, as many here are only jokes. */
    fun toPatterns(known: List<Pattern>): ChartPatterns {
        val patterns = tags.filter { it.group == PATTERN_GROUP }.mapNotNull { tag ->
            known.firstOrNull { it.id == tag.id } ?: tag.name["zh-Hans"]?.let { Pattern(tag.id, it) }
        }.sortedBy { it.id }
        val ids = patterns.mapTo(HashSet()) { it.id }
        val charts = HashMap<String, MutableList<Int>>()
        for (sheet in tagSongs) {
            if (sheet.score < 0) continue
            val type = when (sheet.type) { "dx" -> ChartType.DX; "std" -> ChartType.SD; else -> continue }
            val index = Difficulty.standard.indexOfFirst { it.name.equals(sheet.difficulty, ignoreCase = true) }
            if (index < 0) continue
            val own = charts.getOrPut(ChartPatterns.key(sheet.title, type, index)) { mutableListOf() }
            if (sheet.tag in ids && sheet.tag !in own) own += sheet.tag
        }
        return ChartPatterns(patterns, charts)
    }

    private companion object {
        /** The other groups say how hard or how good a chart is. */
        const val PATTERN_GROUP = 1
    }
}

@Serializable
data class TagDto(
    val id: Int,
    @SerialName("localized_name") val name: Map<String, String> = emptyMap(),
    @SerialName("group_id") val group: Int = 0,
)

@Serializable
data class TaggedSheetDto(
    @SerialName("song_id") val title: String,
    @SerialName("sheet_type") val type: String,
    @SerialName("sheet_difficulty") val difficulty: String,
    @SerialName("tag_id") val tag: Int,
    /** Votes for minus votes against. */
    val score: Int = 0,
)
