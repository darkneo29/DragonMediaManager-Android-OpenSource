package com.example.mediamanager.ui.screens.sonarr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.local.datastore.LibraryKind
import com.example.mediamanager.data.local.datastore.LibraryLayout
import com.example.mediamanager.data.local.datastore.LibraryViewPreferences
import com.example.mediamanager.data.repository.BazarrRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.domain.library.seriesDownloadActivity
import com.example.mediamanager.domain.model.CommandResult
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SonarrViewModel @Inject constructor(
    private val sonarrRepository: SonarrRepository,
    private val settingsRepository: SettingsRepository,
    private val bazarrRepository: BazarrRepository,
    private val viewPreferences: LibraryViewPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(SonarrUiState())
    val uiState: StateFlow<SonarrUiState> = _uiState.asStateFlow()

    private var serverGeneration = 0
    private var loadJob: Job? = null
    private var bulkJob: Job? = null
    private var filterJob: Job? = null
    internal var computeDispatcher: CoroutineDispatcher = Dispatchers.Default

    init {
        observeSettings()
        observeViewOptions()
    }

    private fun observeViewOptions() {
        viewModelScope.launch {
            viewPreferences.options(LibraryKind.TV_SHOWS)
                .distinctUntilChanged()
                .collect { options ->
                    val sort = SeriesLibrarySort.entries.firstOrNull { it.name == options.sortName } ?: SeriesLibrarySort.TITLE
                    val sortChanged = _uiState.value.sort != sort
                    _uiState.update { state ->
                        if (state.layout == options.layout && state.sort == sort) {
                            state
                        } else {
                            state.copy(layout = options.layout, sort = sort)
                        }
                    }
                    if (sortChanged) {
                        recomputeFiltered()
                    }
                }
        }
    }

    private fun observeSettings() {
        viewModelScope.launch {
            settingsRepository.settings.distinctUntilChangedBy {
                listOf(it.sonarrUrl, it.sonarrApiKey, it.bazarrUrl, it.bazarrApiKey)
            }.collect { settings ->
                serverGeneration++
                loadJob?.cancel()
                bulkJob?.cancel()
                filterJob?.cancel()
                val isConfigured = settings.isSonarrConfigured
                val isBazarrConfigured = settings.isBazarrConfigured
                _uiState.update {
                    it.copy(
                        series = emptyList(),
                        filteredSeries = emptyList(),
                        isLoading = false,
                        isOffline = false,
                        isFiltering = false,
                        isBulkUpdating = false,
                        error = null,
                        actionMessage = null,
                        isConfigured = isConfigured,
                        isBazarrConfigured = isBazarrConfigured,
                        seriesWithMissingSubtitles = emptySet(),
                        downloadActivity = emptyMap(),
                        selectionMode = false,
                        selectedIds = emptySet(),
                        qualityProfiles = emptyList()
                    )
                }
                if (isConfigured) {
                    loadSeries()
                }
            }
        }
    }

    fun loadSeries(forceRefresh: Boolean = false) {
        if (!_uiState.value.isConfigured) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch { reload(forceRefresh) }
    }

    private suspend fun reload(forceRefresh: Boolean) {
        _uiState.update { it.copy(isLoading = true, error = if (it.isOffline) it.error else null) }
        when (val result = sonarrRepository.getSeries(forceRefresh)) {
            is Resource.Success -> {
                val series = result.data ?: emptyList()
                _uiState.update { state ->
                    val ids = series.mapTo(HashSet()) { it.id }
                    state.copy(
                        isLoading = false,
                        isOffline = false,
                        error = null,
                        isFiltering = series.isNotEmpty(),
                        series = series,
                        filteredSeries = if (series.isEmpty()) emptyList() else state.filteredSeries,
                        selectedIds = state.selectedIds.filterTo(HashSet()) { it in ids }
                    )
                }
                recomputeFiltered()
                if (_uiState.value.isBazarrConfigured) {
                    loadSubtitleIndicators()
                }
            }
            is Resource.Error -> {
                _uiState.update { state ->
                    val offline = !result.isAccessDenied && (result.isOffline || state.isOffline)
                    state.copy(
                        isLoading = false,
                        isOffline = offline,
                        error = result.message,
                        series = if (result.isAccessDenied) emptyList() else result.data ?: state.series,
                        downloadActivity = emptyMap(),
                        selectionMode = false,
                        selectedIds = emptySet()
                    )
                }
                recomputeFiltered()
            }
            is Resource.Loading -> _uiState.update { it.copy(isLoading = true) }
        }
    }

    private fun recomputeFiltered() {
        filterJob?.cancel()
        val snapshot = _uiState.value
        val series = snapshot.series
        val query = snapshot.searchQuery
        val filter = snapshot.filter
        val sort = snapshot.sort
        if (series.isEmpty()) {
            _uiState.update { it.copy(filteredSeries = emptyList(), isFiltering = false) }
            return
        }
        filterJob = viewModelScope.launch {
            val filtered = withContext(computeDispatcher) {
                filterAndSortSeries(series, query, filter, sort)
            }
            _uiState.update { state ->
                if (state.series === series &&
                    state.searchQuery == query &&
                    state.filter == filter &&
                    state.sort == sort
                ) {
                    state.copy(filteredSeries = filtered, isFiltering = false)
                } else {
                    state
                }
            }
        }
    }

    private suspend fun loadSubtitleIndicators() {
        when (val result = bazarrRepository.getWantedEpisodes()) {
            is Resource.Success -> {
                val missingSeriesIds = result.data?.items?.map { it.sonarrSeriesId }?.toSet() ?: emptySet()
                _uiState.update { it.copy(seriesWithMissingSubtitles = missingSeriesIds) }
            }
            is Resource.Error -> Unit // Non-critical
            is Resource.Loading -> Unit
        }
    }

    /** Refreshes live download activity from the Sonarr queue (polled while the list is visible). */
    suspend fun refreshDownloadProgress() {
        val generation = serverGeneration
        if (_uiState.value.isOffline) return
        if (!_uiState.value.isConfigured) return
        val result = sonarrRepository.getQueueItems()
        if (generation == serverGeneration && !_uiState.value.isOffline && result is Resource.Success) {
            val activity = seriesDownloadActivity(result.data.orEmpty())
            _uiState.update { if (it.downloadActivity == activity) it else it.copy(downloadActivity = activity) }
        }
    }

    fun onSearchQueryChange(query: String) {
        if (_uiState.value.searchQuery == query) return
        _uiState.update { it.copy(searchQuery = query) }
        recomputeFiltered()
    }

    fun setFilter(filter: SeriesLibraryFilter) {
        if (_uiState.value.filter == filter) return
        _uiState.update { it.copy(filter = filter) }
        recomputeFiltered()
    }

    fun setSort(sort: SeriesLibrarySort) {
        if (_uiState.value.sort == sort) return
        _uiState.update { it.copy(sort = sort) }
        recomputeFiltered()
        viewModelScope.launch { viewPreferences.setSort(LibraryKind.TV_SHOWS, sort.name) }
    }

    fun setLayout(layout: LibraryLayout) {
        if (_uiState.value.layout == layout) return
        _uiState.update { it.copy(layout = layout) }
        viewModelScope.launch { viewPreferences.setLayout(LibraryKind.TV_SHOWS, layout) }
    }

    // ===== Multi-select =====

    fun toggleSelectionMode() {
        if (_uiState.value.isOffline) return
        _uiState.update { it.copy(selectionMode = !it.selectionMode, selectedIds = emptySet()) }
        if (_uiState.value.selectionMode) loadQualityProfiles()
    }

    fun startSelection(seriesId: Int) {
        if (_uiState.value.isOffline) return
        val wasSelecting = _uiState.value.selectionMode
        _uiState.update { it.copy(selectionMode = true, selectedIds = it.selectedIds + seriesId) }
        if (!wasSelecting) loadQualityProfiles()
    }

    fun toggleSelected(seriesId: Int) {
        _uiState.update { state ->
            state.copy(selectedIds = if (seriesId in state.selectedIds) state.selectedIds - seriesId else state.selectedIds + seriesId)
        }
    }

    private fun loadQualityProfiles() {
        if (_uiState.value.qualityProfiles.isNotEmpty()) return
        val generation = serverGeneration
        viewModelScope.launch {
            (sonarrRepository.getQualityProfiles() as? Resource.Success<List<QualityProfile>>)?.data?.let { profiles ->
                if (generation == serverGeneration) _uiState.update { it.copy(qualityProfiles = profiles) }
            }
        }
    }

    fun bulkSetMonitored(monitored: Boolean) = runBulk(
        success = if (monitored) "Monitoring enabled" else "Monitoring disabled",
        reloadAfter = true
    ) { ids -> sonarrRepository.editSeries(ids, monitored = monitored) }

    fun bulkSetQualityProfile(profile: QualityProfile) = runBulk(
        success = "Quality profile set to ${profile.name}",
        reloadAfter = true
    ) { ids -> sonarrRepository.editSeries(ids, qualityProfileId = profile.id) }

    /** Sonarr has no multi-series search command; searches run per series. */
    fun bulkSearch() = runBulk(success = "Search requested", reloadAfter = false) { ids ->
        val failures = ids.mapNotNull { id ->
            when (val result = sonarrRepository.searchSeriesCommand(id)) {
                is Resource.Error<CommandResult> -> result.message ?: "Request failed"
                else -> null
            }
        }
        if (failures.isEmpty()) Resource.Success(Unit) else Resource.Error("${failures.size} searches failed: ${failures.first()}")
    }

    fun bulkDelete(deleteFiles: Boolean) = runBulk(
        success = if (deleteFiles) "Shows and files deleted" else "Shows removed from Sonarr",
        reloadAfter = true
    ) { ids -> sonarrRepository.deleteSeriesBulk(ids, deleteFiles = deleteFiles) }

    private fun runBulk(success: String, reloadAfter: Boolean, action: suspend (List<Int>) -> Resource<Unit>) {
        val state = _uiState.value
        val ids = state.selectedIds.toList()
        if (state.isOffline || state.isBulkUpdating || !state.isConfigured || ids.isEmpty()) return
        _uiState.update { it.copy(isBulkUpdating = true, error = null, actionMessage = null) }
        bulkJob = viewModelScope.launch {
            when (val result = action(ids)) {
                is Resource.Success -> {
                    if (reloadAfter) {
                        loadJob?.cancel()
                        reload(forceRefresh = true)
                    }
                    _uiState.update {
                        it.copy(isBulkUpdating = false, actionMessage = success, selectionMode = false, selectedIds = emptySet())
                    }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isBulkUpdating = false, error = result.message ?: "Bulk action failed")
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    fun refresh() {
        loadSeries(forceRefresh = true)
    }
}
