package com.kevinxu.remaidata.data.model

import com.kevinxu.remaidata.data.remote.AppJson
import com.kevinxu.remaidata.data.remote.ChartTagsResponse
import com.kevinxu.remaidata.data.song
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StrengthsTest {
    /** Players per rank, D … SSS+, on an ordinary chart and on one where everybody loses more points. */
    private val ordinary = ChartStat(dist = listOf(0, 0, 0, 0, 0, 20, 30, 150, 150, 200, 150, 150, 100, 50).map { it.toDouble() })
    private val hardForAll = ChartStat(dist = listOf(0, 0, 20, 20, 20, 120, 150, 250, 150, 100, 70, 50, 40, 10).map { it.toDouble() })

    private val trills = Pattern(1, "交互")
    private val sweeps = Pattern(2, "扫键")

    @Test
    fun achievementAndShareConvertBothWays() {
        for (share in listOf(0.01, 0.2, 0.5, 0.83, 0.99)) {
            val achievement = assertNotNull(ordinary.achievementAt(share))
            assertEquals(share, assertNotNull(ordinary.shareBelow(achievement)), 1e-6)
        }
        // 550 of 1000 players are below SS.
        assertEquals(0.55, assertNotNull(ordinary.shareBelow(99.0)), 1e-9)
        assertEquals(1.0, assertNotNull(ordinary.shareBelow(101.0)), 1e-9)
    }

    @Test
    fun chartsHardlyAnyoneHasPlayedAreNotCompared() {
        assertNull(ChartStat(dist = List(14) { 5.0 }).shareBelow(99.0))
        assertNull(ChartStat().achievementAt(0.5))
    }

    @Test
    fun findsTheScoreBelowTheUsual() {
        val strengths = assertNotNull(analyze(60) { if (it == 7) 0.1 else 0.6 })

        assertEquals(0.6, strengths.usual, 0.01)
        val found = strengths.short.single()
        assertEquals(7, found.song.id)
        assertEquals(0.1, found.share, 0.01)
        assertEquals(assertNotNull(ordinary.achievementAt(0.6)), found.reachable, 0.01)
    }

    @Test
    fun putsWhatLacksTheLeastFirst() {
        val strengths = assertNotNull(analyze(60) { if (it == 7) 0.1 else if (it == 9) 0.4 else 0.6 })

        assertEquals(listOf(9, 7), strengths.short.map { it.song.id })
        assertEquals(strengths.short, Shortfall.entries.flatMap { strengths.shortBy[it].orEmpty() })
        for (standing in strengths.short) {
            // To be reached with what the player usually does.
            assertTrue(standing.goal > standing.record.achievements && standing.goal <= standing.reachable)
            assertEquals(standing.goal, standing.record.achievements + standing.missing, 1e-9)
        }
    }

    @Test
    fun sortsShortfallsByHowMuchIsMissing() {
        assertEquals(Shortfall.Slight, Shortfall.of(0.49))
        assertEquals(Shortfall.Moderate, Shortfall.of(0.5))
        assertEquals(Shortfall.Moderate, Shortfall.of(1.99))
        assertEquals(Shortfall.Large, Shortfall.of(2.0))
        assertEquals(Shortfall.Large, Shortfall.of(60.0))
    }

    @Test
    fun namesThePatternThePlayerIsWorseAt() {
        val strengths = assertNotNull(analyze(300, tags = { listOfNotNull(1.takeIf { _ -> it % 2 == 0 }, 2.takeIf { _ -> it % 3 == 0 }) }) {
            (if (it % 2 == 0) 0.45 else 0.65) + noise(it)
        })

        val weakest = strengths.patterns.first()
        assertEquals(trills, weakest.pattern)
        assertTrue(weakest.isClear && weakest.share < strengths.usual)
        assertEquals(150, weakest.charts)
        assertTrue(strengths.patterns.none { it.pattern == sweeps && it.isClear })
    }

    @Test
    fun aPatternThatIsHardForEveryoneIsNoWeakness() {
        // The scores on every other chart are far lower, but beat as many players.
        val strengths = assertNotNull(
            analyze(300, stat = { if (it % 2 == 0) hardForAll else ordinary }, tags = { if (it % 2 == 0) listOf(1) else emptyList() }) { 0.6 + noise(it) },
        )

        assertTrue(strengths.patterns.none { it.isClear })
        assertTrue(abs(strengths.patterns.single().share - strengths.usual) < 0.04)
    }

    @Test
    fun saysNothingWithTooFewScores() {
        assertNull(analyze(20) { 0.6 })
        // Enough to compare scores, not enough to tell patterns apart.
        assertTrue(assertNotNull(analyze(80, tags = { listOf(1 + it % 2) }) { 0.6 }).patterns.isEmpty())
    }

    @Test
    fun readsTheTagsOfDxRating() {
        val response = AppJson.decodeFromString<ChartTagsResponse>(
            """
            {"tags": [
              {"id": 1, "group_id": 1, "localized_name": {"en": "Trill", "zh-Hans": "交互"}},
              {"id": 9, "group_id": 1, "localized_name": {"en": "New", "zh-Hans": "新配置"}},
              {"id": 13, "group_id": 2, "localized_name": {"zh-Hans": "诈称谱"}}
            ], "tagSongs": [
              {"song_id": "A B", "sheet_type": "dx", "sheet_difficulty": "master", "tag_id": 1, "score": 0},
              {"song_id": "A B", "sheet_type": "dx", "sheet_difficulty": "master", "tag_id": 9, "score": -1},
              {"song_id": "C", "sheet_type": "std", "sheet_difficulty": "remaster", "tag_id": 13, "score": 0},
              {"song_id": "D", "sheet_type": "utage", "sheet_difficulty": "【宴】", "tag_id": 1, "score": 0}
            ]}
            """,
        )
        val patterns = response.toPatterns(known = listOf(Pattern(1, "交互", "说明")))

        assertEquals(listOf(Pattern(1, "交互", "说明"), Pattern(9, "新配置")), patterns.patterns)
        val song = song(1, 5.0, 8.0, 11.0, 13.0, 14.0)
        assertEquals(listOf(1), patterns.of(song.copy(title = "a\u3000B"), song.charts[3]))
        // Looked at, but without a pattern; and never looked at.
        assertEquals(emptyList(), patterns.of(song.copy(title = "C", type = ChartType.SD), song.charts[4]))
        assertNull(patterns.of(song.copy(title = "C"), song.charts[4]))
        assertEquals(patterns, AppJson.decodeFromString<ChartPatterns>(AppJson.encodeToString(patterns)))
        assertFalse(patterns.isEmpty)
        assertTrue(ChartTagsResponse(emptyList(), emptyList()).toPatterns(known = patterns.patterns).isEmpty)
    }

    private fun noise(seed: Int) = Random(seed).nextDouble(-0.15, 0.15)

    /** Plays [count] songs of one chart each, beating [share] of the players on every one. */
    private fun analyze(
        count: Int,
        stat: (Int) -> ChartStat = { ordinary },
        tags: (Int) -> List<Int> = { emptyList() },
        share: (Int) -> Double,
    ): Strengths? {
        val songs = (1..count).map { song(it, 13.0 + it % 10 / 10.0) }
        val records = songs.map {
            Record(achievements = stat(it.id).achievementAt(share(it.id))!!, ds = it.charts[0].ds, levelIndex = 0, songId = it.id)
        }
        val patterns = ChartPatterns(listOf(trills, sweeps), songs.associate { ChartPatterns.key(it.title, it.type, 0) to tags(it.id) })
        return Strengths.from(songs.associateBy { it.id }, records, songs.associate { it.id to listOf(stat(it.id)) }, patterns)
    }
}
