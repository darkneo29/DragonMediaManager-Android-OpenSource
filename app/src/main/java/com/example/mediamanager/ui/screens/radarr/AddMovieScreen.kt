package com.example.mediamanager.ui.screens.radarr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.ui.components.AddConfirmationSheet
import com.example.mediamanager.ui.components.AddOptionsDisclosure
import com.example.mediamanager.ui.components.AddOptionsFailureBanner
import com.example.mediamanager.ui.components.AddSearchBar
import com.example.mediamanager.ui.components.AddSearchResultCard
import com.example.mediamanager.ui.components.AddStateMessage
import com.example.mediamanager.ui.components.LocalToastState
import com.example.mediamanager.ui.components.MovieAddOptionsForm
import com.example.mediamanager.ui.components.PresetMenuButton
import com.example.mediamanager.ui.components.QuickAddMovieSheet
import com.example.mediamanager.ui.components.QuickAddPreview
import com.example.mediamanager.ui.components.ToastStyle
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.components.adaptive.AdaptiveSupportingPaneLayout
import com.example.mediamanager.ui.components.moviePresetActions
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.DividerColor
import com.example.mediamanager.ui.theme.Error
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning
import com.example.mediamanager.ui.util.LocalMediaWindowState
import com.example.mediamanager.ui.util.MediaWindowPosture

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMovieScreen(
    onBackClick: () -> Unit,
    onMovieAdded: (movieId: Int) -> Unit,
    tvMode: Boolean = false,
    viewModel: AddMovieViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val options by viewModel.optionsState.collectAsStateWithLifecycle()
    val toast = LocalToastState.current
    var optionsExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.added) {
        uiState.added?.let { added ->
            toast.show("“${added.title}” added to Radarr", ToastStyle.Success)
            viewModel.onAddedHandled()
            onMovieAdded(added.libraryId)
        }
    }
    LaunchedEffect(uiState.openLibraryMovieId) {
        uiState.openLibraryMovieId?.let { id ->
            viewModel.onOpenLibraryHandled()
            toast.show("Already in your library", ToastStyle.Info)
            onMovieAdded(id)
        }
    }
    LaunchedEffect(uiState.addError) {
        uiState.addError?.let {
            toast.show(it, ToastStyle.Error)
            viewModel.clearAddError()
        }
    }

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = { Text(if (tvMode) "TV Add Movie" else "Add Movie", style = AppTypography.Headline) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background)
            )
        }
    ) { paddingValues ->
        val windowState = LocalMediaWindowState.current
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            val useTwoPane = !tvMode && (maxWidth >= 720.dp || windowState.posture != MediaWindowPosture.FLAT)
            if (useTwoPane) {
                AdaptiveSupportingPaneLayout(
                    modifier = Modifier.fillMaxSize(),
                    primaryWeight = 0.58f,
                    supportingWeight = 0.42f,
                    gutter = Spacing.md,
                    primaryPane = { paneModifier ->
                        Column(paneModifier.fillMaxSize()) {
                            AddSearchBar(
                                query = uiState.searchQuery,
                                placeholder = "Search for movie...",
                                isSearching = uiState.isSearching,
                                onQueryChange = viewModel::onSearchQueryChange,
                                onSubmit = viewModel::submitSearch,
                                onClear = viewModel::clearSearch,
                                modifier = Modifier.padding(Spacing.md)
                            )
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, bottom = Spacing.xl),
                                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                            ) {
                                addMovieResultItems(
                                    uiState = uiState,
                                    canAdd = options.canAdd,
                                    viewModel = viewModel,
                                    onMovieAdded = onMovieAdded
                                )
                            }
                        }
                    },
                    supportingPane = { paneModifier ->
                        Column(
                            modifier = paneModifier
                                .verticalScroll(rememberScrollState())
                                .padding(Spacing.md),
                            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Add Options",
                                    style = AppTypography.Headline,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                PresetMenuButton(moviePresetActions(viewModel::applyPreset))
                            }
                            MovieAddOptionsForm(state = options, onChange = viewModel::updateOptions)
                            val optionsError = options.errorMessage
                            if (optionsError != null) {
                                AddOptionsFailureBanner(message = optionsError, onRetry = viewModel::retryOptions)
                            } else if (options.tagsUnavailable) {
                                AddOptionsFailureBanner(
                                    message = "Tags could not be refreshed. Your saved tag defaults will be preserved.",
                                    onRetry = viewModel::retryOptions,
                                    color = Warning
                                )
                            }
                        }
                    }
                )
            } else {
                AdaptiveContent(maxWidth = if (tvMode) 1200.dp else 900.dp) { contentModifier ->
                    Column(contentModifier.fillMaxSize()) {
                        AddSearchBar(
                            query = uiState.searchQuery,
                            placeholder = "Search for movie...",
                            isSearching = uiState.isSearching,
                            onQueryChange = viewModel::onSearchQueryChange,
                            onSubmit = viewModel::submitSearch,
                            onClear = viewModel::clearSearch,
                            modifier = Modifier.padding(Spacing.md)
                        )
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = Spacing.md, end = Spacing.md, bottom = Spacing.xl),
                            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                        ) {
                            item(key = "options", contentType = "options") {
                                AddOptionsDisclosure(
                                    summary = options.options.summary(options.qualityProfiles),
                                    expanded = optionsExpanded,
                                    onToggle = { optionsExpanded = !optionsExpanded },
                                    presets = moviePresetActions(viewModel::applyPreset)
                                ) {
                                    MovieAddOptionsForm(state = options, onChange = viewModel::updateOptions)
                                }
                            }
                            val optionsError = options.errorMessage
                            if (optionsError != null) {
                                item(key = "optionsError", contentType = "banner") {
                                    AddOptionsFailureBanner(message = optionsError, onRetry = viewModel::retryOptions)
                                }
                            } else if (options.tagsUnavailable) {
                                item(key = "tagsWarning", contentType = "banner") {
                                    AddOptionsFailureBanner(
                                        message = "Tags could not be refreshed. Your saved tag defaults will be preserved.",
                                        onRetry = viewModel::retryOptions,
                                        color = Warning
                                    )
                                }
                            }
                            item(key = "divider", contentType = "divider") { HorizontalDivider(color = DividerColor) }
                            addMovieResultItems(
                                uiState = uiState,
                                canAdd = options.canAdd,
                                viewModel = viewModel,
                                onMovieAdded = onMovieAdded
                            )
                        }
                    }
                }
            }
        }
    }

    uiState.pendingConfirmation?.let { movie ->
        AddConfirmationSheet(
            title = movie.title,
            year = movie.year,
            posterUrl = movie.posterUrl,
            destination = "Radarr",
            optionsSummary = options.options.summary(options.qualityProfiles),
            onConfirm = viewModel::confirmAdd,
            onReviewOptions = {
                viewModel.dismissConfirmation()
                optionsExpanded = true
            },
            onDismiss = viewModel::dismissConfirmation
        )
    }

    uiState.quickAddTmdbMovie?.let { movie ->
        QuickAddMovieSheet(
            tmdbId = movie.id,
            preview = QuickAddPreview(
                title = movie.title,
                year = movie.year,
                overview = movie.overview,
                posterUrl = movie.posterUrl,
                voteAverage = movie.voteAverage
            ),
            onDismiss = viewModel::dismissQuickAdd,
            onAdded = { libraryId -> viewModel.onQuickAdded(libraryId, movie.title) }
        )
    }
}

private fun LazyListScope.addMovieResultItems(
    uiState: AddMovieUiState,
    canAdd: Boolean,
    viewModel: AddMovieViewModel,
    onMovieAdded: (movieId: Int) -> Unit
) {
    val hasResults = uiState.searchResults.isNotEmpty() || uiState.tmdbResults.isNotEmpty()
    when {
        uiState.isLoadingPreSelected || (uiState.isSearching && !hasResults) -> item(key = "state", contentType = "state") {
            AddStateMessage(icon = null, title = "Searching...", subtitle = null, loading = true)
        }
        uiState.searchError != null && !hasResults -> item(key = "state", contentType = "state") {
            AddStateMessage(icon = Icons.Default.Warning, title = uiState.searchError.orEmpty(), subtitle = null, iconTint = Error)
        }
        !hasResults && uiState.searchQuery.isNotBlank() -> item(key = "state", contentType = "state") {
            AddStateMessage(icon = Icons.Default.Movie, title = "No results found", subtitle = "Try a different search term")
        }
        !hasResults -> item(key = "state", contentType = "state") {
            AddStateMessage(icon = Icons.Default.Search, title = "Search for movies", subtitle = "Find movies to add to your library")
        }
        else -> {
            uiState.searchError?.let { error ->
                item(key = "inlineError", contentType = "banner") {
                    AddOptionsFailureBanner(message = error, onRetry = viewModel::submitSearch)
                }
            }
            items(
                items = uiState.searchResults,
                key = { "radarr-${it.tmdbId}" },
                contentType = { "radarr_result" }
            ) { movie ->
                AddSearchResultCard(
                    title = movie.title,
                    posterUrl = movie.posterUrl,
                    metaParts = listOfNotNull(
                        movie.year.takeIf { it > 0 }?.toString(),
                        movie.runtime.takeIf { it > 0 }?.let { "$it min" }
                    ),
                    overview = movie.overview,
                    isInLibrary = movie.id > 0,
                    isAdding = uiState.addingTmdbId == movie.tmdbId,
                    isAddEnabled = uiState.addingTmdbId == null && canAdd,
                    onAdd = { viewModel.requestAdd(movie) },
                    onOpenLibraryItem = { onMovieAdded(movie.id) },
                    fetchTrailerUrl = if (uiState.isTmdbConfigured) {
                        { viewModel.trailerUrl(movie.tmdbId) }
                    } else null
                )
            }
            if (uiState.tmdbResults.isNotEmpty()) {
                item(key = "moreResults", contentType = "section_header") {
                    Text(
                        "More Results",
                        style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold),
                        color = TextSecondary,
                        modifier = Modifier.fillMaxWidth().padding(top = Spacing.xs)
                    )
                }
                items(
                    items = uiState.tmdbResults,
                    key = { "tmdb-${it.id}" },
                    contentType = { "tmdb_result" }
                ) { movie ->
                    AddSearchResultCard(
                        title = movie.title,
                        posterUrl = movie.posterUrl,
                        metaParts = listOfNotNull(movie.year?.toString()),
                        rating = movie.voteAverage,
                        overview = movie.overview,
                        isInLibrary = false,
                        isAdding = false,
                        isAddEnabled = true,
                        onAdd = { viewModel.openQuickAdd(movie) },
                        fetchTrailerUrl = { viewModel.trailerUrl(movie.id) }
                    )
                }
            }
        }
    }
}
