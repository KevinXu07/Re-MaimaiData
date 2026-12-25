package com.kevinxu.remaidata.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.kevinxu.remaidata.ui.main.hasSystemBottomBar
import com.kevinxu.remaidata.ui.theme.Mai
import com.kevinxu.remaidata.ui.theme.OffGlow
import top.yukonga.miuix.kmp.overlay.OverlayBottomSheet
import top.yukonga.miuix.kmp.overlay.OverlayDialog
import top.yukonga.miuix.kmp.window.WindowBottomSheet
import top.yukonga.miuix.kmp.window.WindowDialog

/*
 * Drawn as part of the page by default. The system's bottom bar lies above everything on the page, so where there
 * is one, sheets and dialogs need a window of their own to cover it.
 */

@Composable
fun Sheet(show: Boolean, onDismiss: () -> Unit, content: @Composable () -> Unit) = OffGlow {
    val color = Mai.palette.sheet
    val corner = 16.dp
    val margin = DpSize(PageMargin, 0.dp)
    if (hasSystemBottomBar) {
        WindowBottomSheet(show, backgroundColor = color, cornerRadius = corner, insideMargin = margin, onDismissRequest = onDismiss, content = content)
    } else {
        OverlayBottomSheet(show, backgroundColor = color, cornerRadius = corner, insideMargin = margin, onDismissRequest = onDismiss, content = content)
    }
}

/** A question with its [answers] side by side. */
@Composable
fun Question(show: Boolean, title: String, summary: String?, onDismiss: () -> Unit, answers: @Composable RowScope.() -> Unit) = OffGlow {
    val color = Mai.palette.sheet
    val content = @Composable {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), content = answers)
    }
    if (hasSystemBottomBar) {
        WindowDialog(show, title = title, summary = summary, backgroundColor = color, onDismissRequest = onDismiss, content = content)
    } else {
        OverlayDialog(show, title = title, summary = summary, backgroundColor = color, onDismissRequest = onDismiss, content = content)
    }
}
