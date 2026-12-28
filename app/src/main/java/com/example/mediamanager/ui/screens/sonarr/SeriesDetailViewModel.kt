package com.example.mediamanager.ui.screens.sonarr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.repository.BazarrRepository
import com.example.mediamanager.data.repository.ReleaseRadarRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.data.repository.TmdbRepository
import com.example.mediamanager.domain.model.BazarrEpisodeSubtitleState
import com.example.mediamanager.domain.model.Episode
import com.example.mediamanager.domain.model.EpisodeFile
import com.example.mediamanager.domain.model.MediaTag
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.domain.model.RootFolder
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.domain.model.displayTitle
import com.example.mediamanager.ui.screens.library.ReleaseSearchController
import com.example.mediamanager.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class SeriesDetailUiState(
    val isLoading: Boolean = false,
    val series: Series? = null,
    val error: String? = null,
    val isDeleted: Boolean = false,
    val isDeleting: Boolean = false,
    val isSearching: Boolean = false,

    // Edit options
    val qualityProfiles: List<QualityProfile> = emptyList(),
    val rootFolders: List<RootFolder> = emptyList(),
    val tags: List<MediaTag> = emptyList(),
    val isLoadingEditOptions: Boolean = false,
    val editOptionsError: String? = null,

    // Episodes (all seasons, keyed by seasonNumber)
    val episodesBySeasons: Map<Int, List<Episode>> = emptyMap(),
    val isLoadingEpisodes: Boolean = true,
    val episodesError: String? = null,
    val updatingEpisodeId: Int? = null,

    // Episode files
    val episodeFiles: List<EpisodeFile> = emptyList(),
    val isLoadingFiles: Boolean = true,
    val filesError: String? = null,

    // Command feedback
    val commandInProgress: String? = null,
    val commandSuccess: String? = null,
    val commandError: String? = null,
    val isBazarrConfigured: Boolean = false,
    val episodeSubtitleStates: Map<Int, BazarrEpisodeSubtitleState> = emptyMap(),
    val isLoadingSubtitleStates: Boolean = false,

    // Trailer state
    val trailerUrl: String? = null,
    val isLoadingTrailer: Boolean = false
) {
    val allEpisodes: List<Episode> get() = episodesBySeasons.values.flatten()
}

@HiltViewModel
class SeriesDetailViewModel @Inject constructor(
    private val sonarrRepository: SonarrRepository,
    private val tmdbRepository: TmdbRepository,
    private val settingsRepository: SettingsRepository,
    private val bazarrRepository: BazarrRepository,
    private val releaseRadarRepository: ReleaseRadarRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SeriesDetailUiState())
    val uiState: StateFlow<SeriesDetailUiState> = _uiState.asStateFlow()

    private val detailJob = SupervisorJob(viewModelScope.coroutineContext[Job])
    private val detailScope = CoroutineScope(viewModelScope.coroutineContext + detailJob)
    private var loadJob: Job? = null
    private var episodesJob: Job? = null
    private var filesJob: Job? = null
    private var editOptionsJob: Job? = null
    private var clearSuccessJob: Job? = null
    private var selectedId: Int? = null
    internal var computeDispatcher: CoroutineDispatcher = Dispatchers.Default

    /** Manual search sheet state (null when closed). */
    val releaseSearch = ReleaseSearchController(detailScope)

    /** Whether this series is followed in Release Radar. */
    val isFollowing: StateFlow<Boolean> = combine(releaseRadarRepository.followedSeriesIds, _uiState) { ids, state ->
        state.series?.id?.let { it in ids } ?: false
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    init {
        loadEditOptions()
        viewModelScope.launch {
            settingsRepository.settings
                .distinctUntilChangedBy { it.isBazarrConfigured }
                .collect { settings ->
                    _uiState.update {
                        it.copy(
                            isBazarrConfigured = settings.isBazarrConfigured,
                            episodeSubtitleStates = if (settings.isBazarrConfigured) it.episodeSubtitleStates else emptyMap()
                        )
                    }
                    if (settings.isBazarrConfigured && _uiState.value.series != null && _uiState.value.episodeSubtitleStates.isEmpty()) {
                        refreshSeriesSubtitleStates(forceRefresh = true)
                    }
                }
        }
    }

    // ===== Edit options =====

    private fun loadEditOptions(forceRefresh: Boolean = false) {
        editOptionsJob?.cancel()
        editOptionsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingEditOptions = true, editOptionsError = null) }
            val (profiles, folders, tagsResult) = coroutineScope {
                val profilesDeferred = async { sonarrRepository.getQualityProfiles(forceRefresh) }
                val foldersDeferred = async { sonarrRepository.getRootFolders(forceRefresh) }
                val tagsDeferred = async { sonarrRepository.getTags(forceRefresh) }
                Triple(profilesDeferred.await(), foldersDeferred.await(), tagsDeferred.await())
            }
            val tags = (tagsResult as? Resource.Success<List<MediaTag>>)?.data.orEmpty()
            val profileList = (profiles as? Resource.Success<List<QualityProfile>>)?.data.orEmpty()
            val folderList = (folders as? Resource.Success<List<RootFolder>>)?.data.orEmpty()
            val error = when {
                profiles is Resource.Error -> profiles.message ?: "Quality profiles could not be loaded."
                folders is Resource.Error -> folders.message ?: "Root folders could not be loaded."
                profileList.isEmpty() -> "Sonarr returned no quality profiles."
                else -> null
            }
            _uiState.update {
                it.copy(
                    qualityProfiles = profileList,
                    rootFolders = folderList,
                    tags = tags,
                    isLoadingEditOptions = false,
                    editOptionsError = error
                )
            }
        }
    }

    fun retryEditOptions() = loadEditOptions(forceRefresh = true)

    fun saveSeriesEdits(updatedSeries: Series, moveFiles: Boolean) {
        if (_uiState.value.commandInProgress != null) return
        detailScope.launch {
            _uiState.update { it.copy(commandInProgress = "Updating series...", commandError = null) }
            when (val result = sonarrRepository.updateSeries(updatedSeries, moveFiles)) {
                is Resource.Success -> {
                    _uiState.update {
                        it.copy(series = result.data ?: it.series, commandInProgress = null, commandSuccess = "Series updated")
                    }
                    clearSuccessAfterDelay()
                    loadFiles()
                }
                is Resource.Error -> _uiState.update { it.copy(commandInProgress = null, commandError = result.message) }
                is Resource.Loading -> Unit
            }
        }
    }

    // ===== Loading =====

    fun loadSeries(seriesId: Int, forceRefresh: Boolean = false) {
        val isNew = selectedId != seriesId
        if (isNew) {
            releaseSearch.dismiss()
            clearSuccessJob?.cancel()
            detailJob.cancelChildren()
            selectedId = seriesId
        }
        // Reset isDeleted synchronously so switching items after a deletion never fires a stale deletion effect.
        _uiState.update { state ->
            val newSeries = state.series?.id != seriesId
            state.copy(
                isLoading = true,
                series = if (newSeries) null else state.series,
                error = null,
                isDeleted = false,
                isDeleting = false,
                episodesBySeasons = if (newSeries) emptyMap() else state.episodesBySeasons,
                episodeFiles = if (newSeries) emptyList() else state.episodeFiles,
                commandInProgress = null,
                commandSuccess = if (newSeries) null else state.commandSuccess,
                commandError = null,
                episodeSubtitleStates = if (newSeries) emptyMap() else state.episodeSubtitleStates,
                isLoadingSubtitleStates = false,
                trailerUrl = if (newSeries) null else state.trailerUrl,
                isLoadingTrailer = false
            )
        }
        loadJob?.cancel()
        loadJob = detailScope.launch {
            if (isNew) {
                loadEpisodes()
                loadFiles()
            }
            when (val result = sonarrRepository.getSeriesById(seriesId, forceRefresh)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isLoading = false, series = result.data, error = null) }
                    refreshSeriesSubtitleStates(forceRefresh = true)
                    if (isNew) preloadTrailer()
                }
                is Resource.Error -> _uiState.update { it.copy(isLoading = false, error = result.message) }
                is Resource.Loading -> _uiState.update { it.copy(isLoading = true) }
            }
        }
    }

    fun consumeDeleted() {
        _uiState.update { it.copy(isDeleted = false) }
    }

    /** Pull-to-refresh: reloads the series, episodes and files. */
    fun refreshAll() {
        val id = selectedId ?: return
        loadSeries(id, forceRefresh = true)
        loadEpisodes()
        loadFiles()
    }

    fun loadEpisodes() {
        val seriesId = selectedId ?: return
        episodesJob?.cancel()
        episodesJob = detailScope.launch {
            _uiState.update { it.copy(isLoadingEpisodes = true, episodesError = null) }
            when (val result = sonarrRepository.getAllEpisodes(seriesId)) {
                is Resource.Success -> {
                    val rawEpisodes = result.data.orEmpty()
                    val grouped = if (rawEpisodes.isEmpty()) {
                        emptyMap()
                    } else {
                        withContext(computeDispatcher) {
                            rawEpisodes
                                .groupBy { episode -> episode.seasonNumber }
                                .toSortedMap()
                                .mapValues { (_, episodes) -> episodes.sortedBy { e -> e.episodeNumber } }
                        }
                    }
                    _uiState.update {
                        it.copy(
                            isLoadingEpisodes = false,
                            episodesBySeasons = grouped
                        )
                    }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isLoadingEpisodes = false, episodesError = "Could not load episodes: ${result.message}")
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun loadFiles() {
        val seriesId = selectedId ?: return
        filesJob?.cancel()
        filesJob = detailScope.launch {
            _uiState.update { it.copy(isLoadingFiles = true, filesError = null) }
            when (val result = sonarrRepository.getEpisodeFiles(seriesId)) {
                is Resource.Success -> _uiState.update { it.copy(isLoadingFiles = false, episodeFiles = result.data.orEmpty()) }
                is Resource.Error -> _uiState.update {
                    it.copy(isLoadingFiles = false, filesError = "Could not load episode files: ${result.message}")
                }
                is Resource.Loading -> Unit
            }
        }
    }

    /** Called by the file management sheet once a file is deleted. */
    fun onFileDeleted(fileId: Int) {
        _uiState.update { state ->
            state.copy(
                episodeFiles = state.episodeFiles.filterNot { it.id == fileId },
                episodesBySeasons = state.episodesBySeasons.mapValues { (_, episodes) ->
                    episodes.map { if (it.episodeFileId == fileId) it.copy(hasFile = false, episodeFileId = null) else it }
                }
            )
        }
        selectedId?.let { loadSeries(it, forceRefresh = true) }
        loadEpisodes()
        loadFiles()
    }

    private fun preloadTrailer() {
        val tvdbId = _uiState.value.series?.tvdbId?.takeIf { it > 0 } ?: return
        detailScope.launch {
            _uiState.update { it.copy(isLoadingTrailer = true) }
            val url = (tmdbRepository.getTVShowTrailerUrlByTvdbId(tvdbId) as? Resource.Success<String?>)?.data
            _uiState.update { it.copy(isLoadingTrailer = false, trailerUrl = url) }
        }
    }

    /** Trailer URL, or a YouTube search when TMDB has none. */
    fun trailerUrlOrSearch(): String? {
        val state = _uiState.value
        state.trailerUrl?.let { return it }
        val series = state.series ?: return null
        val query = java.net.URLEncoder.encode("${series.title} ${series.year} trailer", "UTF-8")
        return "https://www.youtube.com/results?search_query=$query"
    }

    // ===== Release Radar =====

    fun toggleFollow() {
        val id = _uiState.value.series?.id ?: return
        viewModelScope.launch { releaseRadarRepository.toggleSeries(id) }
    }

    // ===== Series actions =====

    fun deleteSeries(deleteFiles: Boolean, addImportExclusion: Boolean = false) {
        val seriesId = _uiState.value.series?.id ?: return
        if (_uiState.value.isDeleting || _uiState.value.isDeleted) return
        detailScope.launch {
            _uiState.update { it.copy(isDeleting = true) }
            when (val result = sonarrRepository.deleteSeries(seriesId, deleteFiles, addImportExclusion)) {
                is Resource.Success -> _uiState.update { it.copy(isDeleting = false, isDeleted = true) }
                is Resource.Error -> _uiState.update {
                    it.copy(isDeleting = false, commandError = "Could not delete the show: ${result.message}")
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun searchSeriesMissing() {
        val seriesId = _uiState.value.series?.id ?: return
        if (_uiState.value.isSearching) return
        detailScope.launch {
            _uiState.update { it.copy(isSearching = true) }
            when (val result = sonarrRepository.searchSeriesCommand(seriesId)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isSearching = false, commandSuccess = "Search started! Sonarr is looking for episodes.") }
                    clearSuccessAfterDelay()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSearching = false, commandError = "Could not start the series search: ${result.message}")
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun searchSeriesMissingSubtitles() {
        val seriesId = _uiState.value.series?.id ?: return
        if (!_uiState.value.isBazarrConfigured || _uiState.value.commandInProgress != null) return
        val knownStates = _uiState.value.episodeSubtitleStates
        if (knownStates.isNotEmpty() && knownStates.values.all { it.missingSubtitles.isEmpty() }) {
            _uiState.update { it.copy(commandSuccess = "No missing subtitles to search for.") }
            clearSuccessAfterDelay()
            return
        }
        detailScope.launch {
            _uiState.update { it.copy(commandInProgress = "Searching missing subtitles...") }
            when (val result = bazarrRepository.searchMissingSeriesSubtitles(seriesId)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(commandInProgress = null, commandSuccess = "Subtitle search started") }
                    clearSuccessAfterDelay()
                    refreshSeriesSubtitleStates(forceRefresh = true)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(commandInProgress = null, commandError = result.message ?: "Failed to search subtitles")
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun refreshSeriesMetadata() {
        val seriesId = _uiState.value.series?.id ?: return
        if (_uiState.value.commandInProgress != null) return
        detailScope.launch {
            _uiState.update { it.copy(commandInProgress = "Refreshing metadata...") }
            when (val result = sonarrRepository.refreshSeriesCommand(seriesId)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(commandInProgress = null, commandSuccess = "Refresh started") }
                    clearSuccessAfterDelay()
                    delay(1000)
                    refreshAll()
                }
                is Resource.Error -> _uiState.update { it.copy(commandInProgress = null, commandError = result.message) }
                is Resource.Loading -> Unit
            }
        }
    }

    fun renameSeriesFiles() {
        val seriesId = _uiState.value.series?.id ?: return
        if (_uiState.value.commandInProgress != null) return
        detailScope.launch {
            _uiState.update { it.copy(commandInProgress = "Renaming files...") }
            when (val result = sonarrRepository.renameSeriesCommand(seriesId)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(commandInProgress = null, commandSuccess = "Rename started") }
                    clearSuccessAfterDelay()
                }
                is Resource.Error -> _uiState.update { it.copy(commandInProgress = null, commandError = result.message) }
                is Resource.Loading -> Unit
            }
        }
    }

    // ===== Season level =====

    fun setSeasonMonitored(seasonNumber: Int, monitored: Boolean) {
        val seriesId = _uiState.value.series?.id ?: return
        if (_uiState.value.commandInProgress != null) return
        detailScope.launch {
            _uiState.update { it.copy(commandInProgress = "Updating season...") }
            when (val result = sonarrRepository.updateSeasonMonitored(seriesId, seasonNumber, monitored)) {
                is Resource.Success -> {
                    val updated = result.data.orEmpty().associateBy { it.id }
                    _uiState.update { state ->
                        val current = state.episodesBySeasons[seasonNumber].orEmpty()
                        state.copy(
                            episodesBySeasons = state.episodesBySeasons +
                                (seasonNumber to current.map { updated[it.id] ?: it.copy(monitored = monitored) }),
                            commandInProgress = null,
                            commandSuccess = "${if (seasonNumber == 0) "Specials" else "Season $seasonNumber"} ${if (monitored) "monitored" else "unmonitored"}"
                        )
                    }
                    clearSuccessAfterDelay()
                    loadSeries(seriesId, forceRefresh = true)
                }
                is Resource.Error -> _uiState.update {
                    it.copy(commandInProgress = null, commandError = "Could not update season monitoring: ${result.message}")
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun searchSeasonMissing(seasonNumber: Int) {
        val seriesId = _uiState.value.series?.id ?: return
        if (_uiState.value.commandInProgress != null) return
        detailScope.launch {
            _uiState.update { it.copy(commandInProgress = "Searching ${if (seasonNumber == 0) "specials" else "season $seasonNumber"}...") }
            when (val result = sonarrRepository.searchSeasonCommand(seriesId, seasonNumber)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(commandInProgress = null, commandSuccess = "Season search started") }
                    clearSuccessAfterDelay()
                }
                is Resource.Error -> _uiState.update {
                    it.copy(commandInProgress = null, commandError = "Could not search season: ${result.message}")
                }
                is Resource.Loading -> Unit
            }
        }
    }

    // ===== Episode level =====

    fun toggleEpisodeMonitored(episode: Episode) {
        if (_uiState.value.updatingEpisodeId != null) return
        detailScope.launch {
            _uiState.update { it.copy(updatingEpisodeId = episode.id) }
            when (val result = sonarrRepository.updateEpisodeMonitored(episode.id, !episode.monitored)) {
                is Resource.Success -> {
                    val updated = result.data ?: episode.copy(monitored = !episode.monitored)
                    _uiState.update { state ->
                        val current = state.episodesBySeasons[episode.seasonNumber].orEmpty()
                        state.copy(
                            updatingEpisodeId = null,
                            episodesBySeasons = state.episodesBySeasons +
                                (episode.seasonNumber to current.map { if (it.id == updated.id) updated else it })
                        )
                    }
                }
                is Resource.Error -> _uiState.update { it.copy(updatingEpisodeId = null, commandError = result.message) }
                is Resource.Loading -> Unit
            }
        }
    }

    fun searchEpisode(episodeId: Int) {
        if (_uiState.value.commandInProgress != null) return
        detailScope.launch {
            _uiState.update { it.copy(commandInProgress = "Searching episode...") }
            when (val result = sonarrRepository.searchEpisodeCommand(listOf(episodeId))) {
                is Resource.Success -> {
                    _uiState.update { it.copy(commandInProgress = null, commandSuccess = "Episode search started") }
                    clearSuccessAfterDelay()
                }
                is Resource.Error -> _uiState.update { it.copy(commandInProgress = null, commandError = result.message) }
                is Resource.Loading -> Unit
            }
        }
    }

    /** Opens the manual search sheet for one episode. */
    fun loadEpisodeReleases(episode: Episode) {
        releaseSearch.open(
            title = episode.displayTitle,
            load = { sonarrRepository.getReleasesForEpisode(episode.id) },
            grab = { release -> sonarrRepository.grabRelease(release.guid, release.indexerId) },
            onGrabbed = {
                _uiState.update { it.copy(commandSuccess = "Download started") }
                clearSuccessAfterDelay()
            }
        )
    }

    // ===== Bazarr =====

    fun refreshSeriesSubtitleStates(forceRefresh: Boolean = false) {
        val seriesId = _uiState.value.series?.id ?: return
        if (!_uiState.value.isBazarrConfigured) return
        detailScope.launch {
            _uiState.update { it.copy(isLoadingSubtitleStates = true) }
            when (val result = bazarrRepository.getEpisodeSubtitleStates(seriesId, forceRefresh = forceRefresh)) {
                is Resource.Success -> _uiState.update {
                    it.copy(isLoadingSubtitleStates = false, episodeSubtitleStates = result.data?.associateBy { s -> s.sonarrEpisodeId } ?: emptyMap())
                }
                is Resource.Error -> _uiState.update { it.copy(isLoadingSubtitleStates = false, episodeSubtitleStates = emptyMap()) }
                is Resource.Loading -> Unit
            }
        }
    }

    fun downloadEpisodeMissingSubtitles(episode: Episode) {
        if (!_uiState.value.isBazarrConfigured || _uiState.value.commandInProgress != null) return
        val seriesId = _uiState.value.series?.id ?: return
        val subtitleState = _uiState.value.episodeSubtitleStates[episode.id]
        if (subtitleState == null) {
            _uiState.update { it.copy(commandSuccess = "Subtitle status unavailable. Refresh and try again.") }
            clearSuccessAfterDelay()
            return
        }
        val missing = subtitleState.missingSubtitles
        if (missing.isEmpty()) {
            _uiState.update { it.copy(commandSuccess = "No missing subtitles to download for this episode.") }
            clearSuccessAfterDelay()
            return
        }
        detailScope.launch {
            _uiState.update { it.copy(commandInProgress = "Downloading missing subtitles...") }
            var successCount = 0
            var failedCount = 0
            missing.forEach { language ->
                when (bazarrRepository.downloadEpisodeSubtitle(seriesId, episode.id, language.code2, language.forced, language.hi)) {
                    is Resource.Success -> successCount++
                    is Resource.Error -> failedCount++
                    is Resource.Loading -> Unit
                }
            }
            _uiState.update {
                it.copy(
                    commandInProgress = null,
                    commandSuccess = if (failedCount == 0) {
                        "Queued $successCount subtitle download${if (successCount == 1) "" else "s"}"
                    } else {
                        "Queued $successCount, failed $failedCount subtitle download${if (failedCount == 1) "" else "s"}"
                    }
                )
            }
            clearSuccessAfterDelay()
            refreshSeriesSubtitleStates(forceRefresh = true)
        }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null, commandError = null) }
    }

    private fun clearSuccessAfterDelay() {
        clearSuccessJob?.cancel()
        clearSuccessJob = detailScope.launch {
            delay(3000)
            _uiState.update { it.copy(commandSuccess = null) }
        }
    }
}
