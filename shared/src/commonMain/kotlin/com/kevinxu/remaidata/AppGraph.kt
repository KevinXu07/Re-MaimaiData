package com.kevinxu.remaidata

import androidx.compose.runtime.staticCompositionLocalOf
import com.kevinxu.remaidata.data.local.FileStore
import com.kevinxu.remaidata.data.local.SettingsStore
import com.kevinxu.remaidata.data.remote.DataUpdateInfo
import com.kevinxu.remaidata.data.remote.MaimaiApi
import com.kevinxu.remaidata.data.repository.PlayerRepository
import com.kevinxu.remaidata.data.repository.SongRepository
import com.kevinxu.remaidata.platform.createSecretStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Manual dependency graph; one instance per process. */
class AppGraph private constructor() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val api = MaimaiApi()
    val files = FileStore()
    val settings = SettingsStore(files, createSecretStore(), scope)
    val songs = SongRepository(api, files, settings)
    val player = PlayerRepository(api, files, settings)

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    /** Song-data update found by the launch check; cleared once handled or dismissed. */
    val pendingDataUpdate = MutableStateFlow<DataUpdateInfo?>(null)

    init {
        scope.launch {
            settings.load()
            songs.load()
            player.loadCache()
            _ready.value = true
            // Background refreshes; failures are non-fatal (offline, server down, …).
            launch { runCatching { songs.refreshChartStats() } }
            launch { pendingDataUpdate.value = runCatching { songs.checkDataUpdate() }.getOrNull() }
            launch { if (player.isLoggedIn) player.sync() }
        }
    }

    companion object {
        val instance: AppGraph by lazy { AppGraph() }
    }
}

val LocalAppGraph = staticCompositionLocalOf<AppGraph> { error("AppGraph not provided") }
