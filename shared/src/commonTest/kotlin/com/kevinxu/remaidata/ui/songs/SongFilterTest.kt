package com.kevinxu.remaidata.ui.songs

import com.kevinxu.remaidata.data.model.Chart
import com.kevinxu.remaidata.data.model.ChartType
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.GameVersion
import com.kevinxu.remaidata.data.model.Genre
import com.kevinxu.remaidata.data.model.Record
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.data.song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SongFilterTest {
    private val options = SearchOptions(aliases = true, charter = true)

    private fun named(id: Int, title: String, artist: String = "", aliases: List<String> = emptyList(), charters: List<String> = emptyList()): Song {
        val plain = song(id, 5.0, 8.0, 11.0, 13.0 + id / 10.0)
        return plain.copy(
            title = title,
            artist = artist,
            aliases = aliases,
            charts = plain.charts.mapIndexed { i, chart -> chart.copy(charter = charters.getOrElse(i) { "" }) },
        )
    }

    private fun List<Song>.search(query: String, filter: SongFilter = SongFilter(), options: SearchOptions = this@SongFilterTest.options) =
        filterSongs(this, query, filter, emptySet(), options)

    @Test
    fun aSearchStartsWithTheClosestSong() {
        val songs = listOf(
            named(6, "共鳴", artist = "SADA 2Future"),
            named(5, "Beautiful Future", aliases = listOf("美丽未来")),
            named(4, "Future Beats"),
            named(3, "Star", aliases = listOf("future star")),
            named(2, "Sky", aliases = listOf("future")),
            named(1, "Future"),
        )
        assertEquals(listOf(1, 2, 4, 5, 3, 6), songs.search("fu ture").map { it.song.id })
        // Whoever has chosen an order gets that one.
        assertEquals(listOf(6, 5, 4, 3, 2, 1), songs.search("future", SongFilter(sort = SortMode.DsDesc)).map { it.song.id })
        // Without a search nothing moves.
        assertEquals(songs.map { it.id }, songs.search("").map { it.song.id })
    }

    @Test
    fun saysWhatLedToASongWhenItsNameDoesNot() {
        val songs = listOf(
            named(3, "AFTER PANDORA", aliases = listOf("潘多拉之后", "后潘")),
            named(2, "潘神", aliases = listOf("潘")),
            named(1, "Star", artist = "潘"),
        )
        val found = songs.search("潘").associate { it.song.id to it.by }
        assertEquals(mapOf(2 to null, 3 to FoundBy("别名", "后潘"), 1 to null), found)
        assertEquals(listOf(2, 1), songs.search("潘", options = options.copy(aliases = false)).map { it.song.id })
    }

    @Test
    fun namesTheDifficultyOfAnotherChartByTheCharter() {
        val songs = listOf(named(1, "Star", charters = listOf("", "", "Jack", "ロシェ")))
        assertEquals(FoundBy("谱师", "ロシェ"), songs.search("ロシェ").single().by)
        assertEquals(FoundBy("EXPERT 谱师", "Jack"), songs.search("jack").single().by)
        assertEquals(emptyList(), songs.search("jack", options = options.copy(charter = false)))
    }

    private val scores = mapOf(
        1 to record(1, 100.7, "ap"),
        2 to record(2, 100.5, "fcp"),
        3 to record(3, 100.0, ""),
        4 to record(4, 97.0, "fc"),
        // 5 has not been played.
    )
    private val played = (5 downTo 1).map { named(it, "Song $it") }

    private fun record(id: Int, achievements: Double, fc: String) = Record(achievements = achievements, ds = 13.0, fc = fc, levelIndex = 3, songId = id)

    private fun recordOf(song: Song, chart: Chart) = scores[song.id].takeIf { chart.difficulty == Difficulty.MASTER }

    private fun ids(filter: SongFilter) = filterSongs(played, "", filter, emptySet(), options, ::recordOf).map { it.song.id }

    @Test
    fun findsWhatThePlayerHasLeft() {
        fun left(vararg toDo: ToDo) = ids(SongFilter(toDo = toDo.toSet()))
        assertEquals(listOf(5), left(ToDo.Playing))
        assertEquals(listOf(4), left(ToDo.SSS))
        assertEquals(listOf(4, 3), left(ToDo.SSSP))
        assertEquals(listOf(3), left(ToDo.FullCombo))
        assertEquals(listOf(4, 3, 2), left(ToDo.AllPerfect))
        // Any of them will do, as with genres and versions.
        assertEquals(listOf(5, 4, 3), left(ToDo.Playing, ToDo.SSSP))
        // It is about the chart in view.
        assertEquals(listOf(5, 4, 3, 2, 1), ids(SongFilter(lens = Difficulty.EXPERT, toDo = setOf(ToDo.Playing))))
    }

    @Test
    fun sortsByScoreWithTheRestAtTheEnd() {
        assertEquals(listOf(1, 2, 3, 4, 5), ids(SongFilter(sort = SortMode.ScoreDesc)))
        assertEquals(listOf(4, 3, 2, 1, 5), ids(SongFilter(sort = SortMode.ScoreAsc)))
    }

    @Test
    fun forgetsAboutScoresWhenThereAreNone() {
        val filter = SongFilter(favoritesOnly = true, toDo = setOf(ToDo.SSS), sort = SortMode.ScoreAsc)
        assertEquals(SongFilter(favoritesOnly = true), filter.withoutScores())
        assertEquals(SortMode.DsAsc, filter.copy(sort = SortMode.DsAsc).withoutScores().sort)
    }

    @Test
    fun knowsWhetherItLeavesSongsOut() {
        assertFalse(SongFilter(lens = Difficulty.EXPERT, sort = SortMode.DsDesc).narrows)
        assertTrue(SongFilter(dsMin = 13f).narrows)
        assertTrue(SongFilter(toDo = setOf(ToDo.Playing)).narrows)
    }

    @Test
    fun namesEachConditionAndLiftsItAlone() {
        val filter = SongFilter(
            lens = Difficulty.EXPERT,
            genres = setOf(Genre.TOUHOU, Genre.POPS),
            versions = setOf(GameVersion.DX2026),
            types = setOf(ChartType.DX),
            dsMin = 13.6f,
            dsMax = 14f,
            favoritesOnly = true,
            toDo = setOf(ToDo.SSSP),
            sort = SortMode.DsDesc,
        )
        assertEquals(
            listOf("定数从高到低", "未到 SSS+", "定数 13.6 – 14.0", "只看收藏", "DX", "流行&动漫", "东方Project", "2026"),
            filter.conditions.map { it.label },
        )
        for (condition in filter.conditions) {
            val left = condition.lift(filter).conditions.map { it.label }
            assertEquals(filter.conditions.map { it.label } - condition.label, left)
        }
        assertEquals(SongFilter(lens = Difficulty.EXPERT), filter.conditions.fold(filter) { rest, condition -> condition.lift(rest) })
        assertEquals(emptyList(), SongFilter(lens = Difficulty.EXPERT).conditions)
    }

    @Test
    fun labelsOfConditionsAreUnique() {
        val all = SongFilter(
            genres = Genre.entries.toSet(), versions = GameVersion.entries.toSet(), types = ChartType.entries.toSet(),
            dsMin = 2f, favoritesOnly = true, toDo = ToDo.entries.toSet(), sort = SortMode.DsAsc,
        )
        assertEquals(all.conditions.size, all.conditions.map { it.label }.toSet().size)
    }

    @Test
    fun putsSongsOfTheSameConstantOnAShelf() {
        val songs = listOf(song(1, 0.0, 0.0, 0.0, 13.7), song(2, 0.0, 0.0, 0.0, 14.0), song(3, 0.0, 0.0, 0.0, 13.7), song(4, 0.0, 0.0, 0.0, 9.9))
        fun shelves(sort: SortMode) = songs.search("", SongFilter(sort = sort)).shelves(sort)?.map { shelf -> shelf.label to shelf.songs.map { it.song.id } }
        assertEquals(listOf("14.0" to listOf(2), "13.7" to listOf(1, 3), "9.9" to listOf(4)), shelves(SortMode.DsDesc))
        assertEquals(listOf("9.9" to listOf(4), "13.7" to listOf(1, 3), "14.0" to listOf(2)), shelves(SortMode.DsAsc))
        assertEquals(null, shelves(SortMode.Newest))
    }
}
