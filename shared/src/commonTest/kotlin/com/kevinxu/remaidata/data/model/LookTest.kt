package com.kevinxu.remaidata.data.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LookTest {
    @Test
    fun framesChangeAtTheBoundsOfTheGame() {
        assertEquals(RatingFrame.White, RatingFrame.of(0))
        assertEquals(RatingFrame.White, RatingFrame.of(999))
        assertEquals(RatingFrame.Blue, RatingFrame.of(1000))
        assertEquals(RatingFrame.Purple, RatingFrame.of(11999))
        assertEquals(RatingFrame.Bronze, RatingFrame.of(12000))
        assertEquals(RatingFrame.Gold, RatingFrame.of(14499))
        assertEquals(RatingFrame.Platinum, RatingFrame.of(14500))
        assertEquals(RatingFrame.Rainbow, RatingFrame.of(16130))
    }

    @Test
    fun ranksAreAsManyAsTheirPictures() {
        assertEquals(24, COURSES.size)
        assertEquals(listOf("初学者", "十段", "真传", "真初段", "里皆传"), listOf(0, 10, 11, 12, 23).map { COURSES[it] })
        assertEquals(26, GRADES.size)
        assertEquals(listOf("B5", "A3", "SSS1", "LEGEND"), listOf(0, 7, 24, 25).map { GRADES[it] })
    }

    @Test
    fun platesGoByEitherScript() {
        val plates = listOf(LookItem(1, "真極"), LookItem(2, "櫻将"), LookItem(3, "覇者"), LookItem(4, "舞舞"))
        assertEquals(1, plates.plateNamed("真极")?.id)
        assertEquals(1, plates.plateNamed("真極")?.id)
        assertEquals(2, plates.plateNamed("樱将")?.id)
        assertEquals(3, plates.plateNamed("霸者")?.id)
        assertNull(plates.plateNamed("暁神"))
        assertNull(plates.plateNamed(" "))
    }
}
