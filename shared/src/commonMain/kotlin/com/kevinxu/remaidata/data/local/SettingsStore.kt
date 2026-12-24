package com.kevinxu.remaidata.data.local

import com.kevinxu.remaidata.data.remote.AppJson
import com.kevinxu.remaidata.platform.SecretStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

enum class ThemeMode(val label: String) { System("跟随系统"), Light("浅色"), Dark("深色") }

/** [password] lives in the [SecretStore], never in the settings file. */
@Serializable
data class SavedAccount(val username: String, @Transient val password: String? = null)

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val searchAliases: Boolean = true,
    val searchCharter: Boolean = false,
    val favorites: Set<Int> = emptySet(),
    val searchHistory: List<String> = emptyList(),
    val dataVersion: String = "",
    val chartStatsUpdatedAt: Long = 0L,
    val currentUser: String? = null,
    /** Session of [currentUser]; kept in the [SecretStore] like the passwords. */
    @Transient val token: String? = null,
    val accounts: List<SavedAccount> = emptyList(),
    val lastLevelQuery: String = "13+",
    /** Title of the version last viewed in the progress screen; blank = the newest one. */
    val lastVersionQuery: String = "",
    val lastVersionDifficulty: Int = 3,
)

/** The part of the settings that signs someone in, stored encrypted and apart from the rest. */
@Serializable
private data class Credentials(val token: String? = null, val passwords: Map<String, String> = emptyMap()) {
    val isEmpty: Boolean get() = token == null && passwords.isEmpty()
}

/** Early builds wrote credentials into the settings file in plain text. */
@Serializable
private data class LegacySettings(val token: String? = null, val accounts: List<Account> = emptyList()) {
    @Serializable
    data class Account(val username: String, val password: String? = null)

    fun credentials() = Credentials(
        token,
        accounts.mapNotNull { account -> account.password?.let { account.username to it } }.toMap(),
    )
}

private fun AppSettings.credentials() = Credentials(
    token,
    accounts.mapNotNull { account -> account.password?.let { account.username to it } }.toMap(),
)

private fun AppSettings.with(credentials: Credentials) = copy(
    token = credentials.token,
    accounts = accounts.map { it.copy(password = credentials.passwords[it.username]) },
)

/**
 * Settings exposed as a [StateFlow]; every update is persisted, credentials to [secrets] and everything
 * else to a JSON file.
 */
class SettingsStore(
    private val files: FileStore,
    private val secrets: SecretStore,
    private val scope: CoroutineScope,
) {
    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()
    private val writeLock = Mutex()
    private var savedCredentials = Credentials()

    suspend fun load() = writeLock.withLock {
        val raw = files.read(FileStore.SETTINGS)
        val stored = raw?.let { runCatching { AppJson.decodeFromString<AppSettings>(it) }.getOrNull() }
        if (raw == null || stored == null) {
            // The iOS keychain outlives an uninstalled app; without settings, start signed out.
            withContext(Dispatchers.IO) { secrets.write(null) }
            return@withLock
        }
        val legacy = runCatching { AppJson.decodeFromString<LegacySettings>(raw).credentials() }.getOrDefault(Credentials())
        if (legacy.isEmpty) {
            savedCredentials = withContext(Dispatchers.IO) { secrets.read() }
                ?.let { runCatching { AppJson.decodeFromString<Credentials>(it) }.getOrNull() }
                ?: Credentials()
            _settings.value = stored.with(savedCredentials)
        } else {
            _settings.value = stored.with(legacy)
            // Take them out of the file only once they are safe elsewhere; otherwise try again next launch.
            if (saveCredentials(legacy)) saveFile(_settings.value)
        }
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        _settings.update(transform)
        scope.launch {
            writeLock.withLock {
                // Whatever is current by now, so a late write never brings back an older state.
                val current = _settings.value
                saveCredentials(current.credentials())
                saveFile(current)
            }
        }
    }

    private suspend fun saveCredentials(credentials: Credentials): Boolean {
        if (credentials == savedCredentials) return true
        val text = if (credentials.isEmpty) null else AppJson.encodeToString(Credentials.serializer(), credentials)
        val saved = withContext(Dispatchers.IO) { secrets.write(text) }
        if (saved) savedCredentials = credentials
        return saved
    }

    private suspend fun saveFile(settings: AppSettings) =
        files.write(FileStore.SETTINGS, AppJson.encodeToString(AppSettings.serializer(), settings))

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
