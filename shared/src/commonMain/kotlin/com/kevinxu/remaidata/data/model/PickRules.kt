package com.kevinxu.remaidata.data.model

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable
import kotlin.random.Random

/** What a random pick is made from. An empty set, or a level that is null, leaves that side open. */
@Immutable
@Serializable
data class PickRules(
    val difficulties: Set<Difficulty> = setOf(Difficulty.MASTER),
    val genres: Set<Genre> = emptySet(),
    val lowest: String? = null,
    val highest: String? = null,
) {
    /** Positions in [LevelLabels] from [lowest] to [highest]. */
    val levels: IntRange
        get() = LevelLabels.indexOf(lowest).coerceAtLeast(0)..(LevelLabels.indexOf(highest).takeIf { it >= 0 } ?: LevelLabels.lastIndex)

    val anyLevel: Boolean get() = levels == LevelLabels.indices

    fun withLevels(range: IntRange): PickRules = copy(
        lowest = LevelLabels[range.first].takeIf { range.first > 0 },
        highest = LevelLabels[range.last].takeIf { range.last < LevelLabels.lastIndex },
    )

    /** Every chart that may come up. Utage charts never do; they are played under rules of their own. */
    fun pool(songs: List<Song>): List<SongHit> {
        val levels = LevelLabels.slice(levels).toSet()
        return songs.filter { !it.isUtage && (genres.isEmpty() || it.genre in genres) }.flatMap { song ->
            song.charts
                .filter { it.level in levels && (difficulties.isEmpty() || it.difficulty in difficulties) }
                .map { SongHit(song, it) }
        }
    }
}

/** Draws one, passing over the songs drawn just before ([recent], latest last) as long as there are others. */
fun List<SongHit>.pick(recent: List<Int>, random: Random = Random): SongHit? {
    val songs = distinctBy { it.song.id }.size
    val skipped = recent.takeLast(songs / 2).toSet()
    return filter { it.song.id !in skipped }.randomOrNull(random)
}
