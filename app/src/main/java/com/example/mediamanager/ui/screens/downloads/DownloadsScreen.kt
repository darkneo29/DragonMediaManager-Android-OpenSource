package com.example.mediamanager.ui.screens.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.domain.model.ArrActivityRecord
import com.example.mediamanager.domain.model.BazarrWantedItem
import com.example.mediamanager.domain.model.Download
import com.example.mediamanager.domain.model.DownloadStatus
import com.example.mediamanager.domain.model.WantedItem
import com.example.mediamanager.domain.model.WantedKind
import com.example.mediamanager.ui.components.DownloadCard
import com.example.mediamanager.ui.components.HistoryCard
import com.example.mediamanager.ui.components.LocalToastState
import com.example.mediamanager.ui.components.PlaceholderView
import com.example.mediamanager.ui.components.ToastStyle
import com.example.mediamanager.ui.components.adaptive.AdaptiveAlertDialog
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.components.adaptive.AdaptiveDropdownMenu
import com.example.mediamanager.ui.components.adaptive.AdaptiveSupportingPaneLayout
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.Error
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.util.LocalIsTvDevice
import com.example.mediamanager.ui.util.LocalMediaWindowState
import com.example.mediamanager.ui.util.MediaWindowPosture

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    initialSection: String? = null,
    onSettingsClick: () -> Unit = {},
    onConfigureSab: () -> Unit = onSettingsClick,
    onMovieClick: (Int) -> Unit = {},
    onSeriesClick: (Int) -> Unit = {},
    onBackClick: (() -> Unit)? = null,
    viewModel: DownloadsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showWarnings by rememberSaveable { mutableStateOf(false) }
    var showClearHistory by remember(uiState.serverGeneration) { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    val isTvDevice = LocalIsTvDevice.current
    val toast = LocalToastState.current
    val segment = uiState.segment

    var pendingSection by rememberSaveable(initialSection) { mutableStateOf(initialSection) }
    LaunchedEffect(pendingSection, uiState.serverGeneration) {
        if (uiState.serverGeneration > 0) {
            pendingSection?.let(viewModel::openSection)
            pendingSection = null
        }
    }

    // Polling follows DownloadsPollingPolicy: visible destination + foreground app + Active segment.
    val visibility = rememberScreenVisibility()
    val latestVisibility by rememberUpdatedState(visibility)
    LaunchedEffect(viewModel, visibility) {
        viewModel.updateVisibility(visibility.isVisible, visibility.isAppInForeground)
    }
    DisposableEffect(viewModel) {
        onDispose {
            viewModel.updateVisibility(
                isVisible = false,
                isAppInForeground = latestVisibility.isAppInForeground
            )
        }
    }

    LaunchedEffect(uiState.actionMessage) {
        val message = uiState.actionMessage ?: return@LaunchedEffect
        toast.show(message, if (uiState.actionIsError) ToastStyle.Error else ToastStyle.Success)
        viewModel.clearActionMessage()
    }

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Downloads",
                        style = AppTypography.Title1,
                        color = TextPrimary
                    )
                },
                navigationIcon = {
                    if (onBackClick != null) {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background),
                actions = {
                    if (segment == DownloadsSegment.HISTORY && uiState.history.isNotEmpty()) {
                        TextButton(onClick = { showClearHistory = true }) { Text("Clear All", color = Error) }
                    }
                    if (uiState.canRefresh(segment)) {
                        IconButton(onClick = viewModel::refresh, enabled = !uiState.isRefreshing(segment)) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh Downloads")
                        }
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                        }
                        AdaptiveDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (uiState.isConfigured) {
                                DropdownMenuItem(
                                    text = { Text("View Warnings") },
                                    leadingIcon = { Icon(Icons.Filled.Warning, contentDescription = null) },
                                    onClick = { menuOpen = false; showWarnings = true }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("Settings") },
                                leadingIcon = { Icon(Icons.Filled.Settings, contentDescription = null) },
                                onClick = { menuOpen = false; onSettingsClick() }
                            )
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        val anyServiceConfigured = uiState.isConfigured || uiState.isArrConfigured ||
            (!isTvDevice && uiState.isBazarrConfigured)
        if (!anyServiceConfigured) {
            AdaptiveContent(modifier = Modifier.padding(paddingValues), maxWidth = 1000.dp) { contentModifier ->
                Box(modifier = contentModifier) {
                    NotConfigured("SABnzbd, Sonarr, Radarr, or Bazarr", onSettingsClick)
                }
            }
        } else {
            DownloadsAdaptiveBody(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                header = {
                    SegmentPicker(
                        options = DownloadsSegment.entries,
                        selected = segment,
                        label = { option ->
                            when (option) {
                                DownloadsSegment.ACTIVITY ->
                                    if (uiState.activityCount > 0) "Activity (${uiState.activityCount})" else option.title
                                DownloadsSegment.WANTED ->
                                    if (uiState.wantedCount > 0) "Wanted (${uiState.wantedCount})" else option.title
                                else -> option.title
                            }
                        },
                        onSelect = viewModel::selectSegment,
                        modifier = Modifier.padding(horizontal = Spacing.md).padding(top = Spacing.xs)
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search downloads") },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.xs)
                    )
                    if (segment == DownloadsSegment.ACTIVE && uiState.isConfigured) {
                        QueueControlsHeader(
                            isPaused = uiState.isPaused,
                            isUpdating = uiState.isUpdatingQueue || uiState.error != null && uiState.downloads.isEmpty(),
                            isLive = uiState.isLive,
                            speedBytesPerSec = uiState.speedBytesPerSec,
                            onTogglePause = viewModel::toggleQueuePause,
                            onSpeedLimit = viewModel::setSpeedLimit,
                            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs)
                        )
                    }
                },
                content = {
                    PullToRefreshBox(
                        isRefreshing = uiState.isRefreshing(segment) && segment != DownloadsSegment.ACTIVE,
                        onRefresh = viewModel::refresh,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        when (segment) {
                            DownloadsSegment.ACTIVE -> ActiveSegment(
                                state = uiState,
                                searchQuery = searchQuery,
                                onClearSearch = { searchQuery = "" },
                                onSettingsClick = onConfigureSab,
                                viewModel = viewModel
                            )
                            DownloadsSegment.ACTIVITY -> ActivitySegment(
                                state = uiState,
                                onClearSearch = { searchQuery = "" },
                                searchQuery = searchQuery,
                                onSettingsClick = onSettingsClick,
                                viewModel = viewModel
                            )
                            DownloadsSegment.WANTED -> WantedSegment(
                                state = uiState,
                                onClearSearch = { searchQuery = "" },
                                searchQuery = searchQuery,
                                showSubtitles = !isTvDevice,
                                onSettingsClick = onSettingsClick,
                                onMovieClick = onMovieClick,
                                onSeriesClick = onSeriesClick,
                                viewModel = viewModel
                            )
                            DownloadsSegment.HISTORY -> HistorySegment(
                                state = uiState,
                                searchQuery = searchQuery,
                                onClearSearch = { searchQuery = "" },
                                onSettingsClick = onConfigureSab,
                                viewModel = viewModel
                            )
                        }
                    }
                }
            )
        }
    }

    if (showWarnings) {
        SabWarningsSheet(onDismiss = { showWarnings = false })
    }

    if (showClearHistory) {
        AdaptiveAlertDialog(
            onDismissRequest = { showClearHistory = false },
            title = { Text("Clear History") },
            text = { Text("Are you sure you want to clear all download history? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { showClearHistory = false; viewModel.clearHistory() }) {
                    Text("Clear All", color = Error)
                }
            },
            dismissButton = { TextButton(onClick = { showClearHistory = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun DownloadsAdaptiveBody(
    modifier: Modifier,
    header: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    val windowState = LocalMediaWindowState.current
    BoxWithConstraints(modifier = modifier) {
        val useTwoPane = maxWidth >= 720.dp || windowState.posture != MediaWindowPosture.FLAT
        if (useTwoPane) {
            if (windowState.posture == MediaWindowPosture.TABLETOP) {
                AdaptiveSupportingPaneLayout(
                    modifier = Modifier.fillMaxSize(),
                    primaryPane = { paneModifier -> Box(paneModifier) { content() } },
                    supportingPane = { paneModifier ->
                        Column(paneModifier.verticalScroll(rememberScrollState())) { header() }
                    },
                    primaryWeight = 0.62f,
                    supportingWeight = 0.38f
                )
            } else {
                AdaptiveSupportingPaneLayout(
                    modifier = Modifier.fillMaxSize(),
                    primaryPane = { paneModifier ->
                        Column(paneModifier.verticalScroll(rememberScrollState())) { header() }
                    },
                    supportingPane = { paneModifier -> Box(paneModifier) { content() } },
                    primaryWeight = 0.38f,
                    supportingWeight = 0.62f
                )
            }
        } else {
            AdaptiveContent(modifier = Modifier.fillMaxSize(), maxWidth = 1000.dp) { contentModifier ->
                Column(contentModifier) {
                    header()
                    Box(Modifier.weight(1f)) { content() }
                }
            }
        }
    }
}

/** iOS-style segmented picker (purple selection). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> SegmentPicker(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        options.forEachIndexed { index, option ->
            SegmentedButton(
                selected = option == selected,
                onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = Primary.copy(alpha = 0.25f),
                    activeContentColor = androidx.compose.ui.graphics.Color.White,
                    activeBorderColor = Primary.copy(alpha = 0.6f)
                ),
                icon = {}
            ) {
                Text(label(option), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun NotConfigured(service: String, onSettingsClick: () -> Unit, title: String = "$service Not Configured", subtitle: String = "Go to Settings to configure your $service server") {
    PlaceholderView(
        icon = Icons.Filled.Settings,
        title = title,
        subtitle = subtitle,
        actionText = "Open Settings",
        onAction = onSettingsClick,
        actionIcon = Icons.Filled.Settings
    )
}

@Composable
private fun LoadingView() {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = Secondary)
        Spacer(Modifier.height(Spacing.md))
        Text("Loading...", style = AppTypography.Subheadline, color = TextSecondary)
    }
}

@Composable
private fun NoMatches(query: String, onClear: () -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("No matches for \"$query\"", color = TextSecondary)
        TextButton(onClick = onClear) { Text("Clear search", color = Secondary) }
    }
}

@Composable
private fun ErrorBanner(message: String?, onRetry: () -> Unit, enabled: Boolean) {
    if (message.isNullOrBlank()) return
    Row(Modifier.fillMaxWidth().padding(horizontal = Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        Text(message, modifier = Modifier.weight(1f), color = Error, style = AppTypography.Caption)
        TextButton(onClick = onRetry, enabled = enabled) { Text("Retry", color = Secondary) }
    }
}

private val ListPadding = PaddingValues(start = Spacing.md, end = Spacing.md, top = Spacing.xs, bottom = Spacing.xl)

// region Active

@Composable
private fun ActiveSegment(
    state: DownloadsUiState,
    searchQuery: String,
    onClearSearch: () -> Unit,
    onSettingsClick: () -> Unit,
    viewModel: DownloadsViewModel
) {
    val downloads = remember(state.downloads, searchQuery) { filterDownloads(state.downloads, searchQuery) }
    var downloadToDelete by remember(state.serverGeneration) { mutableStateOf<Download?>(null) }
    var deleteFiles by remember(state.serverGeneration) { mutableStateOf(false) }
    when {
        !state.isConfigured -> NotConfigured("SABnzbd", onSettingsClick)
        state.isLoadingQueue && state.downloads.isEmpty() && state.error == null -> LoadingView()
        state.error != null && state.downloads.isEmpty() -> PlaceholderView(
            icon = Icons.Filled.WifiOff,
            title = "Couldn't Load Downloads",
            subtitle = state.error,
            actionText = "Try Again",
            onAction = viewModel::refresh,
            actionIcon = Icons.Filled.Refresh
        )
        state.downloads.isEmpty() -> PlaceholderView(
            icon = Icons.Filled.Inbox,
            title = "No Active Downloads",
            subtitle = "Your download queue is empty"
        )
        downloads.isEmpty() -> NoMatches(searchQuery, onClearSearch)
        else -> LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (state.error != null) {
                item(key = "error", contentType = "error_banner") {
                    Text(state.error, color = Error, style = AppTypography.Caption)
                }
            }
            items(downloads, key = { it.id }, contentType = { "download_card" }) { download ->
                DownloadCard(
                    download = download,
                    speedBytesPerSec = state.speedBytesPerSec,
                    onPauseResume = {
                        if (download.status == DownloadStatus.PAUSED) viewModel.resumeDownload(download.id)
                        else viewModel.pauseDownload(download.id)
                    },
                    onDelete = { downloadToDelete = download }
                )
            }
        }
    }

    downloadToDelete?.let { download ->
        val dismiss = { downloadToDelete = null; deleteFiles = false }
        AdaptiveAlertDialog(
            onDismissRequest = dismiss,
            title = { Text("Delete Download") },
            text = {
                Column {
                    Text(if (deleteFiles) "Remove “${download.name}” from SABnzbd and permanently delete its downloaded files?"
                        else "Remove “${download.name}” from the SABnzbd queue and keep its downloaded files?")
                    Spacer(Modifier.height(Spacing.xs))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = deleteFiles, onCheckedChange = { deleteFiles = it })
                        Text("Delete files from disk")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteDownload(download.id, deleteFiles); dismiss() }) {
                    Text(if (deleteFiles) "Remove and delete files" else "Remove", color = Error)
                }
            },
            dismissButton = { TextButton(onClick = dismiss) { Text("Cancel") } }
        )
    }
}

// endregion

// region Activity

@Composable
private fun ActivitySegment(
    state: DownloadsUiState,
    onClearSearch: () -> Unit,
    searchQuery: String,
    onSettingsClick: () -> Unit,
    viewModel: DownloadsViewModel
) {
    if (!state.isArrConfigured) {
        NotConfigured(
            "Radarr or Sonarr", onSettingsClick,
            title = "No Services Configured",
            subtitle = "Configure Radarr or Sonarr in Settings to see download activity"
        )
        return
    }
    Column(Modifier.fillMaxSize()) {
        SegmentPicker(
            options = ActivitySection.entries,
            selected = state.activitySection,
            label = { it.title },
            onSelect = viewModel::selectActivitySection,
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs)
        )
        val error = when (state.activitySection) {
            ActivitySection.QUEUE -> state.arrQueueError
            else -> state.activityError
        }
        ErrorBanner(error, viewModel::refresh, enabled = !state.isLoadingActivity)
        Box(Modifier.weight(1f)) {
            val nothingLoaded = state.arrQueueItems.isEmpty() && state.arrHistory.isEmpty() && state.arrBlocklist.isEmpty()
            when {
                state.isLoadingActivity && nothingLoaded -> LoadingView()
                state.activitySection == ActivitySection.QUEUE -> {
                    val filteredQueue = remember(state.arrQueueItems, searchQuery) {
                        filterArrQueueItems(state.arrQueueItems, searchQuery)
                    }
                    val (movieItems, showItems) = remember(filteredQueue) {
                        filteredQueue.partition { it.service == "Radarr" }
                    }
                    if (filteredQueue.isEmpty() && searchQuery.isNotBlank()) {
                        NoMatches(searchQuery, onClearSearch)
                    } else if (filteredQueue.isEmpty() && error != null) {
                        PlaceholderView(icon = Icons.Filled.WifiOff, title = "Queue unavailable", subtitle = "Retry to update activity")
                    } else if (filteredQueue.isEmpty()) {
                        PlaceholderView(
                            icon = Icons.Filled.Sync,
                            title = "No Active Grabs",
                            subtitle = "Radarr and Sonarr aren't grabbing anything right now"
                        )
                    } else {
                        LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            serviceSections(
                                movies = movieItems,
                                shows = showItems,
                                keyOf = { "q_${state.serverGeneration}_${it.service}_${it.id}" },
                                itemContentType = "activity_queue"
                            ) { item ->
                                ActivityQueueCard(item = item, onRemove = { blocklist -> viewModel.removeArrQueueItem(item, blocklist) })
                            }
                        }
                    }
                }
                else -> {
                    val isBlocklist = state.activitySection == ActivitySection.BLOCKLIST
                    val records = remember(isBlocklist, state.arrBlocklist, state.arrHistory, searchQuery) {
                        if (isBlocklist) filterArrBlocklist(state.arrBlocklist, searchQuery)
                        else filterArrHistory(state.arrHistory, searchQuery)
                    }
                    val (movieRecords, showRecords) = remember(records) {
                        records.partition { it.service == "Radarr" }
                    }
                    if (records.isEmpty() && searchQuery.isNotBlank()) {
                        NoMatches(searchQuery, onClearSearch)
                    } else if (records.isEmpty()) {
                        PlaceholderView(
                            icon = if (isBlocklist) Icons.Filled.PanTool else Icons.Filled.History,
                            title = if (isBlocklist) "Blocklist is Empty" else "No Recent History",
                            subtitle = if (isBlocklist) "Rejected releases will appear here" else "Radarr and Sonarr activity will appear here"
                        )
                    } else {
                        LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                            serviceSections(
                                movies = movieRecords,
                                shows = showRecords,
                                keyOf = { "r_${it.service}_${it.id}" },
                                itemContentType = if (isBlocklist) "activity_blocklist" else "activity_history"
                            ) { record ->
                                ArrActivityCard(
                                    record = record,
                                    canDelete = isBlocklist,
                                    onDelete = { viewModel.deleteBlocklistItem(record) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** "Movies" (Radarr) then "TV Shows" (Sonarr) sections, preserving the order within each. */
private fun <T> LazyListScope.serviceSections(
    movies: List<T>,
    shows: List<T>,
    keyOf: (T) -> String,
    itemContentType: String,
    row: @Composable (T) -> Unit
) {
    if (movies.isNotEmpty()) {
        item(key = "header_movies", contentType = "section_header") {
            DownloadsSectionHeader("Movies", Icons.Filled.Movie)
        }
        items(movies, key = keyOf, contentType = { itemContentType }) { row(it) }
    }
    if (shows.isNotEmpty()) {
        item(key = "header_tv", contentType = "section_header") {
            DownloadsSectionHeader("TV Shows", Icons.Filled.Tv, Modifier.padding(top = if (movies.isEmpty()) 0.dp else Spacing.sm))
        }
        items(shows, key = keyOf, contentType = { itemContentType }) { row(it) }
    }
}

// endregion

// region Wanted

@Composable
private fun WantedSegment(
    state: DownloadsUiState,
    onClearSearch: () -> Unit,
    searchQuery: String,
    showSubtitles: Boolean,
    onSettingsClick: () -> Unit,
    onMovieClick: (Int) -> Unit,
    onSeriesClick: (Int) -> Unit,
    viewModel: DownloadsViewModel
) {
    if (!state.isArrConfigured && !(showSubtitles && state.isBazarrConfigured)) {
        NotConfigured(
            "Radarr or Sonarr", onSettingsClick,
            title = "No Services Configured",
            subtitle = "Configure Radarr or Sonarr to see missing and cutoff-unmet media"
        )
        return
    }
    Column(Modifier.fillMaxSize()) {
        if (state.isArrConfigured) {
            SegmentPicker(
                options = listOf(WantedKind.MISSING, WantedKind.CUTOFF_UNMET),
                selected = state.wantedKind,
                label = { if (it == WantedKind.MISSING) "Missing" else "Cutoff Unmet" },
                onSelect = viewModel::selectWantedKind,
                modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs)
            )
        }
        val errors = listOfNotNull(state.wantedError, state.subtitleError.takeIf { showSubtitles }).joinToString("\n")
        ErrorBanner(errors, viewModel::refresh, enabled = !state.isLoadingWanted)
        val kind = state.wantedKind
        val (movies, episodes) = remember(state.wantedItems, kind, searchQuery) {
            val filtered = filterWantedItems(state.wantedItems, searchQuery).filter { it.kind == kind }
            filtered.filterIsInstance<WantedItem.Movie>() to filtered.filterIsInstance<WantedItem.Episode>()
        }
        val subtitles = remember(state.subtitleWantedItems, kind, showSubtitles, searchQuery) {
            if (showSubtitles && kind == WantedKind.MISSING) {
                filterSubtitleWantedItems(state.subtitleWantedItems, searchQuery)
            } else emptyList()
        }
        Box(Modifier.weight(1f)) {
            when {
                state.isLoadingWanted && state.wantedItems.isEmpty() && state.subtitleWantedItems.isEmpty() -> LoadingView()
                movies.isEmpty() && episodes.isEmpty() && subtitles.isEmpty() && searchQuery.isNotBlank() ->
                    NoMatches(searchQuery, onClearSearch)
                movies.isEmpty() && episodes.isEmpty() && subtitles.isEmpty() && errors.isNotBlank() ->
                    PlaceholderView(icon = Icons.Filled.WifiOff, title = "Wanted list unavailable", subtitle = "Retry to update missing media")
                movies.isEmpty() && episodes.isEmpty() && subtitles.isEmpty() -> PlaceholderView(
                    icon = Icons.Filled.CheckCircle,
                    title = "All Caught Up!",
                    subtitle = if (kind == WantedKind.MISSING) "No missing media to download" else "Everything meets its quality cutoff"
                )
                else -> LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    if (movies.isNotEmpty()) {
                        item(key = "h_movies", contentType = "section_header") {
                            DownloadsSectionHeader("Movies", Icons.Filled.Movie)
                        }
                        items(movies, key = { it.wantedKey }, contentType = { "wanted_movie" }) { movie ->
                            WantedMovieCard(
                                item = movie,
                                isSearching = movie.wantedKey in state.searchingWantedKeys,
                                onOpen = { onMovieClick(movie.id) },
                                onSearch = { viewModel.searchWantedItem(movie) }
                            )
                        }
                    }
                    if (episodes.isNotEmpty()) {
                        item(key = "h_episodes", contentType = "section_header") {
                            DownloadsSectionHeader("TV Episodes", Icons.Filled.Tv, Modifier.padding(top = if (movies.isEmpty()) 0.dp else Spacing.xs))
                        }
                        items(episodes, key = { it.wantedKey }, contentType = { "wanted_episode" }) { episode ->
                            WantedEpisodeCard(
                                item = episode,
                                isSearching = episode.wantedKey in state.searchingWantedKeys,
                                onOpen = { onSeriesClick(episode.seriesId) },
                                onSearch = { viewModel.searchWantedItem(episode) }
                            )
                        }
                    }
                    if (subtitles.isNotEmpty()) {
                        item(key = "h_subtitles", contentType = "section_header") {
                            DownloadsSectionHeader("Subtitle Gaps", Icons.Filled.Subtitles, Modifier.padding(top = Spacing.xs))
                        }
                        items(
                            items = subtitles,
                            key = {
                                when (it) {
                                    is BazarrWantedItem.Movie -> "bazarr_movie_${it.radarrId}"
                                    is BazarrWantedItem.Episode -> "bazarr_episode_${it.sonarrEpisodeId}"
                                }
                            },
                            contentType = { "wanted_subtitle" }
                        ) { item ->
                            SubtitleWantedItemCard(
                                item = item,
                                onOpen = {
                                    when (item) {
                                        is BazarrWantedItem.Movie -> onMovieClick(item.radarrId)
                                        is BazarrWantedItem.Episode -> onSeriesClick(item.sonarrSeriesId)
                                    }
                                },
                                onDownloadMissing = { viewModel.downloadSubtitleWantedItem(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

// endregion

// region History

@Composable
private fun HistorySegment(
    state: DownloadsUiState,
    searchQuery: String,
    onClearSearch: () -> Unit,
    onSettingsClick: () -> Unit,
    viewModel: DownloadsViewModel
) {
    val filteredHistory = remember(state.history, searchQuery) {
        filterHistoryItems(state.history, searchQuery)
    }
    when {
        !state.isConfigured -> NotConfigured("SABnzbd", onSettingsClick)
        state.isLoadingHistory && state.history.isEmpty() -> LoadingView()
        state.historyError != null && state.history.isEmpty() -> PlaceholderView(
            icon = Icons.Filled.WifiOff,
            title = "Couldn't Load History",
            subtitle = "Failed to load history: ${state.historyError}",
            actionText = "Try Again",
            onAction = viewModel::refresh,
            actionIcon = Icons.Filled.Refresh
        )
        state.history.isEmpty() -> PlaceholderView(
            icon = Icons.Filled.History,
            title = "No Download History",
            subtitle = "Completed downloads will appear here"
        )
        filteredHistory.isEmpty() -> NoMatches(searchQuery, onClearSearch)
        else -> Column(Modifier.fillMaxSize()) {
            ErrorBanner(state.historyError, viewModel::refresh, enabled = !state.isLoadingHistory)
            LazyColumn(contentPadding = ListPadding, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                items(filteredHistory, key = { it.id }, contentType = { "history_card" }) { item ->
                    HistoryCard(item = item, onDelete = { viewModel.deleteHistoryItem(item.id) })
                }
            }
        }
    }
}

// endregion
