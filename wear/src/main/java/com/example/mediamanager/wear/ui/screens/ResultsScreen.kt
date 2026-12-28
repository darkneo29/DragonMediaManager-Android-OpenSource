package com.example.mediamanager.wear.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.wear.compose.material.*
import coil.compose.AsyncImage
import com.example.mediamanager.wear.data.dashboard.WearDashboardMapper
import com.example.mediamanager.wear.data.dashboard.WearDashboardRepository
import com.example.mediamanager.wear.data.dto.WearImageDto
import com.example.mediamanager.wear.data.dto.MovieLookupDto
import com.example.mediamanager.wear.data.dto.SeriesLookupDto
import com.example.mediamanager.wear.data.repository.WearRadarrRepository
import com.example.mediamanager.wear.data.repository.WearSettingsRepository
import com.example.mediamanager.wear.data.repository.WearSonarrRepository
import com.example.mediamanager.wear.util.SearchResultsCache
import com.example.mediamanager.wear.util.WearResource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ResultsUiState(
    val isLoading: Boolean = true,
    val movieResults: List<MovieLookupDto> = emptyList(),
    val seriesResults: List<SeriesLookupDto> = emptyList(),
    val error: String? = null,
    val hasAddDefaults: Boolean = false,
    val defaultSummary: String = "",
    val addingIndex: Int? = null,
    val addSuccessTitle: String? = null,
    val actionError: String? = null
)

@HiltViewModel
class ResultsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val radarrRepository: WearRadarrRepository,
    private val sonarrRepository: WearSonarrRepository,
    private val settingsRepository: WearSettingsRepository,
    private val searchResultsCache: SearchResultsCache,
    private val dashboardRepository: WearDashboardRepository
) : ViewModel() {

    private val mediaType: String = savedStateHandle["mediaType"] ?: "movie"
    private val query: String = savedStateHandle["query"] ?: ""

    private val _uiState = MutableStateFlow(ResultsUiState())
    val uiState: StateFlow<ResultsUiState> = _uiState

    init {
        observeDefaults()
        search()
    }

    private fun observeDefaults() {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                val profile = settings.defaultQualityProfileName(mediaType)
                val folder = settings.defaultRootFolderPath(mediaType).friendlyFolderName()
                _uiState.update {
                    it.copy(
                        hasAddDefaults = settings.hasAddDefaults(mediaType),
                        defaultSummary = listOf(profile, folder)
                            .filter { value -> value.isNotBlank() }
                            .joinToString(" / ")
                    )
                }
            }
        }
    }

    fun search() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    movieResults = emptyList(),
                    seriesResults = emptyList(),
                    error = null,
                    actionError = null,
                    addSuccessTitle = null
                )
            }
            if (mediaType == "movie") {
                when (val result = radarrRepository.lookupMovie(query)) {
                    is WearResource.Success -> {
                        val topResults = result.data.take(MAX_WATCH_RESULTS)
                        searchResultsCache.setMovieResults(topResults)
                        _uiState.update { it.copy(isLoading = false, movieResults = topResults) }
                    }
                    is WearResource.Error -> {
                        _uiState.update { it.copy(isLoading = false, error = result.message) }
                    }
                    is WearResource.Loading -> {}
                }
            } else {
                when (val result = sonarrRepository.lookupSeries(query)) {
                    is WearResource.Success -> {
                        val topResults = result.data.take(MAX_WATCH_RESULTS)
                        searchResultsCache.setSeriesResults(topResults)
                        _uiState.update { it.copy(isLoading = false, seriesResults = topResults) }
                    }
                    is WearResource.Error -> {
                        _uiState.update { it.copy(isLoading = false, error = result.message) }
                    }
                    is WearResource.Loading -> {}
                }
            }
        }
    }

    fun addNow(index: Int) {
        if (_uiState.value.addingIndex != null || _uiState.value.addSuccessTitle != null) return
        _uiState.update { it.copy(addingIndex = index, actionError = null) }

        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            val qualityProfileId = settings.defaultQualityProfileId(mediaType)
            val rootFolderPath = settings.defaultRootFolderPath(mediaType)
            if (qualityProfileId == null || rootFolderPath.isBlank()) {
                _uiState.update {
                    it.copy(
                        addingIndex = null,
                        actionError = "Choose quality and folder once first"
                    )
                }
                return@launch
            }

            val result = if (mediaType == "movie") {
                val movie = _uiState.value.movieResults.getOrNull(index)
                if (movie?.tmdbId == null) {
                    _uiState.update { it.copy(addingIndex = null, actionError = "Missing TMDB ID") }
                    return@launch
                }
                radarrRepository.addMovie(movie.title, movie.tmdbId, qualityProfileId, rootFolderPath)
            } else {
                val series = _uiState.value.seriesResults.getOrNull(index)
                if (series?.tvdbId == null) {
                    _uiState.update { it.copy(addingIndex = null, actionError = "Missing TVDB ID") }
                    return@launch
                }
                sonarrRepository.addSeries(series.title, series.tvdbId, qualityProfileId, rootFolderPath)
            }

            when (result) {
                is WearResource.Success -> {
                    val title = if (mediaType == "movie") {
                        _uiState.value.movieResults.getOrNull(index)?.title
                    } else {
                        _uiState.value.seriesResults.getOrNull(index)?.title
                    }
                    searchResultsCache.clear()
                    dashboardRepository.invalidateLibraryCache()
                    _uiState.update {
                        it.copy(
                            addingIndex = null,
                            addSuccessTitle = title ?: if (mediaType == "movie") "Movie" else "Series",
                            actionError = null
                        )
                    }
                }
                is WearResource.Error -> {
                    _uiState.update {
                        it.copy(addingIndex = null, actionError = result.message)
                    }
                }
                is WearResource.Loading -> Unit
            }
        }
    }

    private companion object {
        const val MAX_WATCH_RESULTS = 3
    }
}

@Composable
fun ResultsScreen(
    mediaType: String,
    query: String,
    onItemSelected: (Int) -> Unit,
    onSearchAgain: () -> Unit,
    onNavigateHome: () -> Unit,
    viewModel: ResultsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val hapticFeedback = LocalHapticFeedback.current

    LaunchedEffect(uiState.addSuccessTitle) {
        if (uiState.addSuccessTitle != null) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(1500)
            ensureActive()
            onNavigateHome()
        }
    }

    LaunchedEffect(uiState.actionError) {
        if (uiState.actionError != null) {
            hapticFeedback.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    when {
        uiState.addSuccessTitle != null -> {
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
                    text = "${uiState.addSuccessTitle} added",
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
                    modifier = Modifier.semantics { contentDescription = "Loading search results" }
                )
                Text(
                    text = "Searching...",
                    style = MaterialTheme.typography.body2
                )
            }
        }
        uiState.error != null -> {
            WearListScreen(
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    Text(
                        text = uiState.error ?: "Error",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.body2
                    )
                }
                item {
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = viewModel::search,
                        label = { Text("Retry search") },
                        colors = ChipDefaults.primaryChipColors()
                    )
                }
                item {
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onSearchAgain,
                        label = { Text("New voice search") },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Mic,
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
        mediaType == "movie" && uiState.movieResults.isEmpty() ||
        mediaType == "tv" && uiState.seriesResults.isEmpty() -> {
            WearListScreen(
                modifier = Modifier.fillMaxSize(),
            ) {
                item {
                    Text(
                        text = "No results found",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.body1
                    )
                }
                item {
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onSearchAgain,
                        label = { Text("Search again") },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = null
                            )
                        },
                        colors = ChipDefaults.primaryChipColors()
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
                anchorType = androidx.wear.compose.foundation.lazy.ScalingLazyListAnchorType.ItemStart
            ) {
                item {
                    ListHeader {
                        Text(
                            text = if (mediaType == "movie") "Movie results" else "TV results",
                            textAlign = TextAlign.Center
                        )
                    }
                }
                item {
                    Text(
                        text = "For \"$query\"",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.caption1,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                uiState.actionError?.let { message ->
                    item {
                        Text(
                            text = message,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.body2,
                            color = MaterialTheme.colors.error
                        )
                    }
                }
                if (mediaType == "movie") {
                    uiState.movieResults.forEachIndexed { index, movie ->
                        item {
                            MediaResultCard(
                                title = movie.title,
                                year = movie.year,
                                imageUrl = movie.images.bestRemoteImageUrl(),
                                inLibrary = WearDashboardMapper.isInLibrary(movie.id),
                                hasDefaults = uiState.hasAddDefaults,
                                defaultSummary = uiState.defaultSummary,
                                isAdding = uiState.addingIndex == index,
                                enabled = uiState.addingIndex == null,
                                onClick = {
                                    if (uiState.hasAddDefaults) viewModel.addNow(index) else onItemSelected(index)
                                }
                            )
                        }
                        if (uiState.hasAddDefaults && !WearDashboardMapper.isInLibrary(movie.id)) {
                            item {
                                CompactChip(
                                    onClick = { onItemSelected(index) },
                                    label = { Text("Customize") },
                                    enabled = uiState.addingIndex == null
                                )
                            }
                        }
                    }
                } else {
                    uiState.seriesResults.forEachIndexed { index, series ->
                        item {
                            MediaResultCard(
                                title = series.title,
                                year = series.year,
                                imageUrl = series.images.bestRemoteImageUrl(),
                                inLibrary = WearDashboardMapper.isInLibrary(series.id),
                                hasDefaults = uiState.hasAddDefaults,
                                defaultSummary = uiState.defaultSummary,
                                isAdding = uiState.addingIndex == index,
                                enabled = uiState.addingIndex == null,
                                onClick = {
                                    if (uiState.hasAddDefaults) viewModel.addNow(index) else onItemSelected(index)
                                }
                            )
                        }
                        if (uiState.hasAddDefaults && !WearDashboardMapper.isInLibrary(series.id)) {
                            item {
                                CompactChip(
                                    onClick = { onItemSelected(index) },
                                    label = { Text("Customize") },
                                    enabled = uiState.addingIndex == null
                                )
                            }
                        }
                    }
                }
                item {
                    Chip(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = onSearchAgain,
                        label = { Text("New voice search") },
                        icon = {
                            Icon(
                                imageVector = Icons.Default.Mic,
                                contentDescription = null
                            )
                        },
                        enabled = uiState.addingIndex == null,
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
    }
}

@Composable
private fun MediaResultCard(
    title: String,
    year: Int?,
    imageUrl: String?,
    inLibrary: Boolean,
    hasDefaults: Boolean,
    defaultSummary: String,
    isAdding: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    TitleCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        enabled = enabled && !inLibrary,
        title = { Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        content = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                imageUrl?.let {
                    AsyncImage(
                        model = it,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(MaterialTheme.shapes.small)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Column {
                    Text(
                        text = year?.toString() ?: "",
                        style = MaterialTheme.typography.body2
                    )
                    Text(
                        text = when {
                            inLibrary -> "In library"
                            isAdding -> "Adding..."
                            hasDefaults -> "Add now · ${defaultSummary.ifBlank { "saved defaults" }}"
                            else -> "Set add options"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.caption1
                    )
                }
            }
        }
    )
}

private fun List<WearImageDto>?.bestRemoteImageUrl(): String? {
    return this
        ?.firstOrNull { it.coverType.equals("poster", ignoreCase = true) && !it.remoteUrl.isNullOrBlank() }
        ?.remoteUrl
        ?: this?.firstOrNull { !it.remoteUrl.isNullOrBlank() }?.remoteUrl
}

private fun String.friendlyFolderName(): String {
    return trimEnd('/', '\\')
        .substringAfterLast('/')
        .substringAfterLast('\\')
}
