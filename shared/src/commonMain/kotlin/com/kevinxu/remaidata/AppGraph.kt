package com.kevinxu.remaidata

import androidx.compose.runtime.staticCompositionLocalOf
import com.kevinxu.remaidata.data.local.FileStore
import com.kevinxu.remaidata.data.local.SettingsStore
import com.kevinxu.remaidata.data.model.Analysis
import com.kevinxu.remaidata.data.model.Plans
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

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

    /** What to play next. Null until worked out, or without scores. */
    val plans: StateFlow<Plans?> = combine(
        songs.library,
        songs.chartStats,
        // Without the statistics the pick is another one, which would only be seen to change right away.
        songs.statsLoaded,
        player.player.map { it?.data?.records }.distinctUntilChanged(),
    ) { library, stats, statsLoaded, records ->
        if (library == null || records == null || !statsLoaded) null else Plans.of(library.byId, records, stats)
    }.stateIn(scope, SharingStarted.Lazily, null)

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    /** Completed once the opening animation is over. Whatever comes from the network waits for it. */
    val opened = CompletableDeferred<Unit>()

    /** Song-data update found by the launch check; cleared once handled or dismissed. */
    val pendingDataUpdate = MutableStateFlow<DataUpdateInfo?>(null)

    init {
        scope.launch {
            settings.load()
            coroutineScope {
                launch { songs.load() }
                launch { player.loadCache() }
                launch { songs.loadChartStats() }
                launch { songs.loadPatterns() }
            }
            // The first page shows what follows from these. On a slow device it opens without, and leaves room for them.
            if (player.player.value != null) withTimeoutOrNull(PATIENCE_MS) {
                plans.first { it != null }
                analysis.first { it != null }
            }
            _ready.value = true
            opened.await()
            // Background refreshes; failures are non-fatal (offline, server down, …).
            launch { runCatching { songs.refreshChartStats() } }
            launch { runCatching { songs.refreshPatterns() } }
            launch { pendingDataUpdate.value = runCatching { songs.checkDataUpdate() }.getOrNull() }
            launch { if (player.isLoggedIn) player.sync() }
        }
    }

    companion object {
        private const val PATIENCE_MS = 800L

        val instance: AppGraph by lazy { AppGraph() }
    }
}

val LocalAppGraph = staticCompositionLocalOf<AppGraph> { error("AppGraph not provided") }
