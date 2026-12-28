package com.example.mediamanager.ui.screens.sonarr

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.data.repository.TmdbRepository
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.domain.model.TmdbTVShow
import com.example.mediamanager.ui.addmedia.ADD_SEARCH_DEBOUNCE_MS
import com.example.mediamanager.ui.addmedia.AddBehaviorPreset
import com.example.mediamanager.ui.addmedia.AddOptionsFailure
import com.example.mediamanager.ui.addmedia.AddOptionsState
import com.example.mediamanager.ui.addmedia.SeriesAddOptions
import com.example.mediamanager.ui.addmedia.SeriesAddOptionsController
import com.example.mediamanager.ui.addmedia.tmdbOnlySeries
import com.example.mediamanager.ui.screens.radarr.AddedMedia
import com.example.mediamanager.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AddSeriesUiState(
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchResults: List<Series> = emptyList(),
    /** TMDB matches not returned by Sonarr, shown under "More Results". */
    val tmdbResults: List<TmdbTVShow> = emptyList(),
    val searchError: String? = null,
    val isTmdbConfigured: Boolean = false,
    val addingTvdbId: Int? = null,
    val addError: String? = null,
    val pendingConfirmation: Series? = null,
    val quickAddTmdbShow: TmdbTVShow? = null,
    val isLoadingPreSelected: Boolean = false,
    val added: AddedMedia? = null,
    val openLibrarySeriesId: Int? = null
)

@HiltViewModel
class AddSeriesViewModel @Inject constructor(
    private val sonarrRepository: SonarrRepository,
    private val settingsRepository: SettingsRepository,
    private val tmdbRepository: TmdbRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddSeriesUiState())
    val uiState: StateFlow<AddSeriesUiState> = _uiState.asStateFlow()

    private val optionsController = SeriesAddOptionsController(sonarrRepository, settingsRepository, viewModelScope)
    val optionsState: StateFlow<AddOptionsState<SeriesAddOptions>> = optionsController.state

    private var debounceJob: Job? = null
    private var searchJob: Job? = null

    private val tvdbId: Int = savedStateHandle.get<Int>("tvdbId") ?: -1

    init {
        optionsController.load()
        viewModelScope.launch {
            val configured = runCatching { settingsRepository.getCurrentSettings().isTmdbConfigured }.getOrDefault(false)
            _uiState.update { it.copy(isTmdbConfigured = configured) }
        }
        if (tvdbId > 0) lookupByTvdbId(tvdbId)
    }

    private fun lookupByTvdbId(tvdbId: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPreSelected = true) }
            when (val result = sonarrRepository.searchSeries("tvdb:$tvdbId")) {
                is Resource.Success -> {
                    val series = result.data?.firstOrNull { it.tvdbId == tvdbId } ?: result.data?.firstOrNull()
                    _uiState.update {
                        when {
                            series == null -> it.copy(
                                isLoadingPreSelected = false,
                                searchError = "This TVDB title was not found by Sonarr. Search by title instead."
                            )
                            series.id > 0 -> it.copy(isLoadingPreSelected = false, openLibrarySeriesId = series.id)
                            else -> it.copy(
                                isLoadingPreSelected = false,
                                searchResults = listOf(series),
                                pendingConfirmation = series
                            )
                        }
                    }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isLoadingPreSelected = false,
                        searchError = AddOptionsFailure.connectionMessage(result.message, "Sonarr") ?: result.message
                    )
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        debounceJob?.cancel()
        searchJob?.cancel()
        if (query.isBlank()) {
            _uiState.update {
                it.copy(isSearching = false, searchResults = emptyList(), tmdbResults = emptyList(), searchError = null)
            }
            return
        }
        debounceJob = viewModelScope.launch {
            delay(ADD_SEARCH_DEBOUNCE_MS)
            performSearch()
        }
    }

    fun submitSearch() {
        debounceJob?.cancel()
        performSearch()
    }

    fun clearSearch() = onSearchQueryChange("")

    private fun performSearch() {
        val query = _uiState.value.searchQuery.trim()
        if (query.isEmpty()) return
        searchJob?.cancel()
        _uiState.update { it.copy(isSearching = true, searchError = null) }
        searchJob = viewModelScope.launch {
            val includeTmdb = _uiState.value.isTmdbConfigured
            val sonarrDeferred = async { sonarrRepository.searchSeries(query) }
            val tmdbDeferred = async { if (includeTmdb) tmdbRepository.searchTVShows(query) else null }
            val sonarrResult = sonarrDeferred.await()
            val tmdbShows = (tmdbDeferred.await() as? Resource.Success)?.data.orEmpty()
            _uiState.update { state ->
                if (state.searchQuery.trim() != query) return@update state
                when (sonarrResult) {
                    is Resource.Success -> {
                        val series = sonarrResult.data.orEmpty()
                        state.copy(
                            isSearching = false,
                            searchResults = series,
                            tmdbResults = tmdbOnlySeries(series, tmdbShows)
                        )
                    }
                    else -> state.copy(
                        isSearching = false,
                        searchResults = emptyList(),
                        tmdbResults = tmdbShows,
                        searchError = AddOptionsFailure.connectionMessage(sonarrResult.message, "Sonarr")
                            ?: sonarrResult.message ?: "Search failed"
                    )
                }
            }
        }
    }

    suspend fun trailerUrlByTvdb(tvdbId: Int): String? =
        (tmdbRepository.getTVShowTrailerUrlByTvdbId(tvdbId) as? Resource.Success)?.data

    suspend fun trailerUrlByTmdb(tmdbId: Int): String? =
        (tmdbRepository.getTVShowTrailerUrl(tmdbId) as? Resource.Success)?.data

    fun updateOptions(transform: (SeriesAddOptions) -> SeriesAddOptions) {
        optionsController.update(transform)
        viewModelScope.launch { optionsController.persist() }
    }

    fun applyPreset(preset: AddBehaviorPreset) = updateOptions { it.applyPreset(preset) }

    fun applyFutureEpisodesPreset() = updateOptions { it.applyFutureEpisodesPreset() }

    fun retryOptions() = optionsController.retry()

    fun requestAdd(series: Series) {
        if (!optionsState.value.canAdd) {
            _uiState.update {
                it.copy(addError = optionsState.value.errorMessage
                    ?: "Load a quality profile and root folder before adding a show.")
            }
            return
        }
        _uiState.update { it.copy(pendingConfirmation = series, addError = null) }
    }

    fun dismissConfirmation() = _uiState.update { it.copy(pendingConfirmation = null) }

    fun openQuickAdd(show: TmdbTVShow) = _uiState.update { it.copy(quickAddTmdbShow = show) }

    fun dismissQuickAdd() = _uiState.update { it.copy(quickAddTmdbShow = null) }

    fun confirmAdd() {
        val series = _uiState.value.pendingConfirmation ?: return
        _uiState.update { it.copy(pendingConfirmation = null) }
        addSeries(series)
    }

    private fun addSeries(series: Series) {
        if (_uiState.value.addingTvdbId != null) return
        val options = optionsState.value
        val profileId = options.options.qualityProfileId
        if (!options.canAdd || profileId == null) {
            _uiState.update {
                it.copy(addError = options.errorMessage ?: "Load a quality profile and root folder before adding a show.")
            }
            return
        }
        _uiState.update { it.copy(addingTvdbId = series.tvdbId, addError = null) }
        viewModelScope.launch {
            optionsController.persist()
            val selected = options.options
            val result = sonarrRepository.addSeries(
                title = series.title,
                tvdbId = series.tvdbId,
                qualityProfileId = profileId,
                rootFolderPath = selected.rootFolderPath.ifBlank { "/tv/" },
                monitorMode = selected.monitorMode,
                searchForMissingEpisodes = selected.searchForMissingEpisodes,
                searchForCutoffUnmetEpisodes = selected.searchForCutoffUnmetEpisodes,
                seriesType = selected.seriesType,
                seasonFolder = selected.seasonFolder,
                monitorNewItems = selected.monitorNewItems,
                tags = selected.tagIds.sorted(),
                monitored = selected.monitored
            )
            when (result) {
                is Resource.Success -> {
                    val added = result.data
                    _uiState.update {
                        it.copy(
                            addingTvdbId = null,
                            added = added?.let { a -> AddedMedia(a.id, a.title) },
                            addError = if (added == null) "Failed to add show" else null
                        )
                    }
                }
                else -> _uiState.update {
                    it.copy(
                        addingTvdbId = null,
                        addError = "Failed to add show: " +
                            AddOptionsFailure.addFailureMessage(result.message, "Sonarr", "show")
                    )
                }
            }
        }
    }

    fun onQuickAdded(libraryId: Int, title: String) {
        _uiState.update { it.copy(quickAddTmdbShow = null, added = AddedMedia(libraryId, title)) }
    }

    fun onAddedHandled() = _uiState.update { it.copy(added = null) }

    fun onOpenLibraryHandled() = _uiState.update { it.copy(openLibrarySeriesId = null) }

    fun clearAddError() = _uiState.update { it.copy(addError = null) }
}
