package com.kevinxu.remaidata.data.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RatingTest {
    @Test
    fun constantIsRecoveredFromAnUnroundedRating() {
        for (ds in listOf(1.0, 7.8, 12.7, 13.9, 14.6, 15.0)) {
            for ((achievement, multiplier) in listOf(101.0 to 22.4, 100.5 to 22.4, 100.0 to 21.6, 99.2345 to 20.8, 97.0 to 20.0, 80.0 to 13.6)) {
                val rating = ds * minOf(achievement, 100.5) / 100 * multiplier
                assertEquals(ds, Rating.constant(rating, achievement), "$ds at $achievement")
                // Whether or not the bonus for an all perfect is included.
                if (achievement >= 100.0) assertEquals(ds, Rating.constant(rating + 1, achievement))
            }
        }
        assertNull(Rating.constant(0.0, 0.0))
    }
}
