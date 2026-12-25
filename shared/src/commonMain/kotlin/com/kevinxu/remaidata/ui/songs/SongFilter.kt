package com.kevinxu.remaidata.ui.songs

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import com.kevinxu.remaidata.data.model.Chart
import com.kevinxu.remaidata.data.model.ChartType
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.GameVersion
import com.kevinxu.remaidata.data.model.Genre
import com.kevinxu.remaidata.data.model.Song

enum class SortMode(val label: String) { Newest("最新"), DsDesc("定数从高到低"), DsAsc("定数从低到高"), Title("标题") }

@Immutable
data class SongFilter(
    /** Difficulty the library is viewed through: which chart each row shows, sorts and filters by. */
    val lens: Difficulty = Difficulty.MASTER,
    val genres: Set<Genre> = emptySet(),
    val versions: Set<GameVersion> = emptySet(),
    val types: Set<ChartType> = emptySet(),
    val dsMin: Float = DS_MIN,
    val dsMax: Float = DS_MAX,
    val favoritesOnly: Boolean = false,
    val sort: SortMode = SortMode.Newest,
) {
    val hasDsRange: Boolean get() = dsMin > DS_MIN || dsMax < DS_MAX

    /** Number of constraints set in the filter sheet. */
    val activeCount: Int
        get() = listOf(genres.isNotEmpty(), versions.isNotEmpty(), types.isNotEmpty(), hasDsRange, favoritesOnly).count { it }

    companion object {
        const val DS_MIN = 1f
        const val DS_MAX = 15f
        val Lenses = Difficulty.standard + Difficulty.UTAGE
    }
}

/** UI state of the song browser, hoisted above the pager so it survives tab switches. */
@Stable
class SongBrowserState {
    var query by mutableStateOf("")
    var filter by mutableStateOf(SongFilter())
    var showFilter by mutableStateOf(false)
    val searchField = FocusRequester()
}

data class SearchOptions(val aliases: Boolean, val charter: Boolean)

/** A song together with the chart its row shows. */
@Immutable
data class SongHit(val song: Song, val chart: Chart)

/** Ignores case and whitespace; pinyin keyboards insert spaces while composing ("pan do ra"). */
private fun String.searchKey(): String = filterNot(Char::isWhitespace).lowercase()

fun filterSongs(
    songs: List<Song>,
    query: String,
    filter: SongFilter,
    favorites: Set<Int>,
    options: SearchOptions,
): List<SongHit> {
    val q = query.searchKey()
    val numericId = q.toIntOrNull()
    // Someone looking for a particular song should find it even when it lacks the difficulty in view.
    val anyDifficulty = q.isNotEmpty() || filter.favoritesOnly

    fun matches(song: Song): Boolean = q.isEmpty() ||
        (numericId != null && song.id == numericId) ||
        song.title.searchKey().contains(q) ||
        song.titleKana.searchKey().contains(q) ||
        song.artist.searchKey().contains(q) ||
        (options.aliases && song.aliases.any { it.searchKey().contains(q) }) ||
        (options.charter && song.charts.any { it.charter.searchKey().contains(q) })

    val hits = songs.mapNotNull { song ->
        if (filter.favoritesOnly && song.id !in favorites) return@mapNotNull null
        if (filter.genres.isNotEmpty() && song.genre !in filter.genres) return@mapNotNull null
        if (filter.types.isNotEmpty() && song.type !in filter.types) return@mapNotNull null
        if (filter.versions.isNotEmpty() && GameVersion.of(song.version) !in filter.versions) return@mapNotNull null
        val chart = song.chart(filter.lens) ?: (if (anyDifficulty) song.charts.lastOrNull() else null) ?: return@mapNotNull null
        if (filter.hasDsRange && (chart.ds < filter.dsMin - 1e-4 || chart.ds > filter.dsMax + 1e-4)) return@mapNotNull null
        if (matches(song)) SongHit(song, chart) else null
    }
    return when (filter.sort) {
        SortMode.Newest -> hits
        SortMode.DsDesc -> hits.sortedByDescending { it.chart.ds }
        SortMode.DsAsc -> hits.sortedBy { it.chart.ds }
        SortMode.Title -> hits.sortedBy { it.song.titleKana.ifBlank { it.song.title }.lowercase() }
    }
}
