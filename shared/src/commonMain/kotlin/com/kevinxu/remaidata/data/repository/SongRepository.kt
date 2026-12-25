package com.kevinxu.remaidata.data.repository

import androidx.compose.runtime.Immutable
import com.kevinxu.remaidata.data.local.FileStore
import com.kevinxu.remaidata.data.local.SettingsStore
import com.kevinxu.remaidata.data.model.ChartPatterns
import com.kevinxu.remaidata.data.model.ChartStat
import com.kevinxu.remaidata.data.model.Song
import com.kevinxu.remaidata.data.remote.AppJson
import com.kevinxu.remaidata.data.remote.ChartStatsResponse
import com.kevinxu.remaidata.data.remote.DataUpdateInfo
import com.kevinxu.remaidata.data.remote.MaimaiApi
import com.kevinxu.remaidata.data.remote.SongDto
import com.kevinxu.remaidata.data.remote.toSong
import com.kevinxu.remaidata.resources.Res
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlin.time.Clock

@Immutable
class SongLibrary(val songs: List<Song>, val dataVersion: String) {
    val byId: Map<Int, Song> = songs.associateBy { it.id }
    val maxNotes: Int = songs.maxOfOrNull { s -> s.charts.maxOfOrNull { it.notes.total } ?: 0 } ?: 0
}

/** Diving-Fish lacks the jackets of most utage charts, which are nearly always those of the original song. */
internal fun List<Song>.withSharedJackets(): List<Song> {
    val originals = filterNot { it.isUtage }.associate { it.imageUrl to it.id }
    return map { song -> if (song.isUtage) song.copy(jacketId = originals[song.imageUrl] ?: song.id) else song }
}

class SongRepository(
    private val api: MaimaiApi,
    private val files: FileStore,
    private val settings: SettingsStore,
) {
    private val _library = MutableStateFlow<SongLibrary?>(null)
    val library: StateFlow<SongLibrary?> = _library.asStateFlow()

    /** Chart statistics keyed by song id; list index = chart index. */
    private val _chartStats = MutableStateFlow<Map<Int, List<ChartStat>>>(emptyMap())
    val chartStats: StateFlow<Map<Int, List<ChartStat>>> = _chartStats.asStateFlow()

    /** Whether [chartStats] has what was saved last time, if anything. */
    private val _statsLoaded = MutableStateFlow(false)
    val statsLoaded: StateFlow<Boolean> = _statsLoaded.asStateFlow()

    /** What the charts consist of; null until loaded. */
    private val _patterns = MutableStateFlow<ChartPatterns?>(null)
    val patterns: StateFlow<ChartPatterns?> = _patterns.asStateFlow()

    suspend fun load() {
        val cached = files.read(FileStore.SONG_DATA)
        val version = settings.settings.value.dataVersion
        val library = cached?.let { raw -> runCatching { parse(raw, version.ifBlank { BUNDLED_VERSION }) }.getOrNull() }
            ?: parse(Res.readBytes("files/music_data.json").decodeToString(), BUNDLED_VERSION)
        _library.value = library
    }

    /** Apart from [load] because it is the largest file and only details and suggestions need it. */
    suspend fun loadChartStats() {
        files.read(FileStore.CHART_STATS)?.let { raw ->
            runCatching { parseStats(raw) }.onSuccess { _chartStats.value = it }
        }
        _statsLoaded.value = true
    }

    suspend fun loadPatterns() = withContext(Dispatchers.Default) {
        val saved = files.read(FileStore.CHART_PATTERNS)?.let { runCatching { AppJson.decodeFromString<ChartPatterns>(it) }.getOrNull() }
        _patterns.value = saved ?: AppJson.decodeFromString<ChartPatterns>(Res.readBytes("files/chart_patterns.json").decodeToString())
    }

    /** Asks for new tags at most every two weeks unless [force] is set. */
    suspend fun refreshPatterns(force: Boolean = false) {
        val now = Clock.System.now().toEpochMilliseconds()
        if (!force && now - settings.settings.value.patternsUpdatedAt < PATTERNS_TTL_MS) return
        val response = api.fetchChartTags()
        withContext(Dispatchers.Default) {
            val fresh = response.toPatterns(known = _patterns.value?.patterns.orEmpty())
            check(!fresh.isEmpty) { "No tags" }
            files.write(FileStore.CHART_PATTERNS, AppJson.encodeToString(fresh))
            _patterns.value = fresh
        }
        settings.update { it.copy(patternsUpdatedAt = now) }
    }

    /** What scores are compared by. The tags may fail: there is always a set of them, and it hardly changes. */
    suspend fun refreshAnalysisData() {
        refreshChartStats(force = true)
        runCatching { refreshPatterns(force = true) }
    }

    /** Returns update info when the remote song data is newer than what's installed. */
    suspend fun checkDataUpdate(): DataUpdateInfo? {
        val info = api.fetchDataUpdateInfo()
        val remote = info.dataVersion ?: return null
        if (info.dataUrl.isNullOrBlank()) return null
        val local = _library.value?.dataVersion ?: BUNDLED_VERSION
        return if (remote > local) info else null
    }

    suspend fun applyDataUpdate(info: DataUpdateInfo) {
        val url = requireNotNull(info.dataUrl)
        val version = requireNotNull(info.dataVersion)
        val raw = api.downloadSongData(url)
        val library = parse(raw, version) // validate before persisting
        files.write(FileStore.SONG_DATA, raw)
        settings.update { it.copy(dataVersion = version) }
        _library.value = library
    }

    /** Refreshes Diving-Fish chart statistics at most every five days unless [force] is set. */
    suspend fun refreshChartStats(force: Boolean = false) {
        val now = Clock.System.now().toEpochMilliseconds()
        val last = settings.settings.value.chartStatsUpdatedAt
        if (!force && _chartStats.value.isNotEmpty() && now - last < STATS_TTL_MS) return
        val raw = api.downloadChartStats()
        val stats = parseStats(raw)
        files.write(FileStore.CHART_STATS, raw)
        settings.update { it.copy(chartStatsUpdatedAt = now) }
        _chartStats.value = stats
    }

    private suspend fun parse(raw: String, version: String): SongLibrary = withContext(Dispatchers.Default) {
        val songs = AppJson.decodeFromString<List<SongDto>>(raw).map { it.toSong() }.withSharedJackets()
        SongLibrary(songs.sortedWith(compareBy<Song> { it.isUtage }.thenByDescending { it.id }), version)
    }

    private suspend fun parseStats(raw: String): Map<Int, List<ChartStat>> = withContext(Dispatchers.Default) {
        AppJson.decodeFromString<ChartStatsResponse>(raw).charts
            .mapNotNull { (k, v) -> k.toIntOrNull()?.let { it to v } }
            .toMap()
    }

    companion object {
        const val BUNDLED_VERSION = "20261111"
        private const val STATS_TTL_MS = 5L * 24 * 60 * 60 * 1000
        private const val PATTERNS_TTL_MS = 14L * 24 * 60 * 60 * 1000
    }
}
