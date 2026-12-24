package com.kevinxu.remaidata.ui.songs

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kevinxu.remaidata.data.model.ChartType
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.GameVersion
import com.kevinxu.remaidata.data.model.Genre
import com.kevinxu.remaidata.data.model.Song

enum class SortMode(val label: String) { Newest("最新"), DsDesc("定数 ↓"), DsAsc("定数 ↑"), Title("标题") }

@Immutable
data class SongFilter(
    val genres: Set<Genre> = emptySet(),
    val versions: Set<GameVersion> = emptySet(),
    val types: Set<ChartType> = emptySet(),
    /** Difficulty the constant range applies to; null = any chart of the song. */
    val difficulty: Difficulty? = null,
    val dsMin: Float = DS_MIN,
    val dsMax: Float = DS_MAX,
    val favoritesOnly: Boolean = false,
    val sort: SortMode = SortMode.Newest,
) {
    val hasDsRange: Boolean get() = dsMin > DS_MIN || dsMax < DS_MAX

    /** Number of active constraints, shown as a badge on the filter button. */
    val activeCount: Int
        get() = listOf(genres.isNotEmpty(), versions.isNotEmpty(), types.isNotEmpty(), hasDsRange, favoritesOnly, difficulty != null)
            .count { it }

    companion object {
        const val DS_MIN = 1f
        const val DS_MAX = 15f
    }
}

/** UI state of the song browser, hoisted above the pager so it survives tab switches. */
@Stable
class SongBrowserState {
    var query by mutableStateOf("")
    var filter by mutableStateOf(SongFilter())
    var showFilter by mutableStateOf(false)
}

data class SearchOptions(val aliases: Boolean, val charter: Boolean)

/** Ignores case and whitespace; pinyin keyboards insert spaces while composing ("pan do ra"). */
private fun String.searchKey(): String = filterNot(Char::isWhitespace).lowercase()

fun filterSongs(
    songs: List<Song>,
    query: String,
    filter: SongFilter,
    favorites: Set<Int>,
    options: SearchOptions,
): List<Song> {
    val q = query.searchKey()
    val numericId = q.toIntOrNull()
    val result = songs.filter { song ->
        if (filter.favoritesOnly && song.id !in favorites) return@filter false
        if (filter.genres.isNotEmpty() && song.genre !in filter.genres) return@filter false
        if (filter.types.isNotEmpty() && song.type !in filter.types) return@filter false
        if (filter.versions.isNotEmpty() && GameVersion.of(song.version) !in filter.versions) return@filter false
        if (filter.hasDsRange || filter.difficulty != null) {
            val charts = filter.difficulty?.let { d -> listOfNotNull(song.chart(d)) } ?: song.charts
            if (charts.none { it.ds >= filter.dsMin - 1e-6 && it.ds <= filter.dsMax + 1e-6 }) return@filter false
        }
        if (q.isEmpty()) return@filter true
        if (numericId != null && song.id == numericId) return@filter true
        song.title.searchKey().contains(q) ||
            song.titleKana.searchKey().contains(q) ||
            song.artist.searchKey().contains(q) ||
            (options.aliases && song.aliases.any { it.searchKey().contains(q) }) ||
            (options.charter && song.charts.any { it.charter.searchKey().contains(q) })
    }
    val dsKey: (Song) -> Double = { s -> filter.difficulty?.let { s.chart(it)?.ds } ?: s.maxDs }
    return when (filter.sort) {
        SortMode.Newest -> result
        SortMode.DsDesc -> result.sortedByDescending(dsKey)
        SortMode.DsAsc -> result.sortedBy(dsKey)
        SortMode.Title -> result.sortedBy { it.titleKana.ifBlank { it.title }.lowercase() }
    }
}
