package com.kevinxu.remaidata.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ClipEntry
import coil3.request.ImageRequest
import com.kevinxu.remaidata.data.local.ThemeMode
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import okio.FileSystem
import okio.Path

/** Human-readable platform name, e.g. "Android" / "iOS". */
expect val platformName: String

/** File system used for the app's private storage. */
expect val appFileSystem: FileSystem

/** Directory for the app's private, persistent data. Created on first access. */
expect fun appDataDirectory(): Path

/** Creates an HTTP client backed by the platform's native engine. */
expect fun createHttpClient(config: HttpClientConfig<*>.() -> Unit = {}): HttpClient

/** Keeps the loaded picture where its pixels can be read. */
expect fun ImageRequest.Builder.readable(): ImageRequest.Builder

/** Wraps plain text for the Compose clipboard. */
expect fun plainTextClipEntry(text: String): ClipEntry

/** Makes system-drawn parts (status bar icons, keyboard) follow the theme chosen in the app. */
@Composable
expect fun ApplyAppearance(themeMode: ThemeMode)
