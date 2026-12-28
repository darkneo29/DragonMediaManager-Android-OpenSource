package com.example.mediamanager.ui.screens.radarr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.repository.BazarrRepository
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.ReleaseRadarRepository
import com.example.mediamanager.data.repository.SettingsRepository
import com.example.mediamanager.data.repository.TmdbRepository
import com.example.mediamanager.domain.model.BazarrMovieSubtitleState
import com.example.mediamanager.domain.model.MediaTag
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.MovieFile
import com.example.mediamanager.domain.model.MovieHistoryRecord
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.domain.model.RootFolder
import com.example.mediamanager.ui.screens.library.ReleaseSearchController
import com.example.mediamanager.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MovieDetailUiState(
    val isLoading: Boolean = false,
    val movie: Movie? = null,
    val error: String? = null,
    val isDeleted: Boolean = false,
    val isDeleting: Boolean = false,
    val actionMessage: String? = null,
    val isSearching: Boolean = false,
    val isRunningCommand: Boolean = false,
    val history: List<MovieHistoryRecord> = emptyList(),
    val isLoadingHistory: Boolean = false,
    val trailerUrl: String? = null,
    val isLoadingTrailer: Boolean = false,
    val isBazarrConfigured: Boolean = false,
    val subtitleState: BazarrMovieSubtitleState? = null,
    val isLoadingSubtitles: Boolean = false,
    // Files
    val movieFiles: List<MovieFile> = emptyList(),
    val isLoadingFiles: Boolean = true,
    val filesError: String? = null,
    // Edit options
    val qualityProfiles: List<QualityProfile> = emptyList(),
    val rootFolders: List<RootFolder> = emptyList(),
    val tags: List<MediaTag> = emptyList(),
    val isLoadingEditOptions: Boolean = false,
    val editOptionsError: String? = null,
    val isSaving: Boolean = false
)

@HiltViewModel
class MovieDetailViewModel @Inject constructor(
    private val radarrRepository: RadarrRepository,
    private val tmdbRepository: TmdbRepository,
    private val settingsRepository: SettingsRepository,
    private val bazarrRepository: BazarrRepository,
    private val releaseRadarRepository: ReleaseRadarRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MovieDetailUiState())
    val uiState: StateFlow<MovieDetailUiState> = _uiState.asStateFlow()

    private val detailJob = SupervisorJob(viewModelScope.coroutineContext[Job])
    private val detailScope = CoroutineScope(viewModelScope.coroutineContext + detailJob)
    private var loadJob: Job? = null
    private var filesJob: Job? = null
    private var editOptionsJob: Job? = null
    private var subtitleActionJob: Job? = null
    private var selectedId: Int? = null

    /** Manual search sheet state (null when closed). */
    val releaseSearch = ReleaseSearchController(detailScope)

    /** Whether this movie is followed in Release Radar. */
    val isFollowing: StateFlow<Boolean> = combine(releaseRadarRepository.followedMovieIds, _uiState) { ids, state ->
        state.movie?.id?.let { it in ids } ?: false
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
                            subtitleState = if (settings.isBazarrConfigured) it.subtitleState else null
                        )
                    }
                    if (settings.isBazarrConfigured && _uiState.value.movie != null && _uiState.value.subtitleState == null) {
                        loadSubtitleState(forceRefresh = true)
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
                val profilesDeferred = async { radarrRepository.getQualityProfiles(forceRefresh) }
                val foldersDeferred = async { radarrRepository.getRootFolders(forceRefresh) }
                val tagsDeferred = async { radarrRepository.getTags(forceRefresh) }
                Triple(profilesDeferred.await(), foldersDeferred.await(), tagsDeferred.await())
            }
            val tags = (tagsResult as? Resource.Success<List<MediaTag>>)?.data.orEmpty()
            val profileList = (profiles as? Resource.Success<List<QualityProfile>>)?.data.orEmpty()
            val folderList = (folders as? Resource.Success<List<RootFolder>>)?.data.orEmpty()
            val error = when {
                profiles is Resource.Error -> profiles.message ?: "Quality profiles could not be loaded."
                folders is Resource.Error -> folders.message ?: "Root folders could not be loaded."
                profileList.isEmpty() -> "Radarr returned no quality profiles."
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

    fun saveMovieEdits(updatedMovie: Movie, moveFiles: Boolean) {
        if (_uiState.value.isSaving) return
        detailScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            when (val result = radarrRepository.updateMovie(updatedMovie, moveFiles)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isSaving = false, movie = result.data ?: it.movie, actionMessage = "Movie updated") }
                    loadFiles(forceRefresh = true)
                }
                is Resource.Error -> _uiState.update { it.copy(isSaving = false, error = result.message) }
                is Resource.Loading -> Unit
            }
        }
    }

    // ===== Loading =====

    fun loadMovie(movieId: Int, forceRefresh: Boolean = false) {
        val isNewMovie = selectedId != movieId
        if (isNewMovie) {
            releaseSearch.dismiss()
            detailJob.cancelChildren()
            selectedId = movieId
        }
        // Reset isDeleted synchronously so switching items after a deletion never fires a stale deletion effect.
        _uiState.update { state ->
            val newMovie = state.movie?.id != movieId
            state.copy(
                isLoading = true,
                error = null,
                isDeleted = false,
                isDeleting = false,
                movie = if (newMovie) null else state.movie,
                history = if (newMovie) emptyList() else state.history,
                isLoadingHistory = false,
                trailerUrl = if (newMovie) null else state.trailerUrl,
                isLoadingTrailer = false,
                subtitleState = if (newMovie) null else state.subtitleState,
                isLoadingSubtitles = false,
                movieFiles = if (newMovie) emptyList() else state.movieFiles
            )
        }
        loadJob?.cancel()
        loadJob = detailScope.launch {
            if (isNewMovie) loadFiles(movieId, forceRefresh)
            when (val result = radarrRepository.getMovieById(movieId, forceRefresh)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isLoading = false, movie = result.data, error = null) }
                    loadSubtitleState(forceRefresh = true)
                    if (isNewMovie) {
                        loadHistory()
                        preloadTrailer()
                    }
                }
                is Resource.Error -> _uiState.update { it.copy(isLoading = false, error = result.message) }
                is Resource.Loading -> _uiState.update { it.copy(isLoading = true) }
            }
        }
    }

    fun consumeDeleted() {
        _uiState.update { it.copy(isDeleted = false) }
    }

    /** Pull-to-refresh: reloads the movie and its files. */
    fun refreshAll() {
        val id = selectedId ?: return
        loadMovie(id, forceRefresh = true)
        loadFiles(id, forceRefresh = true)
    }

    fun loadFiles(forceRefresh: Boolean = false) {
        val id = selectedId ?: return
        loadFiles(id, forceRefresh)
    }

    @Suppress("UNUSED_PARAMETER")
    private fun loadFiles(movieId: Int, forceRefresh: Boolean) {
        filesJob?.cancel()
        filesJob = detailScope.launch {
            _uiState.update { it.copy(isLoadingFiles = true, filesError = null) }
            when (val result = radarrRepository.getMovieFiles(movieId)) {
                is Resource.Success -> _uiState.update { it.copy(isLoadingFiles = false, movieFiles = result.data.orEmpty()) }
                is Resource.Error -> _uiState.update {
                    it.copy(isLoadingFiles = false, filesError = "Could not load movie files: ${result.message}")
                }
                is Resource.Loading -> Unit
            }
        }
    }

    /** Called by the file management sheet once a file is deleted. */
    fun onFileDeleted(fileId: Int) {
        _uiState.update { it.copy(movieFiles = it.movieFiles.filterNot { file -> file.id == fileId }) }
        selectedId?.let { loadMovie(it, forceRefresh = true) }
        loadFiles(forceRefresh = true)
    }

    private fun preloadTrailer() {
        val tmdbId = _uiState.value.movie?.tmdbId?.takeIf { it > 0 } ?: return
        detailScope.launch {
            _uiState.update { it.copy(isLoadingTrailer = true) }
            val url = (tmdbRepository.getMovieTrailerUrl(tmdbId) as? Resource.Success<String?>)?.data
            _uiState.update { it.copy(isLoadingTrailer = false, trailerUrl = url) }
        }
    }

    /** Opens the trailer URL, or a YouTube search when TMDB has none. */
    fun trailerUrlOrSearch(): String? {
        val state = _uiState.value
        state.trailerUrl?.let { return it }
        val movie = state.movie ?: return null
        val query = java.net.URLEncoder.encode("${movie.title} ${movie.year} trailer", "UTF-8")
        return "https://www.youtube.com/results?search_query=$query"
    }

    // ===== Release Radar =====

    fun toggleFollow() {
        val id = _uiState.value.movie?.id ?: return
        viewModelScope.launch { releaseRadarRepository.toggleMovie(id) }
    }

    // ===== Bazarr =====

    fun loadSubtitleState(forceRefresh: Boolean = false) {
        val movieId = _uiState.value.movie?.id ?: return
        if (!_uiState.value.isBazarrConfigured) return

        detailScope.launch {
            _uiState.update { it.copy(isLoadingSubtitles = true) }
            when (val result = bazarrRepository.getMovieSubtitleState(movieId, forceRefresh = forceRefresh)) {
                is Resource.Success -> _uiState.update { it.copy(isLoadingSubtitles = false, subtitleState = result.data) }
                is Resource.Error -> _uiState.update { it.copy(isLoadingSubtitles = false, subtitleState = null) }
                is Resource.Loading -> Unit
            }
        }
    }

    fun searchMissingSubtitles() {
        val movieId = _uiState.value.movie?.id ?: return
        if (!_uiState.value.isBazarrConfigured || subtitleActionJob?.isActive == true) return
        val knownMissing = _uiState.value.subtitleState?.missingSubtitles
        if (knownMissing != null && knownMissing.isEmpty()) {
            _uiState.update { it.copy(actionMessage = "No missing subtitles to search for.") }
            return
        }
        subtitleActionJob = detailScope.launch {
            when (val result = bazarrRepository.searchMissingMovieSubtitles(movieId)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(actionMessage = "Subtitle search triggered") }
                    loadSubtitleState(forceRefresh = true)
                }
                is Resource.Error -> _uiState.update { it.copy(error = result.message ?: "Failed to search subtitles") }
                is Resource.Loading -> Unit
            }
        }
    }

    fun downloadMissingSubtitles() {
        val movieId = _uiState.value.movie?.id ?: return
        val missing = _uiState.value.subtitleState?.missingSubtitles ?: emptyList()
        if (!_uiState.value.isBazarrConfigured || subtitleActionJob?.isActive == true) return
        if (missing.isEmpty()) {
            _uiState.update { it.copy(actionMessage = "No missing subtitles to download.") }
            return
        }
        subtitleActionJob = detailScope.launch {
            var successCount = 0
            var failedCount = 0
            missing.forEach { language ->
                when (bazarrRepository.downloadMovieSubtitle(movieId, language.code2, language.forced, language.hi)) {
                    is Resource.Success -> successCount++
                    is Resource.Error -> failedCount++
                    is Resource.Loading -> Unit
                }
            }
            _uiState.update {
                it.copy(
                    actionMessage = if (failedCount == 0) {
                        "Queued $successCount subtitle download${if (successCount == 1) "" else "s"}"
                    } else {
                        "Queued $successCount, failed $failedCount subtitle download${if (failedCount == 1) "" else "s"}"
                    }
                )
            }
            loadSubtitleState(forceRefresh = true)
        }
    }

    // ===== Actions =====

    fun deleteMovie(deleteFiles: Boolean, addImportExclusion: Boolean = false) {
        val movieId = _uiState.value.movie?.id ?: return
        if (_uiState.value.isDeleting || _uiState.value.isDeleted) return
        detailScope.launch {
            _uiState.update { it.copy(isDeleting = true) }
            when (val result = radarrRepository.deleteMovie(movieId, deleteFiles, addImportExclusion)) {
                is Resource.Success -> _uiState.update { it.copy(isDeleting = false, isDeleted = true) }
                is Resource.Error -> _uiState.update {
                    it.copy(isDeleting = false, error = "Could not delete the movie: ${result.message}")
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun searchMovie() {
        val movieId = _uiState.value.movie?.id ?: return
        if (_uiState.value.isSearching) return
        detailScope.launch {
            _uiState.update { it.copy(isSearching = true) }
            when (val result = radarrRepository.searchMovie(movieId)) {
                is Resource.Success -> _uiState.update {
                    it.copy(isSearching = false, actionMessage = "Search started! Radarr is looking for your movie.")
                }
                is Resource.Error -> _uiState.update {
                    it.copy(isSearching = false, error = "Could not start the movie search: ${result.message}")
                }
                is Resource.Loading -> Unit
            }
        }
    }

    fun refreshMovie() = runCommand("Refresh & scan started") { radarrRepository.refreshMovie(it) }

    fun renameFiles() = runCommand("Rename started") { radarrRepository.renameMovieFiles(it) }

    private fun runCommand(success: String, command: suspend (Int) -> Resource<Unit>) {
        val movieId = _uiState.value.movie?.id ?: return
        if (_uiState.value.isRunningCommand) return
        detailScope.launch {
            _uiState.update { it.copy(isRunningCommand = true) }
            when (val result = command(movieId)) {
                is Resource.Success -> {
                    _uiState.update { it.copy(isRunningCommand = false, actionMessage = success) }
                    refreshAll()
                }
                is Resource.Error -> _uiState.update { it.copy(isRunningCommand = false, error = result.message) }
                is Resource.Loading -> Unit
            }
        }
    }

    /** Opens the manual search sheet for this movie. */
    fun openManualSearch() {
        val movie = _uiState.value.movie ?: return
        releaseSearch.open(
            title = movie.title,
            load = { radarrRepository.getReleasesForMovie(movie.id) },
            grab = { release -> radarrRepository.grabRelease(release.guid, release.indexerId) },
            onGrabbed = { _uiState.update { it.copy(actionMessage = "Download started") } }
        )
    }

    fun loadHistory() {
        val movieId = _uiState.value.movie?.id ?: return
        detailScope.launch {
            _uiState.update { it.copy(isLoadingHistory = true) }
            when (val result = radarrRepository.getMovieHistory(movieId)) {
                is Resource.Success -> _uiState.update { it.copy(isLoadingHistory = false, history = result.data.orEmpty()) }
                is Resource.Error -> _uiState.update { it.copy(isLoadingHistory = false) }
                is Resource.Loading -> Unit
            }
        }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }
}
