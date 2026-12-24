package com.kevinxu.remaidata.data.local

import com.kevinxu.remaidata.data.remote.AppJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable

enum class ThemeMode(val label: String) { System("跟随系统"), Light("浅色"), Dark("深色") }

/** Accent palettes; [Wallpaper] uses the system wallpaper on Android 12+ (falls back to Violet elsewhere). */
enum class AccentPalette(val label: String, val argb: Long?) {
    Violet("星紫", 0xFF7A5CFA),
    Sakura("樱粉", 0xFFF2629A),
    Ocean("海蓝", 0xFF2F80ED),
    Mint("薄荷", 0xFF1FB58F),
    Sunset("落日", 0xFFFF8A3D),
    Wallpaper("壁纸取色", null),
    Classic("经典 MIUI", null),
}

@Serializable
data class SavedAccount(val username: String, val password: String? = null)

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val accent: AccentPalette = AccentPalette.Violet,
    val searchAliases: Boolean = true,
    val searchCharter: Boolean = false,
    val favorites: Set<Int> = emptySet(),
    val searchHistory: List<String> = emptyList(),
    val dataVersion: String = "",
    val chartStatsUpdatedAt: Long = 0L,
    val currentUser: String? = null,
    val token: String? = null,
    val accounts: List<SavedAccount> = emptyList(),
    val lastLevelQuery: String = "13+",
    /** Title of the version last viewed in the progress screen; blank = the newest one. */
    val lastVersionQuery: String = "",
    val lastVersionDifficulty: Int = 3,
)

/** JSON-file backed settings exposed as a [StateFlow]; every update is persisted. */
class SettingsStore(
    private val files: FileStore,
    private val scope: CoroutineScope,
) {
    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()
    private val writeLock = Mutex()

    suspend fun load() {
        val raw = files.read(FileStore.SETTINGS) ?: return
        runCatching { AppJson.decodeFromString<AppSettings>(raw) }.onSuccess { _settings.value = it }
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        _settings.update(transform)
        val snapshot = _settings.value
        scope.launch {
            writeLock.withLock { files.write(FileStore.SETTINGS, AppJson.encodeToString(AppSettings.serializer(), snapshot)) }
        }
    }

    fun toggleFavorite(songId: Int) = update {
        it.copy(favorites = if (songId in it.favorites) it.favorites - songId else it.favorites + songId)
    }

    fun pushSearchHistory(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        update { it.copy(searchHistory = (listOf(q) + it.searchHistory.filter { h -> h != q }).take(12)) }
    }

    fun clearSearchHistory() = update { it.copy(searchHistory = emptyList()) }
}
