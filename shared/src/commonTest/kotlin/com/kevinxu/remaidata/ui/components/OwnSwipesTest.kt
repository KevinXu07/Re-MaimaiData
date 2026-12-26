package com.kevinxu.remaidata.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

class OwnSwipesTest {
    private val swipes = OwnSwipes()

    private fun scroll(taken: Float, left: Float, source: NestedScrollSource = NestedScrollSource.UserInput) =
        swipes.onPostScroll(Offset(taken, 0f), Offset(left, 0f), source).x

    @Test
    fun keepsWhatIsLeftOfASwipeThatMovedTheRow() {
        assertEquals(0f, scroll(taken = -10f, left = 0f))
        assertEquals(-6f, scroll(taken = -4f, left = -6f))
        assertEquals(-10f, scroll(taken = 0f, left = -10f))
    }

    @Test
    fun letsASwipeFromTheEndThrough() = runBlocking {
        scroll(taken = -4f, left = -6f)
        assertEquals(Velocity.Zero, swipes.onPreFling(Velocity(-500f, 0f)))
        assertEquals(0f, scroll(taken = -4f, left = -6f, source = NestedScrollSource.SideEffect))
        assertEquals(0f, scroll(taken = 0f, left = -10f))
    }
}
