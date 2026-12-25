package com.kevinxu.remaidata.data.repository

import androidx.compose.runtime.Immutable
import com.kevinxu.remaidata.data.local.AppSettings
import com.kevinxu.remaidata.data.local.FileStore
import com.kevinxu.remaidata.data.local.Prober
import com.kevinxu.remaidata.data.local.SavedAccount
import com.kevinxu.remaidata.data.local.SettingsStore
import com.kevinxu.remaidata.data.model.Look
import com.kevinxu.remaidata.data.model.LookItem
import com.kevinxu.remaidata.data.model.PlayerData
import com.kevinxu.remaidata.data.model.PlayerProfile
import com.kevinxu.remaidata.data.model.Record
import com.kevinxu.remaidata.data.model.plateNamed
import com.kevinxu.remaidata.data.remote.AppJson
import com.kevinxu.remaidata.data.remote.LxnsApi
import com.kevinxu.remaidata.data.remote.MaimaiApi
import com.kevinxu.remaidata.data.remote.TokenExpiredException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds

/** How long the scores may wait for the name of a plate to be looked up. */
private val PLATE_PATIENCE = 8.seconds

@Immutable
class PlayerState(val data: PlayerData) {
    private val index: Map<Long, Record> = data.records.associateBy { key(it.songId, it.levelIndex) }

    fun record(songId: Int, chartIndex: Int): Record? = index[key(songId, chartIndex)]

    private fun key(songId: Int, levelIndex: Int) = songId.toLong() * 16 + levelIndex
}

/** The signed-in player and their records, from whichever [Prober] they use. */
class PlayerRepository(
    private val divingFish: MaimaiApi,
    private val lxns: LxnsApi,
    private val files: FileStore,
    private val settings: SettingsStore,
    private val library: StateFlow<SongLibrary?>,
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

    /** Signs in to [prober]; on LXNS [secret] is the API key, and [username] doesn't matter. */
    suspend fun login(prober: Prober, username: String, secret: String, remember: Boolean): Result<Unit> = attempt {
        val token = when (prober) {
            Prober.DivingFish -> divingFish.login(username.trim(), secret)
            Prober.Lxns -> secret.trim()
        }
        val data = fetch(prober, token)
        val account = when (prober) {
            Prober.DivingFish -> SavedAccount(username.trim(), secret.takeIf { remember })
            Prober.Lxns -> SavedAccount(data.profile.username, token.takeIf { remember }, prober, data.profile.nickname.ifBlank { null })
        }
        // Only now, so that a failed attempt leaves whoever is signed in as they were.
        settings.update { s ->
            s.copy(
                prober = prober,
                currentUser = account.username,
                token = token,
                accounts = listOf(account) + s.accounts.filterNot { it.isSameAs(account) },
            )
        }
        store(data)
    }

    /** Pulls the latest records. */
    suspend fun sync(): Result<Unit> = attempt {
        val before = settings.settings.value
        val token = checkNotNull(before.token) { "未登录" }
        _syncing.value = true
        try {
            val data = try {
                fetch(before.prober, token)
            } catch (e: TokenExpiredException) {
                fetch(before.prober, renewToken(before) ?: throw e)
            }
            // Someone may have signed out or switched accounts in the meantime.
            val now = settings.settings.value
            if (now.token != null && now.prober == before.prober && now.currentUser == before.currentUser) store(data)
        } finally {
            _syncing.value = false
        }
    }

    /** Diving-Fish sessions expire after a while; signs in again if the password was saved. */
    private suspend fun renewToken(signedIn: AppSettings): String? {
        val account = signedIn.currentAccount ?: return null
        val token = divingFish.login(account.username, account.password ?: return null)
        settings.update { if (it.isCurrent(account)) it.copy(token = token) else it }
        return token
    }

    private suspend fun fetch(prober: Prober, token: String): PlayerData = when (prober) {
        Prober.DivingFish -> {
            val answer = divingFish.fetchRecords(token)
            val profile = answer.profile()
            playerData(profile.copy(outfit = profile.outfit.copy(plate = plateId(profile.plate))), answer.records)
        }
        Prober.Lxns -> coroutineScope {
            val player = async { lxns.fetchPlayer(token) }
            val scores = async { lxns.fetchScores(token) }
            val songs = library.value?.byId.orEmpty()
            playerData(player.await().profile(), scores.await().map { it.toRecord(songs[it.songId]) })
        }
    }

    /** The picture of the plate Diving-Fish calls [name]. The scores are there without it, so it is fine to find none. */
    private suspend fun plateId(name: String): Int? {
        if (name.isBlank()) return null
        val known = _player.value?.data?.profile
        if (known?.plate == name && known.outfit.plate != null) return known.outfit.plate
        return try {
            withContext(Dispatchers.Default) { withTimeoutOrNull(PLATE_PATIENCE) { looks(Look.Plate).plateNamed(name)?.id } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    private fun playerData(profile: PlayerProfile, records: List<Record>) =
        PlayerData(profile, records, Clock.System.now().toEpochMilliseconds())

    private suspend fun store(data: PlayerData) {
        files.write(FileStore.PLAYER, AppJson.encodeToString(PlayerData.serializer(), data))
        _player.value = PlayerState(data)
    }

    suspend fun logout() {
        settings.update { it.copy(token = null, currentUser = null) }
        files.delete(FileStore.PLAYER)
        _player.value = null
    }

    private val looks = mutableMapOf<Look, List<LookItem>>()

    /** All there is to choose from on LXNS, whoever is signed in. It is asked for once per run. */
    suspend fun looks(look: Look): List<LookItem> = looks[look]
        ?: lxns.fetchLooks(look, today = Clock.System.todayIn(TimeZone.currentSystemDefault()).toString()).also { looks[look] = it }

    fun forgetAccount(account: SavedAccount) = settings.update { s ->
        s.copy(accounts = s.accounts.filterNot { it.isSameAs(account) })
    }

    private fun SavedAccount.isSameAs(other: SavedAccount) = prober == other.prober && username == other.username

    /** Like [runCatching], but a cancelled caller is not a failure to report. */
    private suspend fun attempt(block: suspend () -> Unit): Result<Unit> = try {
        block()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
