package com.kevinxu.remaidata.data.local

import com.kevinxu.remaidata.platform.appDataDirectory
import com.kevinxu.remaidata.platform.appFileSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import okio.Path

/** Tiny text-file cache in the app's private data directory. Writes are atomic (temp file + move). */
class FileStore(private val root: Path = appDataDirectory()) {
    private val fs = appFileSystem

    suspend fun read(name: String): String? = withContext(Dispatchers.IO) {
        val path = root / name
        if (!fs.exists(path)) null else runCatching { fs.read(path) { readUtf8() } }.getOrNull()
    }

    suspend fun write(name: String, content: String) = withContext(Dispatchers.IO) {
        val target = root / name
        val temp = root / "$name.tmp"
        fs.write(temp) { writeUtf8(content) }
        fs.atomicMove(temp, target)
    }

    suspend fun delete(name: String) = withContext(Dispatchers.IO) {
        fs.delete(root / name, mustExist = false)
    }

    suspend fun sizeOf(name: String): Long = withContext(Dispatchers.IO) {
        fs.metadataOrNull(root / name)?.size ?: 0L
    }

    companion object {
        const val SONG_DATA = "songs.json"
        const val CHART_STATS = "chart_stats.json"
        const val CHART_PATTERNS = "chart_patterns.json"
        const val PLAYER = "player.json"
        const val SETTINGS = "settings.json"
    }
}
