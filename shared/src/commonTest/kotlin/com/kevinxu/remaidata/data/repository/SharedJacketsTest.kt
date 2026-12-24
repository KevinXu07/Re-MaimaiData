package com.kevinxu.remaidata.data.repository

import com.kevinxu.remaidata.data.model.Genre
import com.kevinxu.remaidata.data.song
import kotlin.test.Test
import kotlin.test.assertEquals

class SharedJacketsTest {
    @Test
    fun utageBorrowsTheOriginalsJacket() {
        val songs = listOf(
            song(227, image = "a.png"),
            song(110227, image = "a.png", genre = Genre.UTAGE),
            song(100998, image = "own.png", genre = Genre.UTAGE),
        ).withSharedJackets()

        assertEquals(listOf(227, 227, 100998), songs.map { it.jacketId })
        assertEquals("https://www.diving-fish.com/covers/00227.png", songs[1].coverUrl)
    }
}
