package com.kevinxu.remaidata.platform

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.FileProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream

@Composable
actual fun rememberPictureExporter(): PictureExporter {
    val activity = requireNotNull(LocalActivity.current)
    val answer = remember { arrayOfNulls<CompletableDeferred<Boolean>>(1) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { answer[0]?.complete(it) }
    return remember(activity, launcher) {
        AndroidPictureExporter(activity) { permission ->
            CompletableDeferred<Boolean>().also {
                answer[0] = it
                launcher.launch(permission)
            }.await()
        }
    }
}

private class AndroidPictureExporter(
    private val activity: Activity,
    private val request: suspend (permission: String) -> Boolean,
) : PictureExporter {

    override suspend fun save(picture: ImageBitmap, name: String): Boolean {
        if (!mayWrite()) return false
        return withContext(Dispatchers.IO) { runCatching { insert(picture, name) }.getOrDefault(false) }
    }

    /** Apps may add their own pictures freely since Android 10. */
    private suspend fun mayWrite(): Boolean {
        val permission = Manifest.permission.WRITE_EXTERNAL_STORAGE
        return Build.VERSION.SDK_INT >= 29 ||
            activity.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED ||
            request(permission)
    }

    private fun insert(picture: ImageBitmap, name: String): Boolean {
        val resolver = activity.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "$name.png")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= 29) {
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/MaimaiData")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        val written = runCatching { resolver.openOutputStream(uri)?.use { picture.writePng(it) } ?: false }.getOrDefault(false)
        if (!written) {
            resolver.delete(uri, null, null)
        } else if (Build.VERSION.SDK_INT >= 29) {
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        }
        return written
    }

    override suspend fun share(picture: ImageBitmap, name: String): Boolean = runCatching {
        val file = withContext(Dispatchers.IO) {
            // Only the latest picture is kept; whoever received an earlier one has copied it by now.
            val folder = File(activity.cacheDir, "shared").apply { deleteRecursively(); mkdirs() }
            File(folder, "$name.png").also { file -> check(file.outputStream().use { picture.writePng(it) }) }
        }
        val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(activity.contentResolver, name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        activity.startActivity(Intent.createChooser(send, null))
    }.isSuccess

    private fun ImageBitmap.writePng(out: OutputStream): Boolean = asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, out)
}
