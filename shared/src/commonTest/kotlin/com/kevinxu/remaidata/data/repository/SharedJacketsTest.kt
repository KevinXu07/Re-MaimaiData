package com.kevinxu.remaidata.data.repository

import com.kevinxu.remaidata.data.model.ChartType
import com.kevinxu.remaidata.data.model.Genre
import com.kevinxu.remaidata.data.model.Song
import kotlin.test.Test
import kotlin.test.assertEquals

class SharedJacketsTest {
    @Test
    fun utageBorrowsTheOriginalsJacket() {
        val songs = listOf(
            song(227, "a.png"),
            song(110227, "a.png", Genre.UTAGE),
            song(100998, "own.png", Genre.UTAGE),
        ).withSharedJackets()

        assertEquals(listOf(227, 227, 100998), songs.map { it.jacketId })
        assertEquals("https://www.diving-fish.com/covers/00227.png", songs[1].coverUrl)
    }

    private fun song(id: Int, image: String, genre: Genre = Genre.entries.first { it != Genre.UTAGE }) = Song(
        id = id, title = "", titleKana = "", artist = "", imageUrl = image, genre = genre, bpm = 0, version = "",
        type = ChartType.DX, isNew = false, utageKanji = null, utageComment = null, isBuddy = false,
        aliases = emptyList(), charts = emptyList(),
    )
}
