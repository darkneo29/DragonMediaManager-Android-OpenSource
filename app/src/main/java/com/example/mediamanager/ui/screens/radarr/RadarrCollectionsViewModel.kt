package com.example.mediamanager.ui.screens.radarr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.mediamanager.data.repository.RadarrRepository
import com.example.mediamanager.domain.model.RadarrCollection
import com.example.mediamanager.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RadarrCollectionsUiState(
    val isLoading: Boolean = true,
    val collections: List<RadarrCollection> = emptyList(),
    val updatingId: Int? = null,
    val error: String? = null,
    val message: String? = null
)

/** "Untitled Collection" when Radarr returns no title. */
val RadarrCollection.displayTitle: String
    get() = title.trim().ifEmpty { "Untitled Collection" }

/** "1 missing movie" / "N missing movies". */
fun RadarrCollection.missingLabel(): String =
    if (missingMovies == 1) "1 missing movie" else "$missingMovies missing movies"

@HiltViewModel
class RadarrCollectionsViewModel @Inject constructor(
    private val radarrRepository: RadarrRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(RadarrCollectionsUiState())
    val uiState: StateFlow<RadarrCollectionsUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
    }

    fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch { reload() }
    }

    private suspend fun reload() {
        _uiState.update { it.copy(isLoading = true, error = null) }
        when (val result = radarrRepository.getCollections()) {
            is Resource.Success -> _uiState.update {
                it.copy(
                    isLoading = false,
                    collections = result.data.orEmpty().sortedBy { collection -> collection.displayTitle.lowercase() }
                )
            }
            is Resource.Error -> _uiState.update { it.copy(isLoading = false, error = result.message) }
            is Resource.Loading -> Unit
        }
    }

    fun setMonitored(collection: RadarrCollection, monitored: Boolean) =
        update(collection, monitored = monitored)

    fun setSearchOnAdd(collection: RadarrCollection, searchOnAdd: Boolean) =
        update(collection, searchOnAdd = searchOnAdd)

    fun monitorMissingMovies(collection: RadarrCollection) =
        update(collection, monitorMovies = true, message = "Monitoring missing movies in ${collection.displayTitle}")

    private fun update(
        collection: RadarrCollection,
        monitored: Boolean? = null,
        monitorMovies: Boolean? = null,
        searchOnAdd: Boolean? = null,
        message: String? = null
    ) {
        if (_uiState.value.updatingId != null) return
        _uiState.update { it.copy(updatingId = collection.id) }
        viewModelScope.launch {
            when (val result = radarrRepository.updateCollectionOptions(collection.id, monitored, monitorMovies, searchOnAdd)) {
                is Resource.Success -> {
                    reload()
                    _uiState.update { it.copy(updatingId = null, message = message) }
                }
                is Resource.Error -> _uiState.update { it.copy(updatingId = null, error = result.message) }
                is Resource.Loading -> Unit
            }
        }
    }

    fun clearError() = _uiState.update { it.copy(error = null) }
    fun clearMessage() = _uiState.update { it.copy(message = null) }
}
