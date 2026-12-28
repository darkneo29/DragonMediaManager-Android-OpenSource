package com.example.mediamanager.ui.screens.radarr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.local.datastore.LibraryKind
import com.example.mediamanager.data.local.datastore.LibraryLayout
import com.example.mediamanager.data.local.datastore.LibraryViewPreferences
import com.example.mediamanager.data.repository.BazarrRepository
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.domain.library.movieDownloadProgress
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
class RadarrViewModel @Inject constructor(
    private val radarrRepository: RadarrRepository,
    private val settingsRepository: SettingsRepository,
    private val bazarrRepository: BazarrRepository,
    private val viewPreferences: LibraryViewPreferences
) : ViewModel() {

    private val _uiState = MutableStateFlow(RadarrUiState())
    val uiState: StateFlow<RadarrUiState> = _uiState.asStateFlow()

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
            viewPreferences.options(LibraryKind.MOVIES)
                .distinctUntilChanged()
                .collect { options ->
                    val sort = MovieLibrarySort.entries.firstOrNull { it.name == options.sortName } ?: MovieLibrarySort.TITLE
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
                listOf(it.radarrUrl, it.radarrApiKey, it.bazarrUrl, it.bazarrApiKey)
            }.collect { settings ->
                serverGeneration++
                loadJob?.cancel()
                bulkJob?.cancel()
                filterJob?.cancel()
                val isConfigured = settings.isRadarrConfigured
                val isBazarrConfigured = settings.isBazarrConfigured
                _uiState.update {
                    it.copy(
                        movies = emptyList(),
                        filteredMovies = emptyList(),
                        isLoading = false,
                        isOffline = false,
                        isFiltering = false,
                        isBulkUpdating = false,
                        error = null,
                        actionMessage = null,
                        isConfigured = isConfigured,
                        isBazarrConfigured = isBazarrConfigured,
                        moviesWithMissingSubtitles = emptySet(),
                        downloadProgress = emptyMap(),
                        selectionMode = false,
                        selectedIds = emptySet(),
                        qualityProfiles = emptyList()
                    )
                }
                if (isConfigured) {
                    loadMovies()
                }
            }
        }
    }

    fun loadMovies(forceRefresh: Boolean = false) {
        if (!_uiState.value.isConfigured) return
        loadJob?.cancel()
        loadJob = viewModelScope.launch { reload(forceRefresh) }
    }

    private suspend fun reload(forceRefresh: Boolean) {
        _uiState.update { it.copy(isLoading = true, error = if (it.isOffline) it.error else null) }
        when (val result = radarrRepository.getMovies(forceRefresh)) {
            is Resource.Success -> {
                val movies = result.data ?: emptyList()
                _uiState.update { state ->
                    val ids = movies.mapTo(HashSet()) { it.id }
                    state.copy(
                        isLoading = false,
                        isOffline = false,
                        error = null,
                        isFiltering = movies.isNotEmpty(),
                        movies = movies,
                        filteredMovies = if (movies.isEmpty()) emptyList() else state.filteredMovies,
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
                        movies = if (result.isAccessDenied) emptyList() else result.data ?: state.movies,
                        downloadProgress = emptyMap(),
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
        val movies = snapshot.movies
        val query = snapshot.searchQuery
        val filter = snapshot.filter
        val sort = snapshot.sort
        if (movies.isEmpty()) {
            _uiState.update { it.copy(filteredMovies = emptyList(), isFiltering = false) }
            return
        }
        filterJob = viewModelScope.launch {
            val filtered = withContext(computeDispatcher) {
                filterAndSortMovies(movies, query, filter, sort)
            }
            _uiState.update { state ->
                if (state.movies === movies &&
                    state.searchQuery == query &&
                    state.filter == filter &&
                    state.sort == sort
                ) {
                    state.copy(filteredMovies = filtered, isFiltering = false)
                } else {
                    state
                }
            }
        }
    }

    /** Batch-fetch Bazarr's wanted movies to mark titles with missing subtitles. */
    private suspend fun loadSubtitleIndicators() {
        when (val result = bazarrRepository.getWantedMovies()) {
            is Resource.Success -> {
                val missingIds = result.data?.items?.map { it.radarrId }?.toSet() ?: emptySet()
                _uiState.update { it.copy(moviesWithMissingSubtitles = missingIds) }
            }
            is Resource.Error -> Unit // Non-critical
            is Resource.Loading -> Unit
        }
    }

    /** Refreshes live download progress from the Radarr queue (polled while the list is visible). */
    suspend fun refreshDownloadProgress() {
        val generation = serverGeneration
        if (_uiState.value.isOffline) return
        if (!_uiState.value.isConfigured) return
        val result = radarrRepository.getQueueItems()
        if (generation == serverGeneration && !_uiState.value.isOffline && result is Resource.Success) {
            val progress = movieDownloadProgress(result.data.orEmpty())
            _uiState.update { if (it.downloadProgress == progress) it else it.copy(downloadProgress = progress) }
        }
    }

    fun onSearchQueryChange(query: String) {
        if (_uiState.value.searchQuery == query) return
        _uiState.update { it.copy(searchQuery = query) }
        recomputeFiltered()
    }

    fun setFilter(filter: MovieLibraryFilter) {
        if (_uiState.value.filter == filter) return
        _uiState.update { it.copy(filter = filter) }
        recomputeFiltered()
    }

    fun setSort(sort: MovieLibrarySort) {
        if (_uiState.value.sort == sort) return
        _uiState.update { it.copy(sort = sort) }
        recomputeFiltered()
        viewModelScope.launch { viewPreferences.setSort(LibraryKind.MOVIES, sort.name) }
    }

    fun setLayout(layout: LibraryLayout) {
        if (_uiState.value.layout == layout) return
        _uiState.update { it.copy(layout = layout) }
        viewModelScope.launch { viewPreferences.setLayout(LibraryKind.MOVIES, layout) }
    }

    // ===== Multi-select =====

    fun toggleSelectionMode() {
        if (_uiState.value.isOffline) return
        _uiState.update { it.copy(selectionMode = !it.selectionMode, selectedIds = emptySet()) }
        if (_uiState.value.selectionMode) loadQualityProfiles()
    }

    /** Long-press enters selection mode with the pressed item selected. */
    fun startSelection(movieId: Int) {
        if (_uiState.value.isOffline) return
        val wasSelecting = _uiState.value.selectionMode
        _uiState.update { it.copy(selectionMode = true, selectedIds = it.selectedIds + movieId) }
        if (!wasSelecting) loadQualityProfiles()
    }

    fun toggleSelected(movieId: Int) {
        _uiState.update { state ->
            state.copy(selectedIds = if (movieId in state.selectedIds) state.selectedIds - movieId else state.selectedIds + movieId)
        }
    }

    private fun loadQualityProfiles() {
        if (_uiState.value.qualityProfiles.isNotEmpty()) return
        val generation = serverGeneration
        viewModelScope.launch {
            (radarrRepository.getQualityProfiles() as? Resource.Success<List<QualityProfile>>)?.data?.let { profiles ->
                if (generation == serverGeneration) _uiState.update { it.copy(qualityProfiles = profiles) }
            }
        }
    }

    fun bulkSetMonitored(monitored: Boolean) = runBulk(
        success = if (monitored) "Monitoring enabled" else "Monitoring disabled",
        reloadAfter = true
    ) { ids -> radarrRepository.editMovies(ids, monitored = monitored) }

    fun bulkSetQualityProfile(profile: QualityProfile) = runBulk(
        success = "Quality profile set to ${profile.name}",
        reloadAfter = true
    ) { ids -> radarrRepository.editMovies(ids, qualityProfileId = profile.id) }

    fun bulkSearch() = runBulk(success = "Search requested", reloadAfter = false) { ids ->
        radarrRepository.searchMoviesById(ids)
    }

    fun bulkDelete(deleteFiles: Boolean) = runBulk(
        success = if (deleteFiles) "Movies and files deleted" else "Movies removed from Radarr",
        reloadAfter = true
    ) { ids -> radarrRepository.deleteMovies(ids, deleteFiles = deleteFiles) }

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
                        it.copy(
                            isBulkUpdating = false,
                            actionMessage = success,
                            selectionMode = false,
                            selectedIds = emptySet()
                        )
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
        loadMovies(forceRefresh = true)
    }
}
