package com.kevinxu.remaidata.data.model

import kotlin.test.Test
import kotlin.test.assertEquals

class RecordTest {
    private fun stars(dxScore: Int, max: Int) =
        Record(achievements = 100.0, ds = 13.0, dxScore = dxScore, levelIndex = 3, songId = 1).dxStars(max)

    @Test
    fun eachStarStartsAtItsShareOfTheHighestScore() {
        assertEquals(
            listOf(0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5),
            listOf(849, 850, 899, 900, 929, 930, 949, 950, 969, 970, 1000).map { stars(it, 1000) },
        )
    }

    @Test
    fun aShareIsNotRoundedUp() {
        // 2997 * 0.9 = 2697.3
        assertEquals(1, stars(2697, 2997))
        assertEquals(2, stars(2698, 2997))
    }

    @Test
    fun aScoreThatDoesNotFitTheChartGetsNoStars() {
        assertEquals(0, stars(1526, 924))
        assertEquals(0, stars(0, 924))
        assertEquals(0, stars(0, 0))
    }
}
