package com.example.mediamanager.ui.screens.discovery

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.domain.model.TmdbMovie
import com.example.mediamanager.domain.model.TmdbTVShow
import com.example.mediamanager.ui.components.AddSearchBar
import com.example.mediamanager.ui.components.AddStateMessage
import com.example.mediamanager.ui.components.MediaCard
import com.example.mediamanager.ui.components.PlaceholderView
import com.example.mediamanager.ui.components.QuickAddMovieSheet
import com.example.mediamanager.ui.components.QuickAddPreview
import com.example.mediamanager.ui.components.QuickAddSeriesSheet
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.components.adaptive.AdaptiveInlineContent
import com.example.mediamanager.ui.components.adaptive.AdaptiveSupportingPaneLayout
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.MovieAccent
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.TVShowAccent
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.util.LocalMediaWindowState
import com.example.mediamanager.ui.util.MediaWindowPosture

private const val ROW_LIMIT = 15

/**
 * Discover (iOS `DiscoverView`): always-visible TMDB search with "Top matches", then Movies
 * (Trending, Popular, Top Rated, Now Playing, Upcoming) and TV (Trending, Popular, Top Rated,
 * On The Air, Airing Today) rows. Wide windows show movies and TV in two panes. In-library cards
 * show a green check and open the library detail; others open the Quick Add sheet.
 *
 * @param onMovieClick Called for in-library movies with (tmdbId, radarrMovieId)
 * @param onTVShowClick Called for in-library shows with (tmdbId, sonarrSeriesId)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoveryScreen(
    onMovieClick: (tmdbId: Int, libraryId: Int?) -> Unit = { _, _ -> },
    onTVShowClick: (tmdbId: Int, libraryId: Int?) -> Unit = { _, _ -> },
    onSettingsClick: () -> Unit = {},
    libraryUpdated: Boolean = false,
    onLibraryUpdateHandled: () -> Unit = {},
    viewModel: DiscoverViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val windowState = LocalMediaWindowState.current

    LaunchedEffect(libraryUpdated) {
        if (libraryUpdated) {
            viewModel.refreshLibrary()
            onLibraryUpdateHandled()
        }
    }

    val onMovie: (TmdbMovie) -> Unit = { movie ->
        val libraryId = uiState.movieLibraryId(movie)
        if (libraryId != null) onMovieClick(movie.id, libraryId) else viewModel.openQuickAdd(movie)
    }
    val onShow: (TmdbTVShow) -> Unit = { show ->
        val libraryId = uiState.showLibraryId(show)
        if (libraryId != null) onTVShowClick(show.id, libraryId) else viewModel.openQuickAdd(show)
    }

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = { Text("Discover", style = AppTypography.LargeTitle, color = TextPrimary) },
                actions = {
                    IconButton(onClick = onSettingsClick) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = TextMuted)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            when {
                !uiState.isConfigLoaded -> Unit
                !uiState.isTmdbConfigured -> AdaptiveContent(maxWidth = 1000.dp) { contentModifier ->
                    PlaceholderView(
                        icon = Icons.Default.Settings,
                        title = "TMDB Not Configured",
                        subtitle = "Go to Settings to configure your TMDB API token for Discover content",
                        actionText = "Open Settings",
                        actionIcon = Icons.Default.Settings,
                        onAction = onSettingsClick,
                        modifier = contentModifier
                    )
                }
                else -> {
                    AdaptiveInlineContent(maxWidth = 1000.dp) { searchModifier ->
                        AddSearchBar(
                            query = uiState.searchQuery,
                            placeholder = "Search movies & TV shows",
                            isSearching = uiState.isSearching,
                            onQueryChange = viewModel::onSearchQueryChange,
                            onSubmit = {},
                            onClear = viewModel::clearSearch,
                            showSearchButton = false,
                            modifier = searchModifier.padding(horizontal = Spacing.md, vertical = Spacing.xs)
                        )
                    }
                    PullToRefreshBox(
                        isRefreshing = uiState.isLoading && uiState.hasData,
                        onRefresh = { viewModel.refresh(forceRefresh = true) },
                        modifier = Modifier.fillMaxSize()
                    ) {
                        when {
                            uiState.isSearchActive -> AdaptiveContent(maxWidth = 1000.dp) { contentModifier ->
                                DiscoverPane(contentModifier) {
                                    searchResults(uiState, onMovie, onShow)
                                }
                            }
                            uiState.isLoading && !uiState.hasData -> AdaptiveContent(maxWidth = 1000.dp) { contentModifier ->
                                AddStateMessage(
                                    icon = null,
                                    title = "Loading...",
                                    subtitle = null,
                                    loading = true,
                                    modifier = contentModifier
                                )
                            }
                            uiState.errorMessage != null && !uiState.hasData -> AdaptiveContent(maxWidth = 1000.dp) { contentModifier ->
                                PlaceholderView(
                                    icon = Icons.Default.WifiOff,
                                    title = "Couldn't Load Discover",
                                    subtitle = uiState.errorMessage,
                                    actionText = "Try Again",
                                    actionIcon = Icons.Default.Refresh,
                                    onAction = { viewModel.refresh(forceRefresh = true) },
                                    modifier = contentModifier
                                )
                            }
                            else -> BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                                val useTwoPanes = maxWidth >= 720.dp || windowState.posture != MediaWindowPosture.FLAT
                                if (useTwoPanes) {
                                    AdaptiveSupportingPaneLayout(
                                        modifier = Modifier.fillMaxSize(),
                                        primaryWeight = 0.5f,
                                        supportingWeight = 0.5f,
                                        primaryPane = { paneModifier ->
                                            DiscoverPane(paneModifier) {
                                                paneHeader("Movies", isTv = false)
                                                movieSections(uiState, onMovie)
                                            }
                                        },
                                        supportingPane = { paneModifier ->
                                            DiscoverPane(paneModifier) {
                                                paneHeader("TV Shows", isTv = true)
                                                tvSections(uiState, onShow)
                                            }
                                        }
                                    )
                                } else {
                                    AdaptiveContent(maxWidth = 1000.dp) { contentModifier ->
                                        DiscoverPane(contentModifier) {
                                            interleavedSections(uiState, onMovie, onShow)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    uiState.quickAddMovie?.let { movie ->
        QuickAddMovieSheet(
            tmdbId = movie.id,
            preview = QuickAddPreview(movie.title, movie.year, movie.overview, movie.posterUrl, movie.voteAverage),
            onDismiss = viewModel::dismissQuickAdd,
            onAdded = { libraryId -> viewModel.markMovieAdded(movie.id, libraryId) }
        )
    }
    uiState.quickAddShow?.let { show ->
        QuickAddSeriesSheet(
            tmdbId = show.id,
            tvdbId = show.tvdbId,
            preview = QuickAddPreview(show.name, show.year, show.overview, show.posterUrl, show.voteAverage),
            onDismiss = viewModel::dismissQuickAdd,
            onAdded = { libraryId -> viewModel.markShowAdded(show, libraryId) }
        )
    }
}

@Composable
private fun DiscoverPane(modifier: Modifier, content: LazyListScope.() -> Unit) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(top = Spacing.xs, bottom = Spacing.xl),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        content = content
    )
}

private fun LazyListScope.paneHeader(title: String, isTv: Boolean) {
    item(key = "pane-$title", contentType = "pane_header") {
        Text(
            title,
            style = AppTypography.Title2,
            color = if (isTv) TVShowAccent else MovieAccent,
            modifier = Modifier.padding(horizontal = Spacing.md)
        )
    }
}

private fun LazyListScope.movieSections(state: DiscoverUiState, onMovie: (TmdbMovie) -> Unit) {
    DiscoverMovieSection.entries.forEach { section ->
        movieRow("movie-${section.name}", section.title, section.subtitle, state.movieSections[section].orEmpty(), state, onMovie)
    }
}

private fun LazyListScope.tvSections(state: DiscoverUiState, onShow: (TmdbTVShow) -> Unit) {
    DiscoverTVSection.entries.forEach { section ->
        showRow("tv-${section.name}", section.title, section.subtitle, state.tvSections[section].orEmpty(), state, onShow)
    }
}

/** Compact order matches iOS: movie and TV rows alternate per category. */
private fun LazyListScope.interleavedSections(
    state: DiscoverUiState,
    onMovie: (TmdbMovie) -> Unit,
    onShow: (TmdbTVShow) -> Unit
) {
    DiscoverMovieSection.entries.zip(DiscoverTVSection.entries).forEach { (movieSection, tvSection) ->
        movieRow("movie-${movieSection.name}", movieSection.title, movieSection.subtitle, state.movieSections[movieSection].orEmpty(), state, onMovie)
        showRow("tv-${tvSection.name}", tvSection.title, tvSection.subtitle, state.tvSections[tvSection].orEmpty(), state, onShow)
    }
}

private fun LazyListScope.searchResults(
    state: DiscoverUiState,
    onMovie: (TmdbMovie) -> Unit,
    onShow: (TmdbTVShow) -> Unit
) {
    val noResults = state.searchedMovies.isEmpty() && state.searchedShows.isEmpty()
    when {
        state.isSearching && noResults -> item(key = "searching", contentType = "state_message") {
            AddStateMessage(icon = null, title = "Searching...", subtitle = null, loading = true)
        }
        state.searchError != null -> item(key = "searchError", contentType = "state_message") {
            AddStateMessage(icon = Icons.Default.WifiOff, title = state.searchError, subtitle = null)
        }
        noResults -> item(key = "noResults", contentType = "state_message") {
            AddStateMessage(icon = Icons.Default.Search, title = "No results for “${state.searchQuery.trim()}”", subtitle = null)
        }
        else -> {
            movieRow("search-movies", "Movies", "Top matches", state.searchedMovies, state, onMovie)
            showRow("search-tv", "TV Shows", "Top matches", state.searchedShows, state, onShow)
        }
    }
}

private fun LazyListScope.movieRow(
    key: String,
    title: String,
    subtitle: String,
    movies: List<TmdbMovie>,
    state: DiscoverUiState,
    onMovie: (TmdbMovie) -> Unit
) {
    if (movies.isEmpty()) return
    item(key = key, contentType = "media_row") {
        val visibleMovies = remember(movies) { movies.take(ROW_LIMIT) }
        val inLibraryIds = remember(visibleMovies, state.library) {
            visibleMovies.mapNotNull { movie -> if (state.movieLibraryId(movie) != null) movie.id else null }.toSet()
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            DiscoverSectionHeader(title, subtitle)
            LazyRow(
                contentPadding = PaddingValues(horizontal = Spacing.md),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                items(visibleMovies, key = { "$key-${it.id}" }, contentType = { "media_card" }) { movie ->
                    MediaCard(
                        title = movie.title,
                        posterUrl = movie.posterUrl,
                        isInLibrary = movie.id in inLibraryIds,
                        onClick = { onMovie(movie) }
                    )
                }
            }
        }
    }
}

private fun LazyListScope.showRow(
    key: String,
    title: String,
    subtitle: String,
    shows: List<TmdbTVShow>,
    state: DiscoverUiState,
    onShow: (TmdbTVShow) -> Unit
) {
    if (shows.isEmpty()) return
    item(key = key, contentType = "media_row") {
        val visibleShows = remember(shows) { shows.take(ROW_LIMIT) }
        val inLibraryIds = remember(visibleShows, state.library) {
            visibleShows.mapNotNull { show -> if (state.showLibraryId(show) != null) show.id else null }.toSet()
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            DiscoverSectionHeader(title, subtitle)
            LazyRow(
                contentPadding = PaddingValues(horizontal = Spacing.md),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                items(visibleShows, key = { "$key-${it.id}" }, contentType = { "media_card" }) { show ->
                    MediaCard(
                        title = show.name,
                        posterUrl = show.posterUrl,
                        isInLibrary = show.id in inLibraryIds,
                        onClick = { onShow(show) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoverSectionHeader(title: String, subtitle: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.md)) {
        Text(title, style = AppTypography.Title2.copy(fontWeight = FontWeight.Bold), color = TextPrimary)
        Text(subtitle, style = AppTypography.Caption, color = TextMuted)
    }
}
