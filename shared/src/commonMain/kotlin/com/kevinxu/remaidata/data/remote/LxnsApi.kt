package com.kevinxu.remaidata.data.remote

import com.kevinxu.remaidata.data.model.PlayerProfile
import com.kevinxu.remaidata.data.model.Rating
import com.kevinxu.remaidata.data.model.Record
import com.kevinxu.remaidata.data.model.Song
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/**
 * The LXNS prober, read with the API key every player can create for their own account.
 * Documented at https://maimai.lxns.net/docs/api/maimai
 */
class LxnsApi(private val client: HttpClient) {
    suspend fun fetchPlayer(key: String): LxnsPlayer =
        get("player", key, LxnsPlayer.serializer()) ?: throw ApiException(NO_PLAYER)

    suspend fun fetchScores(key: String): List<LxnsScore> =
        get("player/scores", key, ListSerializer(LxnsScore.serializer())).orEmpty()

    private suspend fun <T : Any> get(path: String, key: String, type: KSerializer<T>): T? {
        // Anything else cannot be sent in a header, and was not part of the key either.
        if (key.isEmpty() || key.any { it !in '!'..'~' }) throw ApiException("密钥里有多余的字符，请重新复制")
        val response = client.get("$SITE/api/v0/user/maimai/$path") { header("X-User-Token", key) }
        val text = response.bodyAsText()
        if (response.status.isSuccess()) return AppJson.decodeFromString(LxnsAnswer.serializer(type), text).data
        val message = runCatching { AppJson.decodeFromString<ErrorResponse>(text).message }.getOrNull()
        throw ApiException(
            when (response.status.value) {
                401 -> "落雪密钥无效，请检查或重新生成"
                404 -> NO_PLAYER
                429 -> "请求太频繁，请稍后再试"
                else -> message?.takeIf { it.isNotBlank() } ?: "获取成绩失败（${response.status.value}）"
            },
        )
    }

    companion object {
        private const val SITE = "https://maimai.lxns.net"
        private const val NO_PLAYER = "落雪上还没有你的舞萌数据，请先在那边同步一次"

        /** Where players create their key. */
        const val KEY_URL = "$SITE/user/profile"
    }
}

@Serializable
private data class LxnsAnswer<T>(val data: T? = null)

@Serializable
data class LxnsPlayer(
    val name: String = "",
    val rating: Int = 0,
    @SerialName("friend_code") val friendCode: Long,
) {
    fun profile() = PlayerProfile(username = "$friendCode", nickname = name.toHalfWidth(), rating = rating)
}

private const val DX_IDS = 10_000

@Serializable
data class LxnsScore(
    val id: Int,
    @SerialName("song_name") val songName: String = "",
    val level: String = "",
    @SerialName("level_index") val levelIndex: Int,
    val achievements: Double,
    val fc: String = "",
    val fs: String = "",
    @SerialName("dx_score") val dxScore: Int = 0,
    /** Not rounded, so it tells the chart constant as well. */
    @SerialName("dx_rating") val dxRating: Double = 0.0,
    val type: String = "",
) {
    /** LXNS has one id for both chart sets of a song, where Diving-Fish and the library add 10000 for DX. */
    val songId: Int get() = if (type == "dx" && id < DX_IDS) id + DX_IDS else id

    /** [song] is the one with [songId], or null if the library does not have it yet. */
    fun toRecord(song: Song?): Record {
        val chart = song?.charts?.getOrNull(levelIndex)
        return Record(
            achievements = achievements,
            ds = chart?.ds ?: Rating.constant(dxRating, achievements) ?: 0.0,
            dxScore = dxScore,
            fc = fc,
            fs = fs,
            level = chart?.level ?: level,
            levelIndex = levelIndex,
            songId = songId,
            title = song?.title ?: songName,
        )
    }
}

/** The game writes player names in full-width letters, which look spaced out anywhere else. */
internal fun String.toHalfWidth(): String = map { c ->
    when (c) {
        in '\uFF01'..'\uFF5E' -> c - 0xFEE0
        '\u3000' -> ' '
        else -> c
    }
}.joinToString("")
