package com.example.mediamanager.ui.screens.sonarr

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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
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
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.ui.components.AddConfirmationSheet
import com.example.mediamanager.ui.components.AddOptionsDisclosure
import com.example.mediamanager.ui.components.AddOptionsFailureBanner
import com.example.mediamanager.ui.components.AddSearchBar
import com.example.mediamanager.ui.components.AddSearchResultCard
import com.example.mediamanager.ui.components.AddStateMessage
import com.example.mediamanager.ui.components.LocalToastState
import com.example.mediamanager.ui.components.PresetMenuButton
import com.example.mediamanager.ui.components.QuickAddPreview
import com.example.mediamanager.ui.components.QuickAddSeriesSheet
import com.example.mediamanager.ui.components.SeriesAddOptionsForm
import com.example.mediamanager.ui.components.ToastStyle
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.components.adaptive.AdaptiveSupportingPaneLayout
import com.example.mediamanager.ui.components.seriesPresetActions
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
fun AddSeriesScreen(
    onBackClick: () -> Unit,
    onSeriesAdded: (seriesId: Int) -> Unit,
    tvMode: Boolean = false,
    viewModel: AddSeriesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val options by viewModel.optionsState.collectAsStateWithLifecycle()
    val toast = LocalToastState.current
    var optionsExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(uiState.added) {
        uiState.added?.let { added ->
            toast.show("“${added.title}” added to Sonarr", ToastStyle.Success)
            viewModel.onAddedHandled()
            onSeriesAdded(added.libraryId)
        }
    }
    LaunchedEffect(uiState.openLibrarySeriesId) {
        uiState.openLibrarySeriesId?.let { id ->
            viewModel.onOpenLibraryHandled()
            toast.show("Already in your library", ToastStyle.Info)
            onSeriesAdded(id)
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
                title = { Text(if (tvMode) "TV Add TV Show" else "Add TV Show", style = AppTypography.Headline) },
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
                                placeholder = "Search for TV show...",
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
                                addSeriesResultItems(
                                    uiState = uiState,
                                    canAdd = options.canAdd,
                                    viewModel = viewModel,
                                    onSeriesAdded = onSeriesAdded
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
                                PresetMenuButton(
                                    seriesPresetActions(viewModel::applyPreset, viewModel::applyFutureEpisodesPreset)
                                )
                            }
                            SeriesAddOptionsForm(state = options, onChange = viewModel::updateOptions)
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
                            placeholder = "Search for TV show...",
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
                                    presets = seriesPresetActions(viewModel::applyPreset, viewModel::applyFutureEpisodesPreset)
                                ) {
                                    SeriesAddOptionsForm(state = options, onChange = viewModel::updateOptions)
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
                            addSeriesResultItems(
                                uiState = uiState,
                                canAdd = options.canAdd,
                                viewModel = viewModel,
                                onSeriesAdded = onSeriesAdded
                            )
                        }
                    }
                }
            }
        }
    }

    uiState.pendingConfirmation?.let { series ->
        AddConfirmationSheet(
            title = series.title,
            year = series.year,
            posterUrl = series.posterUrl,
            destination = "Sonarr",
            optionsSummary = options.options.summary(options.qualityProfiles),
            onConfirm = viewModel::confirmAdd,
            onReviewOptions = {
                viewModel.dismissConfirmation()
                optionsExpanded = true
            },
            onDismiss = viewModel::dismissConfirmation
        )
    }

    uiState.quickAddTmdbShow?.let { show ->
        QuickAddSeriesSheet(
            tmdbId = show.id,
            tvdbId = show.tvdbId,
            preview = QuickAddPreview(
                title = show.name,
                year = show.year,
                overview = show.overview,
                posterUrl = show.posterUrl,
                voteAverage = show.voteAverage
            ),
            onDismiss = viewModel::dismissQuickAdd,
            onAdded = { libraryId -> viewModel.onQuickAdded(libraryId, show.name) }
        )
    }
}

private fun LazyListScope.addSeriesResultItems(
    uiState: AddSeriesUiState,
    canAdd: Boolean,
    viewModel: AddSeriesViewModel,
    onSeriesAdded: (seriesId: Int) -> Unit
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
            AddStateMessage(icon = Icons.Default.Tv, title = "No results found", subtitle = "Try a different search term")
        }
        !hasResults -> item(key = "state", contentType = "state") {
            AddStateMessage(icon = Icons.Default.Search, title = "Search for TV shows", subtitle = "Find shows to add to your library")
        }
        else -> {
            uiState.searchError?.let { error ->
                item(key = "inlineError", contentType = "banner") {
                    AddOptionsFailureBanner(message = error, onRetry = viewModel::submitSearch)
                }
            }
            items(
                items = uiState.searchResults,
                key = { "sonarr-${it.tvdbId}" },
                contentType = { "sonarr_result" }
            ) { series ->
                AddSearchResultCard(
                    title = series.title,
                    posterUrl = series.posterUrl,
                    metaParts = series.searchMetaParts(),
                    overview = series.overview,
                    isInLibrary = series.id > 0,
                    isAdding = uiState.addingTvdbId == series.tvdbId,
                    isAddEnabled = uiState.addingTvdbId == null && canAdd,
                    onAdd = { viewModel.requestAdd(series) },
                    onOpenLibraryItem = { onSeriesAdded(series.id) },
                    fetchTrailerUrl = if (uiState.isTmdbConfigured && series.tvdbId > 0) {
                        { viewModel.trailerUrlByTvdb(series.tvdbId) }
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
                ) { show ->
                    AddSearchResultCard(
                        title = show.name,
                        posterUrl = show.posterUrl,
                        metaParts = listOfNotNull(show.year?.toString()),
                        rating = show.voteAverage,
                        overview = show.overview,
                        isInLibrary = false,
                        isAdding = false,
                        isAddEnabled = true,
                        onAdd = { viewModel.openQuickAdd(show) },
                        fetchTrailerUrl = { viewModel.trailerUrlByTmdb(show.id) }
                    )
                }
            }
        }
    }
}

private fun Series.searchMetaParts(): List<String> {
    val seasonCount = seasons.count { it.seasonNumber > 0 }
    return listOfNotNull(
        year.takeIf { it > 0 }?.toString(),
        seasonCount.takeIf { it > 0 }?.let { "$it Season${if (it != 1) "s" else ""}" },
        network.takeIf { it.isNotBlank() }
    )
}
