package com.kevinxu.remaidata.platform

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.Context
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.toClipEntry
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

actual fun plainTextClipEntry(text: String): ClipEntry = ClipData.newPlainText("text", text).toClipEntry()
