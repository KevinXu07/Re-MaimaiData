package com.kevinxu.remaidata.data.model

import com.kevinxu.remaidata.data.remote.AppJson
import com.kevinxu.remaidata.data.song
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PickRulesTest {
    private fun songWith(id: Int, vararg levels: String, genre: Genre = Genre.MAIMAI): Song {
        val plain = song(id, *DoubleArray(levels.size) { 1.0 }, genre = genre)
        return plain.copy(charts = plain.charts.mapIndexed { i, chart -> chart.copy(level = levels[i]) })
    }

    private val songs = listOf(
        songWith(1, "3", "6", "9+", "12+"),
        songWith(2, "4", "7+", "11", "13+", "14", genre = Genre.TOUHOU),
        songWith(3, "5", "8", "12", "14+", genre = Genre.POPS),
        songWith(100_001, "13+", genre = Genre.UTAGE),
    )

    private fun PickRules.found() = pool(songs).map { it.song.id to it.chart.level }

    @Test
    fun startsWithEveryMasterChart() {
        assertEquals(listOf(1 to "12+", 2 to "13+", 3 to "14+"), PickRules().found())
    }

    @Test
    fun emptySetsLeaveEverythingButUtageIn() {
        assertEquals(13, PickRules(difficulties = emptySet()).found().size)
    }

    @Test
    fun combinesDifficultyLevelAndGenre() {
        val rules = PickRules(difficulties = emptySet(), lowest = "11", highest = "14")
        assertEquals(listOf(1 to "12+", 2 to "11", 2 to "13+", 2 to "14", 3 to "12"), rules.found())
        assertEquals(listOf(2 to "13+", 2 to "14"), rules.copy(difficulties = setOf(Difficulty.MASTER, Difficulty.REMASTER), genres = setOf(Genre.TOUHOU)).found())
        assertEquals(emptyList(), rules.copy(genres = setOf(Genre.VARIETY)).found())
    }

    @Test
    fun outermostLevelsMeanNoLimit() {
        assertTrue(PickRules().anyLevel)
        val high = PickRules().withLevels(LevelLabels.indexOf("13")..LevelLabels.lastIndex)
        assertEquals("13" to null, high.lowest to high.highest)
        assertEquals(PickRules(), high.withLevels(LevelLabels.indices))
    }

    @Test
    fun survivesBeingSaved() {
        val rules = PickRules(setOf(Difficulty.EXPERT), setOf(Genre.ONGEKI_CHUNI), "12", "13+")
        assertEquals(rules, AppJson.decodeFromString(PickRules.serializer(), AppJson.encodeToString(PickRules.serializer(), rules)))
    }

    @Test
    fun passesOverRecentSongsWhileThereAreOthers() {
        val pool = PickRules().pool(songs)
        repeat(50) { seed -> assertTrue(pool.pick(listOf(1, 2), Random(seed))!!.song.id != 2) }
        assertEquals(2, pool.filter { it.song.id == 2 }.pick(listOf(2))?.song?.id)
        assertNull(emptyList<SongHit>().pick(emptyList()))
    }
}
