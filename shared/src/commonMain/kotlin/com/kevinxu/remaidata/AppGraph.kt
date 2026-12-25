package com.kevinxu.remaidata

import androidx.compose.runtime.staticCompositionLocalOf
import com.kevinxu.remaidata.data.local.FileStore
import com.kevinxu.remaidata.data.local.SettingsStore
import com.kevinxu.remaidata.data.model.Analysis
import com.kevinxu.remaidata.data.remote.DataUpdateInfo
import com.kevinxu.remaidata.data.remote.LxnsApi
import com.kevinxu.remaidata.data.remote.MaimaiApi
import com.kevinxu.remaidata.data.repository.PlayerRepository
import com.kevinxu.remaidata.data.repository.SongRepository
import com.kevinxu.remaidata.platform.createSecretStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Manual dependency graph; one instance per process. */
class AppGraph private constructor() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val api = MaimaiApi()
    val files = FileStore()
    val settings = SettingsStore(files, createSecretStore(), scope)
    val songs = SongRepository(api, files, settings)
    val player = PlayerRepository(api, LxnsApi(api.client), files, settings, songs.library)

    /** Null until worked out. Shared, as several pages show parts of it. */
    val analysis: StateFlow<Analysis?> = combine(
        songs.library,
        songs.chartStats,
        songs.statsLoaded,
        songs.patterns,
        player.player.map { it?.data?.records }.distinctUntilChanged(),
    ) { library, stats, statsLoaded, patterns, records ->
        if (library == null || patterns == null || !statsLoaded) null else Analysis.of(library.byId, records.orEmpty(), stats, patterns)
    }.stateIn(scope, SharingStarted.Lazily, null)

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    /** Completed once the opening animation is over. Whatever the first page can do without waits for it. */
    val opened = CompletableDeferred<Unit>()

    /** Song-data update found by the launch check; cleared once handled or dismissed. */
    val pendingDataUpdate = MutableStateFlow<DataUpdateInfo?>(null)

    init {
        scope.launch {
            settings.load()
            coroutineScope {
                launch { songs.load() }
                launch { player.loadCache() }
            }
            _ready.value = true
            opened.await()
            // Background refreshes; failures are non-fatal (offline, server down, …).
            launch {
                songs.loadChartStats()
                runCatching { songs.refreshChartStats() }
            }
            launch {
                songs.loadPatterns()
                runCatching { songs.refreshPatterns() }
            }
            launch { pendingDataUpdate.value = runCatching { songs.checkDataUpdate() }.getOrNull() }
            launch { if (player.isLoggedIn) player.sync() }
        }
    }

    companion object {
        val instance: AppGraph by lazy { AppGraph() }
    }
}

val LocalAppGraph = staticCompositionLocalOf<AppGraph> { error("AppGraph not provided") }
