package com.kevinxu.remaidata.platform

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.Context
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.toClipEntry
import androidx.core.view.WindowCompat
import coil3.request.ImageRequest
import coil3.request.allowHardware
import com.kevinxu.remaidata.data.local.ThemeMode
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.okhttp.OkHttp
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toPath

@SuppressLint("StaticFieldLeak")
object AndroidPlatform {
    lateinit var context: Context
        private set

    fun init(context: Context) {
        this.context = context.applicationContext
    }
}

actual val platformName: String = "Android"

actual val appFileSystem: FileSystem = FileSystem.SYSTEM

actual fun appDataDirectory(): Path {
    val dir = AndroidPlatform.context.filesDir.absolutePath.toPath() / "data"
    FileSystem.SYSTEM.createDirectories(dir)
    return dir
}

actual fun createHttpClient(config: HttpClientConfig<*>.() -> Unit): HttpClient = HttpClient(OkHttp) {
    config()
}

actual fun ImageRequest.Builder.readable(): ImageRequest.Builder = allowHardware(false)

actual fun plainTextClipEntry(text: String): ClipEntry = ClipData.newPlainText("text", text).toClipEntry()

@Composable
actual fun ApplyAppearance(themeMode: ThemeMode) {
    val window = LocalActivity.current?.window ?: return
    val dark = if (themeMode == ThemeMode.System) isSystemInDarkTheme() else themeMode == ThemeMode.Dark
    SideEffect {
        WindowCompat.getInsetsController(window, window.decorView).run {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
}
