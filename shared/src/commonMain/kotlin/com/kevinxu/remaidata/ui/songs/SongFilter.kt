package com.kevinxu.remaidata.ui.songs

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kevinxu.remaidata.data.model.Chart
import com.kevinxu.remaidata.data.model.ChartType
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.GameVersion
import com.kevinxu.remaidata.data.model.Genre
import com.kevinxu.remaidata.data.model.Rank
import com.kevinxu.remaidata.data.model.Record
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.ui.components.formatDs

/** [byScore] needs the scores of a player; charts they have not played come last. */
enum class SortMode(val label: String, val byScore: Boolean = false) {
    Newest("最新"),
    DsDesc("定数从高到低"),
    DsAsc("定数从低到高"),
    ScoreDesc("达成率从高到低", byScore = true),
    ScoreAsc("达成率从低到高", byScore = true),
    Title("标题"),
}

/** What the player has yet to do on a chart. All but [Playing] are about charts they have played. */
enum class ToDo(val label: String) {
    Playing("未游玩"),
    SSS("未到 SSS"),
    SSSP("未到 SSS+"),
    FullCombo("未 FC"),
    AllPerfect("未 AP"),
    ;

    fun isLeft(record: Record?): Boolean = when (this) {
        Playing -> record == null
        SSS -> record != null && record.achievements < Rank.SSS.minAchievement
        SSSP -> record != null && record.achievements < Rank.SSSP.minAchievement
        FullCombo -> record != null && record.comboLabel == null
        AllPerfect -> record != null && !record.isAllPerfect
    }
}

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
    /** Charts with any of these left. */
    val toDo: Set<ToDo> = emptySet(),
    val sort: SortMode = SortMode.Newest,
) {
    val hasDsRange: Boolean get() = dsMin > DS_MIN || dsMax < DS_MAX

    /** Whether the list depends on the chart each row shows, and not only on the song. */
    val looksAtCharts: Boolean get() = hasDsRange || toDo.isNotEmpty() || (sort != SortMode.Newest && sort != SortMode.Title)

    /** Whether songs may be missing from the list because of this. */
    val narrows: Boolean get() = copy(lens = Difficulty.MASTER, sort = SortMode.Newest) != SongFilter()

    /** Everything the list is narrowed down or ordered by, one by one. */
    val conditions: List<Condition>
        get() = buildList {
            if (sort != SortMode.Newest) add(Condition(sort.label) { it.copy(sort = SortMode.Newest) })
            toDo.sorted().forEach { one -> add(Condition(one.label) { it.copy(toDo = it.toDo - one) }) }
            if (hasDsRange) {
                add(Condition("定数 ${formatDs(dsMin.toDouble())} – ${formatDs(dsMax.toDouble())}") { it.copy(dsMin = DS_MIN, dsMax = DS_MAX) })
            }
            if (favoritesOnly) add(Condition("只看收藏") { it.copy(favoritesOnly = false) })
            types.sorted().forEach { one -> add(Condition(one.label) { it.copy(types = it.types - one) }) }
            genres.sorted().forEach { one -> add(Condition(one.label) { it.copy(genres = it.genres - one) }) }
            versions.sorted().forEach { one -> add(Condition(one.shortTitle) { it.copy(versions = it.versions - one) }) }
        }

    /** What is left of this when there are no scores to look at. */
    fun withoutScores(): SongFilter = copy(toDo = emptySet(), sort = if (sort.byScore) SortMode.Newest else sort)

    companion object {
        const val DS_MIN = 1f
        const val DS_MAX = 15f
        val Lenses = Difficulty.standard + Difficulty.UTAGE
    }
}

/** One part of a [SongFilter]; [lift] takes it out of one. */
@Immutable
class Condition(val label: String, val lift: (SongFilter) -> SongFilter)

/** UI state of the song browser, hoisted above the pager so it survives tab switches. */
@Stable
class SongBrowserState {
    var query by mutableStateOf("")
    var filter by mutableStateOf(SongFilter())
    var showFilter by mutableStateOf(false)
}

data class SearchOptions(val aliases: Boolean, val charter: Boolean)

/** What led to a song, where its name and artist do not show it. */
@Immutable
data class FoundBy(val label: String, val text: String)

/** A row of the library. */
@Immutable
data class FoundSong(val song: Song, val chart: Chart, val by: FoundBy? = null)

/** The rows that share a constant, or a level in the case of utage. */
@Immutable
data class Shelf(val label: String, val songs: List<FoundSong>)

/** Null where the rows are not in the order of their constants. */
fun List<FoundSong>.shelves(sort: SortMode): List<Shelf>? = when (sort) {
    SortMode.DsDesc, SortMode.DsAsc -> groupBy { it.chart.constantLabel }.map { (label, songs) -> Shelf(label, songs) }
    else -> null
}

/** Utage charts have no constant of their own. */
val Chart.constantLabel: String get() = if (isUtage) level else formatDs(ds)

/** How a search found a song. The lower the [rank], the more likely it is the one that was meant. */
private class Match(val rank: Int, val by: FoundBy? = null)

/** Ignores case and whitespace; pinyin keyboards insert spaces while composing ("pan do ra"). */
private fun String.searchKey(): String = filterNot(Char::isWhitespace).lowercase()

private fun Song.match(q: String, shown: Chart, options: SearchOptions): Match? {
    if (q.isEmpty()) return Match(0)
    val name = title.searchKey()
    if (name == q) return Match(0)
    if (id == q.toIntOrNull()) return Match(1)
    val known = if (options.aliases) aliases.filter { it.searchKey().contains(q) }.minByOrNull { it.length } else null
    val byAlias = known?.takeUnless { name.contains(q) }?.let { FoundBy("别名", it) }
    if (known?.searchKey() == q) return Match(2, byAlias)
    if (name.startsWith(q)) return Match(3)
    if (name.contains(q) || titleKana.searchKey().contains(q)) return Match(4)
    if (known != null) return Match(5, byAlias)
    if (artist.searchKey().contains(q)) return Match(6)
    if (!options.charter) return null
    val charted = (listOf(shown) + charts).firstOrNull { it.charter.searchKey().contains(q) } ?: return null
    return Match(7, FoundBy(if (charted == shown) "谱师" else "${charted.difficulty.label} 谱师", charted.charter))
}

/** [recordOf] gives the player's score on a chart, for the parts of [filter] that ask for it. */
fun filterSongs(
    songs: List<Song>,
    query: String,
    filter: SongFilter,
    favorites: Set<Int>,
    options: SearchOptions,
    recordOf: (Song, Chart) -> Record? = { _, _ -> null },
): List<FoundSong> {
    val q = query.searchKey()
    // Someone looking for a particular song should find it even when it lacks the difficulty in view.
    val anyDifficulty = q.isNotEmpty() || filter.favoritesOnly

    val found = songs.mapNotNull { song ->
        if (filter.favoritesOnly && song.id !in favorites) return@mapNotNull null
        if (filter.genres.isNotEmpty() && song.genre !in filter.genres) return@mapNotNull null
        if (filter.types.isNotEmpty() && song.type !in filter.types) return@mapNotNull null
        if (filter.versions.isNotEmpty() && GameVersion.of(song.version) !in filter.versions) return@mapNotNull null
        val chart = song.chart(filter.lens) ?: (if (anyDifficulty) song.charts.lastOrNull() else null) ?: return@mapNotNull null
        if (filter.hasDsRange && (chart.ds < filter.dsMin - 1e-4 || chart.ds > filter.dsMax + 1e-4)) return@mapNotNull null
        if (filter.toDo.isNotEmpty() && recordOf(song, chart).let { record -> filter.toDo.none { it.isLeft(record) } }) return@mapNotNull null
        song.match(q, chart, options)?.let { match -> match.rank to FoundSong(song, chart, match.by) }
    }
    val hits = found.map { it.second }
    fun score(hit: FoundSong) = recordOf(hit.song, hit.chart)?.achievements
    return when (filter.sort) {
        // Also what nobody has chosen: a search then starts with what comes closest to it.
        SortMode.Newest -> if (q.isEmpty()) hits else found.sortedBy { it.first }.map { it.second }
        SortMode.DsDesc -> hits.sortedByDescending { it.chart.ds }
        SortMode.DsAsc -> hits.sortedBy { it.chart.ds }
        SortMode.ScoreDesc -> hits.sortedByDescending { score(it) ?: -1.0 }
        SortMode.ScoreAsc -> hits.sortedBy { score(it) ?: Double.MAX_VALUE }
        SortMode.Title -> hits.sortedBy { it.song.titleKana.ifBlank { it.song.title }.lowercase() }
    }
}
