package com.example.mediamanager.ui.screens.radarr

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.TmdbRepository
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.TmdbMovie
import com.example.mediamanager.ui.addmedia.ADD_SEARCH_DEBOUNCE_MS
import com.example.mediamanager.ui.addmedia.AddBehaviorPreset
import com.example.mediamanager.ui.addmedia.AddOptionsFailure
import com.example.mediamanager.ui.addmedia.AddOptionsState
import com.example.mediamanager.ui.addmedia.MovieAddOptions
import com.example.mediamanager.ui.addmedia.MovieAddOptionsController
import com.example.mediamanager.ui.addmedia.tmdbOnlyMovies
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

/** A successful add, consumed once by the screen (toast + navigate to detail). */
data class AddedMedia(val libraryId: Int, val title: String)

data class AddMovieUiState(
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchResults: List<Movie> = emptyList(),
    /** TMDB matches not returned by Radarr, shown under "More Results". */
    val tmdbResults: List<TmdbMovie> = emptyList(),
    val searchError: String? = null,
    val isTmdbConfigured: Boolean = false,
    val addingTmdbId: Int? = null,
    val addError: String? = null,
    /** Lookup result awaiting the confirmation sheet. */
    val pendingConfirmation: Movie? = null,
    /** TMDB-only match awaiting the Quick Add sheet. */
    val quickAddTmdbMovie: TmdbMovie? = null,
    val isLoadingPreSelected: Boolean = false,
    val added: AddedMedia? = null,
    /** Pre-selected title already in the library: open its detail instead. */
    val openLibraryMovieId: Int? = null
)

@HiltViewModel
class AddMovieViewModel @Inject constructor(
    private val radarrRepository: RadarrRepository,
    private val settingsRepository: SettingsRepository,
    private val tmdbRepository: TmdbRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddMovieUiState())
    val uiState: StateFlow<AddMovieUiState> = _uiState.asStateFlow()

    private val optionsController = MovieAddOptionsController(radarrRepository, settingsRepository, viewModelScope)
    val optionsState: StateFlow<AddOptionsState<MovieAddOptions>> = optionsController.state

    private var debounceJob: Job? = null
    private var searchJob: Job? = null

    private val tmdbId: Int = savedStateHandle.get<Int>("tmdbId") ?: -1

    init {
        optionsController.load()
        viewModelScope.launch {
            val configured = runCatching { settingsRepository.getCurrentSettings().isTmdbConfigured }.getOrDefault(false)
            _uiState.update { it.copy(isTmdbConfigured = configured) }
        }
        if (tmdbId > 0) lookupByTmdbId(tmdbId)
    }

    private fun lookupByTmdbId(tmdbId: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingPreSelected = true) }
            when (val result = radarrRepository.searchMovies("tmdb:$tmdbId")) {
                is Resource.Success -> {
                    val movie = result.data?.firstOrNull { it.tmdbId == tmdbId } ?: result.data?.firstOrNull()
                    _uiState.update {
                        when {
                            movie == null -> it.copy(
                                isLoadingPreSelected = false,
                                searchError = "This TMDB title was not found by Radarr. Search by title instead."
                            )
                            movie.id > 0 -> it.copy(isLoadingPreSelected = false, openLibraryMovieId = movie.id)
                            else -> it.copy(
                                isLoadingPreSelected = false,
                                searchResults = listOf(movie),
                                pendingConfirmation = movie
                            )
                        }
                    }
                }
                is Resource.Error -> _uiState.update {
                    it.copy(
                        isLoadingPreSelected = false,
                        searchError = AddOptionsFailure.connectionMessage(result.message, "Radarr") ?: result.message
                    )
                }
                is Resource.Loading -> Unit
            }
        }
    }

    // ---- Search ----------------------------------------------------------------------------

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

    /** Search immediately (keyboard search action / Search button). */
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
            val radarrDeferred = async { radarrRepository.searchMovies(query) }
            val tmdbDeferred = async { if (includeTmdb) tmdbRepository.searchMovies(query) else null }
            val radarrResult = radarrDeferred.await()
            // TMDB is supplementary: failures are ignored.
            val tmdbMovies = (tmdbDeferred.await() as? Resource.Success)?.data.orEmpty()
            _uiState.update { state ->
                if (state.searchQuery.trim() != query) return@update state
                when (radarrResult) {
                    is Resource.Success -> {
                        val movies = radarrResult.data.orEmpty()
                        state.copy(
                            isSearching = false,
                            searchResults = movies,
                            tmdbResults = tmdbOnlyMovies(movies, tmdbMovies)
                        )
                    }
                    else -> state.copy(
                        isSearching = false,
                        searchResults = emptyList(),
                        tmdbResults = tmdbMovies,
                        searchError = AddOptionsFailure.connectionMessage(radarrResult.message, "Radarr")
                            ?: radarrResult.message ?: "Search failed"
                    )
                }
            }
        }
    }

    suspend fun trailerUrl(tmdbId: Int): String? =
        (tmdbRepository.getMovieTrailerUrl(tmdbId) as? Resource.Success)?.data

    // ---- Options ---------------------------------------------------------------------------

    fun updateOptions(transform: (MovieAddOptions) -> MovieAddOptions) {
        optionsController.update(transform)
        viewModelScope.launch { optionsController.persist() }
    }

    fun applyPreset(preset: AddBehaviorPreset) = updateOptions { it.applyPreset(preset) }

    fun retryOptions() = optionsController.retry()

    // ---- Add -------------------------------------------------------------------------------

    fun requestAdd(movie: Movie) {
        if (!optionsState.value.canAdd) {
            _uiState.update {
                it.copy(addError = optionsState.value.errorMessage
                    ?: "Load a quality profile and root folder before adding a movie.")
            }
            return
        }
        _uiState.update { it.copy(pendingConfirmation = movie, addError = null) }
    }

    fun dismissConfirmation() = _uiState.update { it.copy(pendingConfirmation = null) }

    fun openQuickAdd(movie: TmdbMovie) = _uiState.update { it.copy(quickAddTmdbMovie = movie) }

    fun dismissQuickAdd() = _uiState.update { it.copy(quickAddTmdbMovie = null) }

    fun confirmAdd() {
        val movie = _uiState.value.pendingConfirmation ?: return
        _uiState.update { it.copy(pendingConfirmation = null) }
        addMovie(movie)
    }

    private fun addMovie(movie: Movie) {
        if (_uiState.value.addingTmdbId != null) return
        val options = optionsState.value
        val profileId = options.options.qualityProfileId
        if (!options.canAdd || profileId == null) {
            _uiState.update {
                it.copy(addError = options.errorMessage ?: "Load a quality profile and root folder before adding a movie.")
            }
            return
        }
        _uiState.update { it.copy(addingTmdbId = movie.tmdbId, addError = null) }
        viewModelScope.launch {
            optionsController.persist()
            val selected = options.options
            val result = radarrRepository.addMovie(
                title = movie.title,
                tmdbId = movie.tmdbId,
                qualityProfileId = profileId,
                rootFolderPath = selected.rootFolderPath.ifBlank { "/movies/" },
                monitorMode = selected.monitorMode,
                minimumAvailability = selected.minimumAvailability,
                searchForMovie = selected.searchForMovie,
                addMethod = "manual",
                tags = selected.tagIds.sorted()
            )
            when (result) {
                is Resource.Success -> {
                    val added = result.data
                    _uiState.update {
                        it.copy(
                            addingTmdbId = null,
                            added = added?.let { a -> AddedMedia(a.id, a.title) },
                            addError = if (added == null) "Failed to add movie" else null
                        )
                    }
                }
                else -> _uiState.update {
                    it.copy(
                        addingTmdbId = null,
                        addError = "Failed to add movie: " +
                            AddOptionsFailure.addFailureMessage(result.message, "Radarr", "movie")
                    )
                }
            }
        }
    }

    /** Called by Quick Add when a TMDB-only result was added. */
    fun onQuickAdded(libraryId: Int, title: String) {
        _uiState.update { it.copy(quickAddTmdbMovie = null, added = AddedMedia(libraryId, title)) }
    }

    fun onAddedHandled() = _uiState.update { it.copy(added = null) }

    fun onOpenLibraryHandled() = _uiState.update { it.copy(openLibraryMovieId = null) }

    fun clearAddError() = _uiState.update { it.copy(addError = null) }
}
