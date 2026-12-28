package com.example.mediamanager.ui.screens.sonarr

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
import androidx.compose.material.icons.filled.Tv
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
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.ui.components.BookshelfTVShowCard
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

import com.example.mediamanager.ui.screens.radarr.LIBRARY_QUEUE_POLL_MS

private val SERIES_FILTER_LABELS = SeriesLibraryFilter.entries.map { it.label }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SonarrScreen(
    onSeriesClick: (Int) -> Unit,
    onAddSeriesClick: () -> Unit,
    onSettingsClick: () -> Unit = {},
    libraryUpdated: Boolean = false,
    onLibraryUpdateHandled: () -> Unit = {},
    viewModel: SonarrViewModel = hiltViewModel()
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
    var selectedSeriesId by rememberSaveable { mutableStateOf<Int?>(null) }
    var savedTitle by remember(uiState.isOffline) { mutableStateOf<SavedTitle?>(null) }
    savedTitle?.let { SavedTitleDialog(it) { savedTitle = null } }
    var showBulkDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(
        useListDetailLayout,
        uiState.isOffline,
        uiState.isLoading,
        uiState.isFiltering,
        uiState.series,
        uiState.filteredSeries,
        selectedSeriesId
    ) {
        if (uiState.isOffline || uiState.series.isEmpty() && !uiState.isLoading) {
            selectedSeriesId = null
            showBulkDelete = false
        } else if (!useListDetailLayout) {
            selectedSeriesId?.let { seriesItemId ->
                selectedSeriesId = null
                onSeriesClick(seriesItemId)
            }
        } else if (
            selectedSeriesId != null &&
            !uiState.isLoading &&
            !uiState.isFiltering &&
            uiState.series.isNotEmpty() &&
            uiState.filteredSeries.none { it.id == selectedSeriesId }
        ) {
            selectedSeriesId = null
        }
    }

    val onItemTap: (Series) -> Unit = { item ->
        when {
            uiState.isOffline -> savedTitle = item.savedTitle()
            uiState.selectionMode -> viewModel.toggleSelected(item.id)
            useListDetailLayout -> selectedSeriesId = item.id
            else -> onSeriesClick(item.id)
        }
    }

    val showBulkBar = uiState.selectionMode && uiState.selectedIds.isNotEmpty()
    val showFab = uiState.isConfigured && !uiState.isOffline && !uiState.selectionMode

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = { Text(text = "TV Shows", style = AppTypography.Title1, color = TextPrimary) },
                actions = {
                    if (uiState.isConfigured) {
                        LibraryViewOptionsMenu(
                            sortOptions = SeriesLibrarySort.entries,
                            selectedSort = uiState.sort,
                            sortLabel = { it.label },
                            onSortSelected = viewModel::setSort,
                            layout = uiState.layout,
                            onLayoutSelected = viewModel::setLayout,
                            onRefresh = viewModel::refresh,
                            isRefreshing = uiState.isLoading
                        )
                        if (!uiState.isOffline && uiState.series.isNotEmpty()) {
                            SelectionToggleButton(uiState.selectionMode, viewModel::toggleSelectionMode)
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
                FloatingActionButton(onClick = onAddSeriesClick, containerColor = Primary, contentColor = TextPrimary) {
                    Icon(Icons.Default.Add, contentDescription = "Add Series")
                }
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            when {
                !uiState.isConfigured -> AdaptiveContent { contentModifier ->
                    NotConfiguredPlaceholder(serviceName = "Sonarr", modifier = contentModifier, onConfigureClick = onSettingsClick)
                }
                (uiState.isLoading || uiState.isFiltering) && uiState.series.isEmpty() -> AdaptiveContent { contentModifier ->
                    Box(contentModifier, contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Primary)
                    }
                }
                uiState.error != null && uiState.series.isEmpty() -> AdaptiveContent { contentModifier ->
                    PlaceholderView(
                        icon = Icons.Default.Tv,
                        title = "Couldn't Load TV Shows",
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
                                SeriesLibraryHeader(
                                    uiState = uiState,
                                    horizontalPadding = Spacing.sm,
                                    onSearchQueryChange = viewModel::onSearchQueryChange,
                                    onRetry = viewModel::refresh,
                                    onFilterSelected = viewModel::setFilter
                                )
                                when {
                                    uiState.isFiltering && uiState.filteredSeries.isEmpty() -> Box(
                                        modifier = Modifier.weight(1f).fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        CircularProgressIndicator(color = Primary)
                                    }
                                    uiState.filteredSeries.isEmpty() -> PlaceholderView(
                                        icon = if (uiState.series.isEmpty()) Icons.Default.Tv else Icons.Default.Search,
                                        title = if (uiState.series.isEmpty()) "No TV shows in library" else "No TV shows found",
                                        subtitle = if (uiState.series.isEmpty()) "Tap + to search for TV shows" else "Try a different search term or filter",
                                        modifier = Modifier.weight(1f).fillMaxWidth()
                                    )
                                    else -> PullToRefreshBox(
                                        isRefreshing = uiState.isLoading,
                                        onRefresh = viewModel::refresh,
                                        modifier = Modifier.weight(1f).fillMaxWidth()
                                    ) {
                                        SeriesLibraryContent(
                                            uiState = uiState,
                                            layout = layout,
                                            minTileWidth = 100.dp,
                                            horizontalPadding = Spacing.sm,
                                            highlightedId = selectedSeriesId,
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
                                    onClick = onAddSeriesClick,
                                    containerColor = Primary,
                                    contentColor = TextPrimary,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(Spacing.md)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Add Series")
                                }
                            }
                        }
                    },
                    detailContent = {
                        selectedSeriesId?.let { seriesItemId ->
                            key(seriesItemId) {
                                SeriesDetailScreen(
                                    seriesId = seriesItemId,
                                    onBackClick = { selectedSeriesId = null },
                                    onDeleted = {
                                        selectedSeriesId = null
                                        viewModel.refresh()
                                    },
                                    forceVerticalLayout = true
                                )
                            }
                        }
                    },
                    hasSelection = selectedSeriesId != null,
                    modifier = Modifier.fillMaxSize(),
                    listPaneWeight = 0.38f,
                    detailPaneWeight = 0.62f
                )
                else -> Column(modifier = Modifier.fillMaxSize()) {
                    AdaptiveInlineContent(maxWidth = 1000.dp) { headerModifier ->
                        SeriesLibraryHeader(
                            uiState = uiState,
                            horizontalPadding = horizontalPadding,
                            onSearchQueryChange = viewModel::onSearchQueryChange,
                            onRetry = viewModel::refresh,
                            onFilterSelected = viewModel::setFilter,
                            modifier = headerModifier
                        )
                    }
                    when {
                        uiState.isFiltering && uiState.filteredSeries.isEmpty() -> AdaptiveContent(
                            modifier = Modifier.weight(1f)
                        ) { contentModifier ->
                            Box(contentModifier, contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = Primary)
                            }
                        }
                        uiState.filteredSeries.isEmpty() -> AdaptiveContent(
                            modifier = Modifier.weight(1f)
                        ) { contentModifier ->
                            PlaceholderView(
                                icon = if (uiState.series.isEmpty()) Icons.Default.Tv else Icons.Default.Search,
                                title = if (uiState.series.isEmpty()) "No TV shows in library" else "No TV shows found",
                                subtitle = if (uiState.series.isEmpty()) "Tap + to search for TV shows" else "Try a different search term or filter",
                                modifier = contentModifier
                            )
                        }
                        else -> PullToRefreshBox(
                            isRefreshing = uiState.isLoading,
                            onRefresh = viewModel::refresh,
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            SeriesLibraryContent(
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
            noun = "shows",
            serviceName = "Sonarr",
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
private fun SeriesLibraryHeader(
    uiState: SonarrUiState,
    horizontalPadding: Dp,
    onSearchQueryChange: (String) -> Unit,
    onRetry: () -> Unit,
    onFilterSelected: (SeriesLibraryFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = Spacing.sm),
            placeholder = { Text(text = "Search TV shows...", style = AppTypography.Body, color = TextMuted) },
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
            totalCount = uiState.series.size,
            visibleCount = uiState.filteredSeries.size,
            missingCount = uiState.seriesWithMissingSubtitles.size,
            label = "shows",
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = Spacing.xs)
        )
        LibraryFilterBar(
            options = SERIES_FILTER_LABELS,
            selectedIndex = uiState.filter.ordinal,
            onSelected = { onFilterSelected(SeriesLibraryFilter.entries[it]) },
            modifier = Modifier.fillMaxWidth()
        )
        if (uiState.error != null && uiState.series.isNotEmpty()) {
            LibraryWarning(uiState.error, uiState.isLoading, onRetry)
        }
    }
}

@Composable
private fun SeriesLibraryContent(
    uiState: SonarrUiState,
    layout: LibraryLayout,
    minTileWidth: Dp,
    horizontalPadding: Dp,
    highlightedId: Int?,
    onTap: (Series) -> Unit,
    onLongPress: (Series) -> Unit
) {
    val series = uiState.filteredSeries
    if (layout == LibraryLayout.GRID) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minTileWidth),
            contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = Spacing.sm),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            items(items = series, key = { it.id }, contentType = { "series" }) { item ->
                PosterTile(
                    title = item.title,
                    subtitle = item.posterSubtitle(),
                    posterUrl = item.posterUrl,
                    status = item.posterStatus(uiState.downloadActivity[item.id]),
                    selected = highlightedId == item.id,
                    selectionMode = uiState.selectionMode,
                    isChecked = item.id in uiState.selectedIds,
                    placeholderIcon = Icons.Default.Tv,
                    onLongClick = { onLongPress(item) },
                    onClick = { onTap(item) }
                )
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = horizontalPadding, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            items(items = series, key = { it.id }, contentType = { "series" }) { item ->
                BookshelfTVShowCard(
                    title = item.title,
                    year = item.year,
                    network = item.network.takeIf { it.isNotBlank() },
                    seasonCount = item.seasons.count { it.seasonNumber > 0 }.takeIf { it > 0 },
                    overview = item.overview.takeIf { it.isNotBlank() },
                    posterUrl = item.posterUrl,
                    status = seriesMediaStatus(item, uiState.downloadActivity.containsKey(item.id)),
                    onClick = { onTap(item) },
                    onLongClick = { onLongPress(item) },
                    isChecked = if (uiState.selectionMode) item.id in uiState.selectedIds else null
                )
            }
        }
    }
}

private fun seriesMediaStatus(series: Series, isDownloading: Boolean): MediaStatus = when {
    isDownloading -> MediaStatus.DOWNLOADING
    !series.monitored -> MediaStatus.UNMONITORED
    series.episodeFileCount >= series.episodeCount && series.episodeCount > 0 -> MediaStatus.AVAILABLE
    series.episodeFileCount > 0 -> MediaStatus.DOWNLOADING
    else -> MediaStatus.MISSING
}

// Keep these for backward compatibility with other screens that might use them
@Composable
fun NotConfiguredMessage(service: String) {
    NotConfiguredPlaceholder(
        serviceName = service,
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
fun ErrorMessage(
    message: String,
    onRetry: () -> Unit
) {
    PlaceholderView(
        icon = Icons.Default.Tv,
        title = "Error",
        subtitle = message,
        actionText = "Retry",
        onAction = onRetry,
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
fun EmptyState(message: String) {
    PlaceholderView(
        icon = Icons.Default.Tv,
        title = message,
        subtitle = null,
        modifier = Modifier.fillMaxSize()
    )
}

