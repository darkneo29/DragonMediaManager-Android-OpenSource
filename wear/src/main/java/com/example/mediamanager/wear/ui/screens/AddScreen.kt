package com.example.mediamanager.wear.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.wear.compose.foundation.lazy.ScalingLazyListAnchorType
import androidx.wear.compose.material.*
import com.example.mediamanager.wear.data.dashboard.WearDashboardRepository
import com.example.mediamanager.wear.data.dto.WearQualityProfileDto
import com.example.mediamanager.wear.data.dto.WearRootFolderDto
import com.example.mediamanager.wear.data.repository.WearRadarrRepository
import com.example.mediamanager.wear.data.repository.WearSettingsRepository
import com.example.mediamanager.wear.data.repository.WearSonarrRepository
import com.example.mediamanager.wear.util.SearchResultsCache
import com.example.mediamanager.wear.util.WearResource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AddRetryAction {
    LOAD_OPTIONS,
    ADD_ITEM
}

data class AddUiState(
    val title: String = "",
    val isLoading: Boolean = true,
    val qualityProfiles: List<WearQualityProfileDto> = emptyList(),
    val rootFolders: List<WearRootFolderDto> = emptyList(),
    val selectedProfileIndex: Int = 0,
    val selectedFolderIndex: Int = 0,
    val isAdding: Boolean = false,
    val isSuccess: Boolean = false,
    val error: String? = null,
    val retryAction: AddRetryAction? = null
)

@HiltViewModel
class AddViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val radarrRepository: WearRadarrRepository,
    private val sonarrRepository: WearSonarrRepository,
    private val settingsRepository: WearSettingsRepository,
    private val searchResultsCache: SearchResultsCache,
    private val dashboardRepository: WearDashboardRepository
) : ViewModel() {

    private val mediaType: String = savedStateHandle["mediaType"] ?: "movie"
    private val itemIndex: Int = savedStateHandle["itemIndex"] ?: 0

    private val _uiState = MutableStateFlow(AddUiState())
    val uiState: StateFlow<AddUiState> = _uiState

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            val title = if (mediaType == "movie") {
                searchResultsCache.movieResults.getOrNull(itemIndex)?.title
            } else {
                searchResultsCache.seriesResults.getOrNull(itemIndex)?.title
            }

            if (title == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Search result expired. Return to results and try again.",
                        retryAction = null
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    title = title,
                    isLoading = true,
                    error = null,
                    retryAction = null
                )
            }

            val profilesRequest = async {
                if (mediaType == "movie") {
                    radarrRepository.getQualityProfiles()
                } else {
                    sonarrRepository.getQualityProfiles()
                }
            }

            val foldersRequest = async {
                if (mediaType == "movie") {
                    radarrRepository.getRootFolders()
                } else {
                    sonarrRepository.getRootFolders()
                }
            }

            val profilesResult = profilesRequest.await()

            val profiles = when (profilesResult) {
                is WearResource.Success -> profilesResult.data
                is WearResource.Error -> {
                    foldersRequest.cancel()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = profilesResult.message,
                            retryAction = AddRetryAction.LOAD_OPTIONS
                        )
                    }
                    return@launch
                }
                is WearResource.Loading -> {
                    foldersRequest.cancel()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = "Unable to load quality profiles",
                            retryAction = AddRetryAction.LOAD_OPTIONS
                        )
                    }
                    return@launch
                }
            }

            val foldersResult = foldersRequest.await()
            val folders = when (foldersResult) {
                is WearResource.Success -> foldersResult.data
                is WearResource.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = foldersResult.message,
                            retryAction = AddRetryAction.LOAD_OPTIONS
                        )
                    }
                    return@launch
                }
                is WearResource.Loading -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = "Unable to load root folders",
                            retryAction = AddRetryAction.LOAD_OPTIONS
                        )
                    }
                    return@launch
                }
            }

            if (profiles.isEmpty() || folders.isEmpty()) {
                val missingOption = if (profiles.isEmpty()) "quality profiles" else "root folders"
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "No $missingOption found. Configure them on your server, then retry.",
                        retryAction = AddRetryAction.LOAD_OPTIONS
                    )
                }
                return@launch
            }

            val settings = settingsRepository.settings.first()
            val defaultProfileId = settings.defaultQualityProfileId(mediaType)
            val defaultFolderPath = settings.defaultRootFolderPath(mediaType)
            val selectedProfileIndex = profiles.indexOfFirst { it.id == defaultProfileId }
                .takeIf { it >= 0 } ?: 0
            val selectedFolderIndex = folders.indexOfFirst { it.path == defaultFolderPath }
                .takeIf { it >= 0 } ?: 0

            _uiState.update { it.copy(
                isLoading = false,
                qualityProfiles = profiles,
                rootFolders = folders,
                selectedProfileIndex = selectedProfileIndex,
                selectedFolderIndex = selectedFolderIndex,
                error = null,
                retryAction = null
            ) }
        }
    }

    fun retry() {
        when (_uiState.value.retryAction) {
            AddRetryAction.LOAD_OPTIONS -> loadData()
            AddRetryAction.ADD_ITEM -> addItem()
            null -> Unit
        }
    }

    fun selectProfile(index: Int) {
        _uiState.update { it.copy(selectedProfileIndex = index) }
    }

    fun selectFolder(index: Int) {
        _uiState.update { it.copy(selectedFolderIndex = index) }
    }

    fun addItem() {
        val state = _uiState.value
        if (state.isLoading || state.isAdding || state.isSuccess) return

        val hasValidSelection = state.selectedProfileIndex in state.qualityProfiles.indices &&
            state.selectedFolderIndex in state.rootFolders.indices
        if (!hasValidSelection) {
            _uiState.update {
                it.copy(
                    error = "Add options are unavailable. Reload and try again.",
                    retryAction = AddRetryAction.LOAD_OPTIONS
                )
            }
            return
        }

        val profile = state.qualityProfiles[state.selectedProfileIndex]
        val folder = state.rootFolders[state.selectedFolderIndex]
        _uiState.update {
            it.copy(isAdding = true, error = null, retryAction = null)
        }

        viewModelScope.launch {
            val result = if (mediaType == "movie") {
                val movie = searchResultsCache.movieResults.getOrNull(itemIndex)
                if (movie?.tmdbId == null) {
                    _uiState.update {
                        it.copy(
                            isAdding = false,
                            error = "This result cannot be added because its TMDB ID is missing.",
                            retryAction = null
                        )
                    }
                    return@launch
                }
                radarrRepository.addMovie(movie.title, movie.tmdbId, profile.id, folder.path)
            } else {
                val series = searchResultsCache.seriesResults.getOrNull(itemIndex)
                if (series?.tvdbId == null) {
                    _uiState.update {
                        it.copy(
                            isAdding = false,
                            error = "This result cannot be added because its TVDB ID is missing.",
                            retryAction = null
                        )
                    }
                    return@launch
                }
                sonarrRepository.addSeries(series.title, series.tvdbId, profile.id, folder.path)
            }

            when (result) {
                is WearResource.Success -> {
                    try {
                        settingsRepository.saveAddDefaults(
                            mediaType = mediaType,
                            qualityProfileId = profile.id,
                            qualityProfileName = profile.name,
                            rootFolderPath = folder.path
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: java.io.IOException) {
                        // The server add succeeded; a preference write must not invite another add.
                    }
                    dashboardRepository.invalidateLibraryCache()
                    _uiState.update {
                        it.copy(
                            isAdding = false,
                            isSuccess = true,
                            retryAction = null
                        )
                    }
                    searchResultsCache.clear()
                }
                is WearResource.Error -> {
                    _uiState.update {
                        it.copy(
                            isAdding = false,
                            error = result.message,
                            retryAction = AddRetryAction.ADD_ITEM
                        )
                    }
                }
                is WearResource.Loading -> {}
            }
        }
    }
}

@Composable
fun AddScreen(
    mediaType: String,
    itemIndex: Int,
    onSuccess: () -> Unit,
    onBack: () -> Unit,
    onNavigateHome: () -> Unit,
    viewModel: AddViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val hapticFeedback = LocalHapticFeedback.current

    // Auto-navigate back on success with cancellation safety
    LaunchedEffect(uiState.isSuccess) {
        if (uiState.isSuccess) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(2000)
            ensureActive()
            onSuccess()
        }
    }

    LaunchedEffect(uiState.error) {
        if (uiState.error != null) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    when {
        uiState.isSuccess -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Success",
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colors.primary
                )
                Text(
                    text = "${uiState.title} added",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.title3,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        uiState.isLoading -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.semantics { contentDescription = "Loading" }
                )
                Text(
                    text = "Loading add options...",
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.body2
                )
            }
        }
        uiState.error != null && !uiState.isAdding -> {
            WearListScreen(
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    Text(
                        text = uiState.error ?: "Error",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.body2,
                        color = MaterialTheme.colors.error
                    )
                }
                if (uiState.retryAction != null) {
                    item {
                        Chip(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = viewModel::retry,
                            label = {
                                Text(
                                    if (uiState.retryAction == AddRetryAction.LOAD_OPTIONS) {
                                        "Retry options"
                                    } else {
                                        "Retry add"
                                    }
                                )
                            },
                            colors = ChipDefaults.primaryChipColors()
                        )
                    }
                }
                item {
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onBack,
                        label = { Text("Back to results") },
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null
                            )
                        },
                        colors = ChipDefaults.secondaryChipColors()
                    )
                }
                item {
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onNavigateHome,
                        label = { Text("Home") },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = null
                            )
                        },
                        colors = ChipDefaults.secondaryChipColors()
                    )
                }
            }
        }
        else -> {
            WearListScreen(
                modifier = Modifier.fillMaxSize(),
                anchorType = ScalingLazyListAnchorType.ItemStart
            ) {
                item {
                    ListHeader {
                        Text(
                            text = uiState.title,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Quality Profile
                item {
                    Text(
                        text = "Quality Profile",
                        style = MaterialTheme.typography.caption1
                    )
                }
                uiState.qualityProfiles.forEachIndexed { index, profile ->
                    item {
                        ToggleChip(
                            modifier = Modifier.fillMaxWidth(),
                            checked = uiState.selectedProfileIndex == index,
                            onCheckedChange = { viewModel.selectProfile(index) },
                            enabled = !uiState.isAdding,
                            label = { Text(profile.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            toggleControl = {
                                RadioButton(selected = uiState.selectedProfileIndex == index)
                            }
                        )
                    }
                }

                // Root Folder
                item {
                    Text(
                        text = "Root Folder",
                        style = MaterialTheme.typography.caption1
                    )
                }
                uiState.rootFolders.forEachIndexed { index, folder ->
                    item {
                        ToggleChip(
                            modifier = Modifier.fillMaxWidth(),
                            checked = uiState.selectedFolderIndex == index,
                            onCheckedChange = { viewModel.selectFolder(index) },
                            enabled = !uiState.isAdding,
                            label = {
                                Text(
                                    text = folder.path.friendlyFolderName(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            secondaryLabel = {
                                Text(
                                    text = folder.path,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            toggleControl = {
                                RadioButton(selected = uiState.selectedFolderIndex == index)
                            }
                        )
                    }
                }

                // Add button
                item {
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { viewModel.addItem() },
                        label = {
                            Text(
                                text = if (uiState.isAdding) "Adding..." else "Add ${if (mediaType == "movie") "Movie" else "Series"}",
                                textAlign = TextAlign.Center
                            )
                        },
                        enabled = !uiState.isAdding,
                        icon = {
                            Icon(
                                imageVector = Icons.Default.AddCircle,
                                contentDescription = null
                            )
                        },
                        colors = ChipDefaults.primaryChipColors()
                    )
                }

                item {
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onBack,
                        label = { Text("Back to results") },
                        icon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null
                            )
                        },
                        enabled = !uiState.isAdding,
                        colors = ChipDefaults.secondaryChipColors()
                    )
                }

                item {
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onNavigateHome,
                        label = { Text("Home") },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Home,
                                contentDescription = null
                            )
                        },
                        enabled = !uiState.isAdding,
                        colors = ChipDefaults.secondaryChipColors()
                    )
                }
            }
        }
    }
}

private fun String.friendlyFolderName(): String {
    return trimEnd('/', '\\')
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .ifBlank { this }
}
