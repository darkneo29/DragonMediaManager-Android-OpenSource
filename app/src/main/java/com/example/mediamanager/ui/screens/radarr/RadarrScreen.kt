package com.example.mediamanager.ui.screens.radarr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.mediamanager.data.local.datastore.LibraryLayout
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.ui.components.BookshelfMovieCard
import com.example.mediamanager.ui.components.LibraryFilterBar
import com.example.mediamanager.ui.components.LibrarySummaryBar
import com.example.mediamanager.ui.components.LocalToastState
import com.example.mediamanager.ui.components.MediaStatus
import com.example.mediamanager.ui.components.NotConfiguredPlaceholder
import com.example.mediamanager.ui.components.PlaceholderView
import com.example.mediamanager.ui.components.PosterTile
import com.example.mediamanager.ui.components.ToastStyle
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.components.adaptive.AdaptiveInlineContent
import com.example.mediamanager.ui.components.adaptive.ListDetailLayout
import com.example.mediamanager.ui.screens.library.BulkDeleteDialog
import com.example.mediamanager.ui.screens.library.LibraryBulkActionBar
import com.example.mediamanager.ui.screens.library.LibraryViewOptionsMenu
import com.example.mediamanager.ui.screens.library.LibraryWarning
import com.example.mediamanager.ui.screens.library.SavedTitle
import com.example.mediamanager.ui.screens.library.SavedTitleDialog
import com.example.mediamanager.ui.screens.library.savedTitle
import androidx.compose.runtime.remember
import com.example.mediamanager.ui.screens.library.SelectionToggleButton
import com.example.mediamanager.ui.screens.library.effectiveLibraryLayout
import com.example.mediamanager.ui.theme.AdaptiveDimensions
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Surface
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.util.ContentType
import com.example.mediamanager.ui.util.LocalWindowSizeClass
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/** Interval between Radarr queue polls while the library is visible. */
internal const val LIBRARY_QUEUE_POLL_MS = 15_000L

private val MOVIE_FILTER_LABELS = MovieLibraryFilter.entries.map { it.label }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadarrScreen(
    onMovieClick: (Int) -> Unit,
    onAddMovieClick: () -> Unit,
    onSettingsClick: () -> Unit = {},
    onCollectionsClick: () -> Unit = {},
    libraryUpdated: Boolean = false,
    onLibraryUpdateHandled: () -> Unit = {},
    viewModel: RadarrViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val toast = LocalToastState.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(libraryUpdated) {
        if (libraryUpdated) {
            viewModel.refresh()
            onLibraryUpdateHandled()
        }
    }

    // Live download progress, polled every 15s while visible.
    LaunchedEffect(uiState.isConfigured, uiState.isOffline, lifecycleOwner) {
        if (!uiState.isConfigured || uiState.isOffline) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                viewModel.refreshDownloadProgress()
                delay(LIBRARY_QUEUE_POLL_MS)
            }
        }
    }

    LaunchedEffect(uiState.actionMessage) {
        uiState.actionMessage?.let {
            toast.show(it, ToastStyle.Success)
            viewModel.clearActionMessage()
        }
    }

    val windowSizeClass = LocalWindowSizeClass.current
    val isCompact = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Compact
    val useListDetailLayout = AdaptiveDimensions.useListDetailLayout(windowSizeClass)
    val horizontalPadding = AdaptiveDimensions.contentHorizontalPadding(windowSizeClass)
    val layout = effectiveLibraryLayout(uiState.layout)
    var selectedMovieId by rememberSaveable { mutableStateOf<Int?>(null) }
    var savedTitle by remember(uiState.isOffline) { mutableStateOf<SavedTitle?>(null) }
    savedTitle?.let { SavedTitleDialog(it) { savedTitle = null } }
    var showBulkDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(
        useListDetailLayout,
        uiState.isOffline,
        uiState.isLoading,
        uiState.isFiltering,
        uiState.movies,
        uiState.filteredMovies,
        selectedMovieId
    ) {
        if (uiState.isOffline || uiState.movies.isEmpty() && !uiState.isLoading) {
            selectedMovieId = null
            showBulkDelete = false
        } else if (!useListDetailLayout) {
            selectedMovieId?.let { movieId ->
                selectedMovieId = null
                onMovieClick(movieId)
            }
        } else if (
            selectedMovieId != null &&
            !uiState.isLoading &&
            !uiState.isFiltering &&
            uiState.movies.isNotEmpty() &&
            uiState.filteredMovies.none { it.id == selectedMovieId }
        ) {
            selectedMovieId = null
        }
    }

    val onItemTap: (Movie) -> Unit = { movie ->
        when {
            uiState.isOffline -> savedTitle = movie.savedTitle()
            uiState.selectionMode -> viewModel.toggleSelected(movie.id)
            useListDetailLayout -> selectedMovieId = movie.id
            else -> onMovieClick(movie.id)
        }
    }

    val showBulkBar = uiState.selectionMode && uiState.selectedIds.isNotEmpty()
    val showFab = uiState.isConfigured && !uiState.isOffline && !uiState.selectionMode

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = { Text(text = "Movies", style = AppTypography.Title1, color = TextPrimary) },
                actions = {
                    if (uiState.isConfigured) {
                        LibraryViewOptionsMenu(
                            sortOptions = MovieLibrarySort.entries,
                            selectedSort = uiState.sort,
                            sortLabel = { it.label },
                            onSortSelected = viewModel::setSort,
                            layout = uiState.layout,
                            onLayoutSelected = viewModel::setLayout,
                            onRefresh = viewModel::refresh,
                            isRefreshing = uiState.isLoading
                        )
                        if (!uiState.isOffline && uiState.movies.isNotEmpty()) {
                            SelectionToggleButton(uiState.selectionMode, viewModel::toggleSelectionMode)
                        }
                        IconButton(onClick = onCollectionsClick) {
                            Icon(Icons.Default.CollectionsBookmark, contentDescription = "Radarr Collections", tint = Secondary)
                        }
                    }
                    IconButton(onClick = onSettingsClick) {
                        Icon(imageVector = Icons.Outlined.Settings, contentDescription = "Settings", tint = TextMuted)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background)
            )
        },
        bottomBar = {
            if (!useListDetailLayout && showBulkBar) {
                LibraryBulkActionBar(
                    selectedCount = uiState.selectedIds.size,
                    qualityProfiles = uiState.qualityProfiles,
                    isWorking = uiState.isBulkUpdating,
                    onMonitor = { viewModel.bulkSetMonitored(true) },
                    onUnmonitor = { viewModel.bulkSetMonitored(false) },
                    onSearch = viewModel::bulkSearch,
                    onQualityProfile = viewModel::bulkSetQualityProfile,
                    onDelete = { showBulkDelete = true }
                )
            }
        },
        floatingActionButton = {
            if (!useListDetailLayout && showFab) {
                FloatingActionButton(onClick = onAddMovieClick, containerColor = Primary, contentColor = TextPrimary) {
                    Icon(Icons.Default.Add, contentDescription = "Add Movie")
                }
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            when {
                !uiState.isConfigured -> AdaptiveContent { contentModifier ->
                    NotConfiguredPlaceholder(serviceName = "Radarr", modifier = contentModifier, onConfigureClick = onSettingsClick)
                }
                (uiState.isLoading || uiState.isFiltering) && uiState.movies.isEmpty() -> AdaptiveContent { contentModifier ->
                    Box(contentModifier, contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Primary)
                    }
                }
                uiState.error != null && uiState.movies.isEmpty() -> AdaptiveContent { contentModifier ->
                    PlaceholderView(
                        icon = Icons.Default.Movie,
                        title = "Couldn't Load Movies",
                        subtitle = uiState.error,
                        actionText = "Try Again",
                        onAction = viewModel::refresh,
                        modifier = contentModifier
                    )
                }
                useListDetailLayout -> ListDetailLayout(
                    contentType = ContentType.DUAL_PANE,
                    listContent = {
                        Box(modifier = Modifier.fillMaxSize()) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                MovieLibraryHeader(
                                    uiState = uiState,
                                    horizontalPadding = Spacing.sm,
                                    onSearchQueryChange = viewModel::onSearchQueryChange,
                                    onRetry = viewModel::refresh,
                                    onFilterSelected = viewModel::setFilter
                                )
                                when {
                                    uiState.isFiltering && uiState.filteredMovies.isEmpty() -> Box(
                                        modifier = Modifier.weight(1f).fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(color = Primary)
                                    }
                                    uiState.filteredMovies.isEmpty() -> PlaceholderView(
                                        icon = if (uiState.movies.isEmpty()) Icons.Default.Movie else Icons.Default.Search,
                                        title = if (uiState.movies.isEmpty()) "No movies in library" else "No movies found",
                                        subtitle = if (uiState.movies.isEmpty()) "Tap + to search for movies" else "Try a different search term or filter",
                                        modifier = Modifier.weight(1f).fillMaxWidth()
                                    )
                                    else -> PullToRefreshBox(
                                        isRefreshing = uiState.isLoading,
                                        onRefresh = viewModel::refresh,
                                        modifier = Modifier.weight(1f).fillMaxWidth()
                                    ) {
                                        MovieLibraryContent(
                                            uiState = uiState,
                                            layout = layout,
                                            minTileWidth = 100.dp,
                                            horizontalPadding = Spacing.sm,
                                            highlightedId = selectedMovieId,
                                            onTap = onItemTap,
                                            onLongPress = { viewModel.startSelection(it.id) }
                                        )
                                    }
                                }
                                if (showBulkBar) {
                                    LibraryBulkActionBar(
                                        selectedCount = uiState.selectedIds.size,
                                        qualityProfiles = uiState.qualityProfiles,
                                        isWorking = uiState.isBulkUpdating,
                                        onMonitor = { viewModel.bulkSetMonitored(true) },
                                        onUnmonitor = { viewModel.bulkSetMonitored(false) },
                                        onSearch = viewModel::bulkSearch,
                                        onQualityProfile = viewModel::bulkSetQualityProfile,
                                        onDelete = { showBulkDelete = true }
                                    )
                                }
                            }
                            if (showFab) {
                                FloatingActionButton(
                                    onClick = onAddMovieClick,
                                    containerColor = Primary,
                                    contentColor = TextPrimary,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(Spacing.md)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Add Movie")
                                }
                            }
                        }
                    },
                    detailContent = {
                        selectedMovieId?.let { movieId ->
                            key(movieId) {
                                MovieDetailScreen(
                                    movieId = movieId,
                                    onBackClick = { selectedMovieId = null },
                                    onDeleted = {
                                        selectedMovieId = null
                                        viewModel.refresh()
                                    },
                                    forceVerticalLayout = true
                                )
                            }
                        }
                    },
                    hasSelection = selectedMovieId != null,
                    modifier = Modifier.fillMaxSize(),
                    listPaneWeight = 0.38f,
                    detailPaneWeight = 0.62f
                )
                else -> Column(modifier = Modifier.fillMaxSize()) {
                    AdaptiveInlineContent(maxWidth = 1000.dp) { headerModifier ->
                        MovieLibraryHeader(
                            uiState = uiState,
                            horizontalPadding = horizontalPadding,
                            onSearchQueryChange = viewModel::onSearchQueryChange,
                            onRetry = viewModel::refresh,
                            onFilterSelected = viewModel::setFilter,
                            modifier = headerModifier
                        )
                    }
                    when {
                        uiState.isFiltering && uiState.filteredMovies.isEmpty() -> AdaptiveContent(
                            modifier = Modifier.weight(1f)
                        ) { contentModifier ->
                            Box(contentModifier, contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Primary)
                            }
                        }
                        uiState.filteredMovies.isEmpty() -> AdaptiveContent(
                            modifier = Modifier.weight(1f)
                        ) { contentModifier ->
                            PlaceholderView(
                                icon = if (uiState.movies.isEmpty()) Icons.Default.Movie else Icons.Default.Search,
                                title = if (uiState.movies.isEmpty()) "No movies in library" else "No movies found",
                                subtitle = if (uiState.movies.isEmpty()) "Tap + to search for movies" else "Try a different search term or filter",
                                modifier = contentModifier
                            )
                        }
                        else -> PullToRefreshBox(
                            isRefreshing = uiState.isLoading,
                            onRefresh = viewModel::refresh,
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            MovieLibraryContent(
                                uiState = uiState,
                                layout = layout,
                                minTileWidth = if (isCompact) 100.dp else 130.dp,
                                horizontalPadding = horizontalPadding,
                                highlightedId = null,
                                onTap = onItemTap,
                                onLongPress = { viewModel.startSelection(it.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBulkDelete) {
        BulkDeleteDialog(
            noun = "movies",
            serviceName = "Radarr",
            count = uiState.selectedIds.size,
            onDismiss = { showBulkDelete = false },
            onConfirm = { deleteFiles ->
                showBulkDelete = false
                viewModel.bulkDelete(deleteFiles)
            }
        )
    }
}

@Composable
private fun MovieLibraryHeader(
    uiState: RadarrUiState,
    horizontalPadding: Dp,
    onSearchQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    onFilterSelected: (MovieLibraryFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = Spacing.sm),
            placeholder = { Text(text = "Search movies...", style = AppTypography.Body, color = TextMuted) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted) },
            singleLine = true,
            textStyle = AppTypography.Body.copy(color = TextPrimary),
            shape = RoundedCornerShape(Radius.md),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Surface,
                unfocusedContainerColor = Surface,
                focusedBorderColor = Primary,
                unfocusedBorderColor = CardBackground,
                cursorColor = Secondary
            )
        )
        LibrarySummaryBar(
            totalCount = uiState.movies.size,
            visibleCount = uiState.filteredMovies.size,
            missingCount = uiState.moviesWithMissingSubtitles.size,
            label = "movies",
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = Spacing.xs)
        )
        LibraryFilterBar(
            options = MOVIE_FILTER_LABELS,
            selectedIndex = uiState.filter.ordinal,
            onSelected = { onFilterSelected(MovieLibraryFilter.entries[it]) },
            modifier = Modifier.fillMaxWidth()
        )
        if (uiState.error != null && uiState.movies.isNotEmpty()) {
            LibraryWarning(uiState.error, uiState.isLoading, onRetry)
        }
    }
}

@Composable
private fun MovieLibraryContent(
    uiState: RadarrUiState,
    layout: LibraryLayout,
    minTileWidth: Dp,
    horizontalPadding: Dp,
    highlightedId: Int?,
    onTap: (Movie) -> Unit,
    onLongPress: (Movie) -> Unit
) {
    val movies = uiState.filteredMovies
    if (layout == LibraryLayout.GRID) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minTileWidth),
            contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            items(items = movies, key = { it.id }, contentType = { "movie" }) { movie ->
                PosterTile(
                    title = movie.title,
                    subtitle = if (movie.year > 0) movie.year.toString() else "TBA",
                    posterUrl = movie.posterUrl,
                    status = movie.posterStatus(uiState.downloadProgress[movie.id]),
                    selected = highlightedId == movie.id,
                    selectionMode = uiState.selectionMode,
                    isChecked = movie.id in uiState.selectedIds,
                    onLongClick = { onLongPress(movie) },
                    onClick = { onTap(movie) }
                )
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            items(items = movies, key = { it.id }, contentType = { "movie" }) { movie ->
                BookshelfMovieCard(
                    title = movie.title,
                    year = movie.year,
                    runtime = movie.runtime.takeIf { it > 0 },
                    overview = movie.overview.takeIf { it.isNotBlank() },
                    posterUrl = movie.posterUrl,
                    status = movieMediaStatus(movie, uiState.downloadProgress[movie.id]),
                    onClick = { onTap(movie) },
                    onLongClick = { onLongPress(movie) },
                    isChecked = if (uiState.selectionMode) movie.id in uiState.selectedIds else null
                )
            }
        }
    }
}

private fun movieMediaStatus(movie: Movie, downloadPercent: Float?): MediaStatus = when {
    downloadPercent != null -> MediaStatus.DOWNLOADING
    !movie.monitored -> MediaStatus.UNMONITORED
    movie.hasFile -> MediaStatus.AVAILABLE
    else -> MediaStatus.MISSING
}
