package com.kevinxu.remaidata.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity

/**
 * For a row that scrolls sideways on one of the main pages: a swipe that has moved the row does not go on to turn the
 * page when the row comes to its end. A swipe that starts there does.
 */
@Composable
fun Modifier.ownSwipes(): Modifier = nestedScroll(remember { OwnSwipes() })

internal class OwnSwipes : NestedScrollConnection {
    private var moved = false

    // What is left of a fling is of no concern here: the pager does not take it, and ends it.
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (source != NestedScrollSource.UserInput) return Offset.Zero
        if (consumed.x != 0f) moved = true
        return if (moved) Offset(available.x, 0f) else Offset.Zero
    }

    /** The finger is up. */
    override suspend fun onPreFling(available: Velocity): Velocity {
        moved = false
        return Velocity.Zero
    }
}
