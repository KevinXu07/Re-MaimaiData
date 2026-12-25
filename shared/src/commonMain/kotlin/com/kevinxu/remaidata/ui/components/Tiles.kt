package com.kevinxu.remaidata.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.ui.theme.Mai
import top.yukonga.miuix.kmp.basic.Text

/*
 * Solid blocks that each lead to a page and already show a bit of it.
 */

val BoardGap = 10.dp
val TileShape = RoundedCornerShape(10.dp)

/** Solid block that is a button as a whole. */
@Composable
fun Tile(onClick: () -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.clip(TileShape).background(Mai.palette.fill).clickable(role = Role.Button, onClick = onClick).padding(16.dp),
        // Matters where the block is taller than its content, next to others.
        verticalArrangement = Arrangement.SpaceBetween,
        content = content,
    )
}

@Composable
fun TileHeading(title: String, note: String? = null, total: String? = null) {
    val p = Mai.palette
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = p.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (total != null) Num(total, 16.sp, Modifier.padding(start = 8.dp, end = 2.dp))
            Chevron()
        }
        if (note != null) Text(note, fontSize = 13.sp, lineHeight = 18.sp, color = p.sub, modifier = Modifier.padding(top = 2.dp))
    }
}

/** Two blocks of the same size next to each other. */
@Composable
fun SideBySide(modifier: Modifier = Modifier, first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    Row(modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(BoardGap)) {
        first(Modifier.weight(1f).fillMaxHeight())
        second(Modifier.weight(1f).fillMaxHeight())
    }
}

/** A row of [count] jackets. Null [songs] are still being worked out and leave their places marked. */
@Composable
fun JacketRow(songs: List<Song>?, count: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) { index ->
            val slot = Modifier.weight(1f).aspectRatio(1f)
            val song = songs?.getOrNull(index)
            when {
                song != null -> SongCover(song, slot)
                songs == null -> Box(slot.clip(RoundedCornerShape(6.dp)).background(Mai.palette.ink.copy(alpha = 0.06f)))
                else -> Spacer(slot)
            }
        }
    }
}
