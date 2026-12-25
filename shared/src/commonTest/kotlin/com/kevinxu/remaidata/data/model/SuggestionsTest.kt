package com.kevinxu.remaidata.data.model

import com.kevinxu.remaidata.data.song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SuggestionsTest {
    /** A full old list of 14.0 charts at SSS+ (315 each): the floor any other old chart has to beat. */
    private val base = (1..35).map { song(it, 14.0) }
    private val baseRecords = base.map { record(it, 100.6) }

    @Test
    fun nearMissComesBeforeDistantTarget() {
        val near = song(101, 14.5)
        val far = song(102, 14.5)
        val found = suggest(listOf(far, near), listOf(record(near, 100.48), record(far, 99.0)))

        assertEquals(listOf(101, 102), found.map { it.song.id })
        assertEquals(Rank.SSSP, found.first().target)
        assertEquals(Rating.single(14.5, 100.5) - 315, found.first().gain)
    }

    @Test
    fun leavesOutChartsThatCannotRaiseTheTotal() {
        val easy = song(101, 13.0)
        val done = song(102, 14.8)
        val utage = song(100103, 15.0, genre = Genre.UTAGE)
        assertTrue(suggest(listOf(easy, done, utage), listOf(record(easy, 99.9), record(done, 100.5))).isEmpty())
    }

    @Test
    fun unplayedChartsAreJudgedByScoresAtTheSameDifficulty() {
        val close = song(101, 14.1)
        val unknown = song(102, 15.0)
        val found = suggest(listOf(close, unknown))

        assertEquals(listOf(101), found.map { it.song.id })
        assertNull(found.single().record)
        assertEquals(100.6, found.single().expected)
    }

    @Test
    fun fittedConstantDecidesOnlyWithEnoughPlayers() {
        val song = song(101, 15.0)
        fun stats(players: Double) = mapOf(101 to listOf(ChartStat(cnt = players, fitDiff = 14.0)))

        assertEquals(1, suggest(listOf(song), stats = stats(5000.0)).size)
        assertEquals(0, suggest(listOf(song), stats = stats(5.0)).size)
    }

    @Test
    fun plansKeepChartsWithAndWithoutAScoreApart() {
        val played = song(101, 14.5)
        val fresh = song(102, 14.2)
        val records = baseRecords + record(played, 100.4)
        val plans = Plans.of((base + played + fresh).associateBy { it.id }, records, emptyMap())

        assertEquals(listOf(101), plans.played.charts.map { it.song.id })
        assertEquals(listOf(102), plans.unplayed.charts.map { it.song.id })
        assertEquals(plans.total + plans.played.charts.single().gain, plans.played.totalAfter)
    }

    @Test
    fun totalCountsEveryReplacedChartOnce() {
        val a = song(101, 14.5)
        val b = song(102, 14.6)
        val records = baseRecords + record(a, 100.4) + record(b, 100.4)
        val found = suggest(listOf(a, b), listOf(record(a, 100.4), record(b, 100.4)))
        val total = Suggestions.totalAfter(found, records) { false }

        // Each one takes a different place in the list, so the gains simply add up.
        assertEquals(best(records).total + found.sumOf { it.gain }, total)
        assertFalse(found.isEmpty())
    }

    private fun record(song: Song, achievement: Double) =
        Record(achievements = achievement, ds = song.charts[0].ds, levelIndex = 0, songId = song.id)

    private fun best(records: List<Record>) = Best50.from(records) { false }

    private fun suggest(songs: List<Song>, records: List<Record> = emptyList(), stats: Map<Int, List<ChartStat>> = emptyMap()) =
        (baseRecords + records).let { Suggestions.from(base + songs, it, stats, best(it)) }
}
