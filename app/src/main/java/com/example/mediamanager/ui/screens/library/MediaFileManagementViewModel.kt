package com.example.mediamanager.ui.screens.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.data.repository.SonarrRepository
import com.example.mediamanager.domain.library.MediaFileRecovery
import com.example.mediamanager.domain.library.MediaFileRecoveryService
import com.example.mediamanager.domain.library.MediaFileRecoveryState
import com.example.mediamanager.domain.library.MediaFileTarget
import com.example.mediamanager.domain.library.RecoveryException
import com.example.mediamanager.domain.model.Episode
import com.example.mediamanager.domain.model.MediaDownloadHistory
import com.example.mediamanager.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Radarr/Sonarr implementation of the recovery steps, backed by the repositories. */
class ArrMediaFileRecoveryService(
    override val target: MediaFileTarget,
    private val radarr: RadarrRepository,
    private val sonarr: SonarrRepository
) : MediaFileRecoveryService {

    private val isMovie get() = target.kind == MediaFileTarget.Kind.MOVIE

    override suspend fun history(): List<MediaDownloadHistory> =
        if (isMovie) radarr.getMovieDownloadHistory(target.libraryId).orThrow()
        else sonarr.getSeriesDownloadHistory(target.libraryId).orThrow()

    override suspend fun affectedEpisodes(): List<Episode> {
        if (isMovie) return emptyList()
        return sonarr.getAllEpisodes(target.libraryId).orThrow()
            .filter { it.seriesId == target.libraryId && it.episodeFileId == target.id }
            .sortedWith(compareBy({ it.seasonNumber }, { it.episodeNumber }))
    }

    override suspend fun deleteFile() {
        // Recheck ownership immediately before deleting the file selected in the UI.
        val identity = if (isMovie) radarr.getMovieFileIdentity(target.id).orThrow()
        else sonarr.getEpisodeFileIdentity(target.id).orThrow()
        val owner = if (isMovie) identity.movieId else identity.seriesId
        if (identity.id != target.id || owner != target.libraryId) {
            throw RecoveryException("This file no longer belongs to this title. Close this screen and refresh the library.")
        }
        if (isMovie) radarr.deleteMovieFile(target.id).orThrow() else sonarr.deleteEpisodeFile(target.id).orThrow()
    }

    override suspend fun blockRelease(historyId: Int) {
        if (isMovie) radarr.markHistoryFailed(historyId).orThrow() else sonarr.markHistoryFailed(historyId).orThrow()
    }

    override suspend fun search(episodeIds: List<Int>) {
        if (isMovie) {
            radarr.searchMovie(target.libraryId).orThrow()
        } else {
            if (episodeIds.isEmpty()) {
                throw RecoveryException("No episodes could be matched to this file. Refresh the show before searching.")
            }
            sonarr.searchEpisodeCommand(episodeIds.distinct().sorted()).orThrow()
        }
    }

    private fun <T> Resource<T>.orThrow(): T = when (this) {
        is Resource.Success -> data ?: throw RecoveryException("${target.serviceName} returned an empty response.")
        is Resource.Error -> throw RecoveryException(message ?: "${target.serviceName} request failed.")
        is Resource.Loading -> throw RecoveryException("${target.serviceName} request did not finish.")
    }
}

/** Hosts a [MediaFileRecovery] for the file management sheet. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MediaFileManagementViewModel @Inject constructor(
    private val radarr: RadarrRepository,
    private val sonarr: SonarrRepository
) : ViewModel() {

    private val recovery = MutableStateFlow<MediaFileRecovery?>(null)
    private var prepareJob: Job? = null
    private var recoverJob: Job? = null

    val state: StateFlow<MediaFileRecoveryState?> = recovery
        .flatMapLatest { it?.state ?: flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val target: MediaFileTarget? get() = recovery.value?.target

    /** Starts managing [target]; keeps an in-progress recovery for the same file. */
    fun start(target: MediaFileTarget) {
        val current = recovery.value
        if (current != null && current.target == target && !current.state.value.completed) return
        prepareJob?.cancel()
        recoverJob?.cancel()
        val created = MediaFileRecovery(ArrMediaFileRecoveryService(target, radarr, sonarr))
        recovery.value = created
        prepareJob = viewModelScope.launch { created.prepare() }
    }

    fun recheckHistory() {
        val current = recovery.value ?: return
        if (current.state.value.isWorking || recoverJob?.isActive == true) return
        prepareJob?.cancel()
        prepareJob = viewModelScope.launch { current.prepare() }
    }

    fun recover(blockRelease: Boolean, search: Boolean, onFileDeleted: () -> Unit) {
        val current = recovery.value ?: return
        if (current.state.value.isWorking || recoverJob?.isActive == true) return
        prepareJob?.cancel()
        recoverJob = viewModelScope.launch { current.recover(blockRelease, search, onFileDeleted) }
    }
}
