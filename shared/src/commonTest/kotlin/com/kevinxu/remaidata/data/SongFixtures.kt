package com.kevinxu.remaidata.data

import com.kevinxu.remaidata.data.model.Chart
import com.kevinxu.remaidata.data.model.ChartType
import com.kevinxu.remaidata.data.model.Difficulty
import com.kevinxu.remaidata.data.model.Genre
import com.kevinxu.remaidata.data.model.Notes
import com.kevinxu.remaidata.data.model.Song

/** Song with one chart per constant in [ds], starting from BASIC. */
fun song(
    id: Int,
    vararg ds: Double,
    image: String = "",
    genre: Genre = Genre.MAIMAI,
    isNew: Boolean = false,
) = Song(
    id = id, title = "$id", titleKana = "", artist = "", imageUrl = image, genre = genre, bpm = 0, version = "",
    type = ChartType.DX, isNew = isNew, utageKanji = null, utageComment = null, isBuddy = false, aliases = emptyList(),
    charts = ds.mapIndexed { i, value ->
        Chart(i, Difficulty.fromLevelIndex(i), value, null, "", "", Notes(0, 0, 0, 0, 0))
    },
)
