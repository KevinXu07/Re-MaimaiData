package com.kevinxu.remaidata.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

/** Hands a finished picture over to the system as a PNG file. */
interface PictureExporter {
    /** Adds the picture to the photo library. False if that failed or the user did not allow it. */
    suspend fun save(picture: ImageBitmap, name: String): Boolean

    /** Opens the system share sheet. False if the picture could not be prepared. */
    suspend fun share(picture: ImageBitmap, name: String): Boolean
}

@Composable
expect fun rememberPictureExporter(): PictureExporter
