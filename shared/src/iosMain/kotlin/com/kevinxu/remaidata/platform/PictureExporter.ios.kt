package com.kevinxu.remaidata.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toPath
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSData
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.create
import platform.Photos.PHAccessLevelAddOnly
import platform.Photos.PHAssetCreationRequest
import platform.Photos.PHAssetResourceTypePhoto
import platform.Photos.PHAuthorizationStatusAuthorized
import platform.Photos.PHAuthorizationStatusLimited
import platform.Photos.PHPhotoLibrary
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController
import kotlin.coroutines.resume

@Composable
actual fun rememberPictureExporter(): PictureExporter {
    val host = LocalUIViewController.current
    return remember(host) { IosPictureExporter(host) }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private class IosPictureExporter(private val host: UIViewController) : PictureExporter {

    override suspend fun save(picture: ImageBitmap, name: String): Boolean {
        val allowed = suspendCancellableCoroutine { done ->
            PHPhotoLibrary.requestAuthorizationForAccessLevel(PHAccessLevelAddOnly) { status ->
                done.resume(status == PHAuthorizationStatusAuthorized || status == PHAuthorizationStatusLimited)
            }
        }
        if (!allowed) return false
        val png = withContext(Dispatchers.IO) { picture.png() } ?: return false
        val data = png.usePinned { NSData.create(bytes = it.addressOf(0), length = png.size.toULong()) }
        return suspendCancellableCoroutine { done ->
            PHPhotoLibrary.sharedPhotoLibrary().performChanges(
                changeBlock = {
                    PHAssetCreationRequest.creationRequestForAsset().addResourceWithType(PHAssetResourceTypePhoto, data, null)
                },
                completionHandler = { saved, _ -> done.resume(saved) },
            )
        }
    }

    override suspend fun share(picture: ImageBitmap, name: String): Boolean {
        val folder = NSTemporaryDirectory().toPath() / "shared"
        val file = folder / "$name.png"
        val written = withContext(Dispatchers.IO) {
            runCatching {
                val png = checkNotNull(picture.png())
                FileSystem.SYSTEM.deleteRecursively(folder)
                FileSystem.SYSTEM.createDirectories(folder)
                FileSystem.SYSTEM.write(file) { write(png) }
            }.isSuccess
        }
        if (!written) return false
        val sheet = UIActivityViewController(listOf(NSURL.fileURLWithPath(file.toString())), null)
        // The iPad shows the sheet as a popover, which has to point at something.
        sheet.popoverPresentationController?.run {
            sourceView = host.view
            sourceRect = host.view.bounds.useContents { CGRectMake(size.width / 2, size.height, 0.0, 0.0) }
        }
        host.presentViewController(sheet, animated = true, completion = null)
        return true
    }

    private fun ImageBitmap.png(): ByteArray? =
        Image.makeFromBitmap(asSkiaBitmap()).encodeToData(EncodedImageFormat.PNG)?.bytes
}
