package com.kevinxu.remaidata.data.repository

import androidx.compose.runtime.Immutable
import com.kevinxu.remaidata.data.local.FileStore
import com.kevinxu.remaidata.data.local.SavedAccount
import com.kevinxu.remaidata.data.local.SettingsStore
import com.kevinxu.remaidata.data.model.PlayerData
import com.kevinxu.remaidata.data.model.Record
import com.kevinxu.remaidata.data.remote.AppJson
import com.kevinxu.remaidata.data.remote.MaimaiApi
import com.kevinxu.remaidata.data.remote.TokenExpiredException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.time.Clock

@Immutable
class PlayerState(val data: PlayerData) {
    private val index: Map<Long, Record> = data.records.associateBy { key(it.songId, it.levelIndex) }

    fun record(songId: Int, chartIndex: Int): Record? = index[key(songId, chartIndex)]

    private fun key(songId: Int, levelIndex: Int) = songId.toLong() * 16 + levelIndex
}

class PlayerRepository(
    private val api: MaimaiApi,
    private val files: FileStore,
    private val settings: SettingsStore,
) {
    private val _player = MutableStateFlow<PlayerState?>(null)
    val player: StateFlow<PlayerState?> = _player.asStateFlow()

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    val isLoggedIn: Boolean get() = settings.settings.value.token != null

    suspend fun loadCache() {
        if (settings.settings.value.token == null) return
        val raw = files.read(FileStore.PLAYER) ?: return
        runCatching { AppJson.decodeFromString<PlayerData>(raw) }.onSuccess { _player.value = PlayerState(it) }
    }

    suspend fun login(username: String, password: String, rememberPassword: Boolean): Result<Unit> = runCatching {
        val token = api.login(username.trim(), password)
        settings.update { s ->
            val others = s.accounts.filterNot { it.username == username.trim() }
            s.copy(
                currentUser = username.trim(),
                token = token,
                accounts = listOf(SavedAccount(username.trim(), password.takeIf { rememberPassword })) + others,
            )
        }
        sync().getOrThrow()
    }

    /** Pulls the latest records; transparently re-logs in once if the token expired and a password is saved. */
    suspend fun sync(): Result<Unit> {
        val token = settings.settings.value.token ?: return Result.failure(IllegalStateException("未登录"))
        _syncing.value = true
        return try {
            val response = try {
                api.fetchRecords(token)
            } catch (e: TokenExpiredException) {
                val s = settings.settings.value
                val saved = s.accounts.firstOrNull { it.username == s.currentUser }?.password ?: throw e
                val fresh = api.login(s.currentUser!!, saved)
                settings.update { it.copy(token = fresh) }
                api.fetchRecords(fresh)
            }
            val data = PlayerData(response.profile(), response.records, Clock.System.now().toEpochMilliseconds())
            files.write(FileStore.PLAYER, AppJson.encodeToString(PlayerData.serializer(), data))
            _player.value = PlayerState(data)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            _syncing.value = false
        }
    }

    suspend fun logout() {
        settings.update { it.copy(token = null, currentUser = null) }
        files.delete(FileStore.PLAYER)
        _player.value = null
    }

    fun forgetAccount(username: String) = settings.update { s ->
        s.copy(accounts = s.accounts.filterNot { it.username == username })
    }
}
