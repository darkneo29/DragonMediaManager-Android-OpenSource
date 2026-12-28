package com.example.mediamanager.ui.screens.sonarr

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderSpecial
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.FindInPage
import androidx.compose.material.icons.outlined.RemoveRedEye
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.mediamanager.domain.library.EpisodeStatus
import com.example.mediamanager.domain.library.MediaFileTarget
import com.example.mediamanager.domain.library.metadataLine
import com.example.mediamanager.domain.library.monitorNewItemsDisplayName
import com.example.mediamanager.domain.library.seasonDisplayName
import com.example.mediamanager.domain.library.seriesTypeDisplayName
import com.example.mediamanager.domain.library.status
import com.example.mediamanager.domain.library.summarizeEpisodes
import com.example.mediamanager.domain.model.BazarrEpisodeSubtitleState
import com.example.mediamanager.domain.model.Episode
import com.example.mediamanager.domain.model.EpisodeFile
import com.example.mediamanager.domain.model.MediaTag
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.domain.model.RootFolder
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.domain.model.displayTitle
import com.example.mediamanager.ui.components.GradientBorderCard
import com.example.mediamanager.ui.components.LocalToastState
import com.example.mediamanager.ui.components.PlaceholderView
import com.example.mediamanager.ui.components.PosterStatusCapsule
import com.example.mediamanager.ui.components.ToastStyle
import com.example.mediamanager.ui.components.rememberPosterImageRequest
import com.example.mediamanager.ui.components.adaptive.AdaptiveAlertDialog
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.components.adaptive.AdaptiveDetailPaneRow
import com.example.mediamanager.ui.components.adaptive.AdaptiveDropdownMenu
import com.example.mediamanager.ui.screens.library.DetailActionCapsules
import com.example.mediamanager.ui.screens.library.DetailPrimaryButtons
import com.example.mediamanager.ui.screens.library.DetailSection
import com.example.mediamanager.ui.screens.library.DetailTitleBlock
import com.example.mediamanager.ui.screens.library.EditOptionsUnavailableNotice
import com.example.mediamanager.ui.screens.library.ManagementInfoRow
import com.example.mediamanager.ui.screens.library.MediaDetailHeader
import com.example.mediamanager.ui.screens.library.MediaFileCard
import com.example.mediamanager.ui.screens.library.MediaFileCardInfo
import com.example.mediamanager.ui.screens.library.MediaFileManagementSheet
import com.example.mediamanager.ui.screens.library.NoFileCard
import com.example.mediamanager.ui.screens.library.ReleaseSearchSheet
import com.example.mediamanager.ui.screens.library.RemoveMediaDialog
import com.example.mediamanager.ui.screens.radarr.EditSelectionField
import com.example.mediamanager.ui.screens.radarr.SettingSwitchRow
import com.example.mediamanager.ui.screens.radarr.tagLabels
import com.example.mediamanager.ui.theme.AdaptiveDimensions
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.Error
import com.example.mediamanager.ui.theme.Info
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.Surface
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning
import com.example.mediamanager.ui.util.LocalIsTvDevice
import com.example.mediamanager.ui.util.LocalWindowSizeClass
import com.example.mediamanager.util.formatFileSize
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SeriesDetailScreen(
    seriesId: Int,
    onBackClick: () -> Unit,
    onDeleted: (() -> Unit)? = null,
    forceVerticalLayout: Boolean = false,
    viewModel: SeriesDetailViewModel = hiltViewModel(key = "series-detail-$seriesId")
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isFollowing by viewModel.isFollowing.collectAsStateWithLifecycle()
    val releaseSearch by viewModel.releaseSearch.state.collectAsStateWithLifecycle()
    var showRemoveDialog by rememberSaveable(seriesId) { mutableStateOf(false) }
    var showEditDialog by rememberSaveable(seriesId) { mutableStateOf(false) }
    var showMenu by remember(seriesId) { mutableStateOf(false) }
    var showEpisodes by rememberSaveable(seriesId) { mutableStateOf(true) }
    var expandedEpisodeSeasons by rememberSaveable(seriesId) { mutableStateOf(emptyList<Int>()) }
    var expandedFileSeasons by rememberSaveable(seriesId) { mutableStateOf(emptyList<Int>()) }
    var fileTarget by remember(seriesId) { mutableStateOf<MediaFileTarget?>(null) }
    val context = LocalContext.current
    val toast = LocalToastState.current
    val isTvDevice = LocalIsTvDevice.current

    val windowSizeClass = LocalWindowSizeClass.current
    val useHorizontalLayout = !forceVerticalLayout && AdaptiveDimensions.useHorizontalDetailLayout(windowSizeClass)
    val posterWidth = AdaptiveDimensions.detailPosterWidth(windowSizeClass)
    val horizontalPadding = AdaptiveDimensions.contentHorizontalPadding(windowSizeClass)

    LaunchedEffect(seriesId) { viewModel.loadSeries(seriesId) }
    LaunchedEffect(seriesId, uiState.isDeleted) {
        if (uiState.isDeleted) {
            viewModel.consumeDeleted()
            onDeleted?.invoke() ?: onBackClick()
        }
    }
    LaunchedEffect(uiState.error, uiState.series) {
        if (uiState.series != null) {
            uiState.error?.let {
                toast.show(it, ToastStyle.Error)
                viewModel.clearError()
            }
        }
    }

    val openUrl: (String) -> Unit = { url ->
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }

    val openFile: (EpisodeFile, Series) -> Unit = { file, series ->
        fileTarget = MediaFileTarget(
            kind = MediaFileTarget.Kind.EPISODE,
            libraryId = series.id,
            id = file.id,
            title = series.title,
            fileName = file.fileName
        )
    }

    Scaffold(
        containerColor = Background,
        contentWindowInsets = if (forceVerticalLayout) WindowInsets(0) else ScaffoldDefaults.contentWindowInsets,
        topBar = {
            TopAppBar(
                title = { Text("Details", style = AppTypography.Headline, color = TextPrimary) },
                windowInsets = if (forceVerticalLayout) WindowInsets(0) else TopAppBarDefaults.windowInsets,
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                },
                actions = {
                    if (uiState.series != null) {
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More actions", tint = TextPrimary)
                            }
                            AdaptiveDropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Edit Show") },
                                    leadingIcon = { Icon(Icons.Default.Edit, null) },
                                    onClick = { showMenu = false; showEditDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Refresh & Scan") },
                                    leadingIcon = { Icon(Icons.Default.Refresh, null) },
                                    enabled = uiState.commandInProgress == null,
                                    onClick = { showMenu = false; viewModel.refreshSeriesMetadata() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Rename Files") },
                                    leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, null) },
                                    enabled = uiState.commandInProgress == null,
                                    onClick = { showMenu = false; viewModel.renameSeriesFiles() }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            val series = uiState.series
            when {
                uiState.isLoading && series == null ->
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Primary)
                uiState.error != null && series == null -> PlaceholderView(
                    icon = Icons.Default.Tv,
                    title = "Error loading series",
                    subtitle = uiState.error,
                    actionText = "Retry",
                    onAction = { viewModel.loadSeries(seriesId, forceRefresh = true) },
                    modifier = Modifier.fillMaxSize()
                )
                series != null -> PullToRefreshBox(
                    isRefreshing = uiState.isLoading,
                    onRefresh = viewModel::refreshAll,
                    modifier = Modifier.fillMaxSize()
                ) {
                    val content: @Composable (Boolean) -> Unit = { showHero ->
                        SeriesDetailContent(
                            series = series,
                            uiState = uiState,
                            isFollowing = isFollowing,
                            showHero = showHero,
                            showBazarr = !isTvDevice,
                            showEpisodes = showEpisodes,
                            onShowEpisodesChange = { showEpisodes = it },
                            expandedEpisodeSeasons = expandedEpisodeSeasons.toSet(),
                            onToggleEpisodeSeason = { season ->
                                expandedEpisodeSeasons = if (season in expandedEpisodeSeasons) {
                                    expandedEpisodeSeasons - season
                                } else {
                                    expandedEpisodeSeasons + season
                                }
                            },
                            expandedFileSeasons = expandedFileSeasons.toSet(),
                            onToggleFileSeason = { season ->
                                expandedFileSeasons = if (season in expandedFileSeasons) {
                                    expandedFileSeasons - season
                                } else {
                                    expandedFileSeasons + season
                                }
                            },
                            viewModel = viewModel,
                            onTrailer = { viewModel.trailerUrlOrSearch()?.let(openUrl) },
                            onOpenUrl = openUrl,
                            onManageFile = { file -> openFile(file, series) },
                            onManageEpisodeFile = { episode ->
                                val file = uiState.episodeFiles.firstOrNull { it.id == episode.episodeFileId }
                                if (file != null) {
                                    openFile(file, series)
                                } else {
                                    toast.show("The episode file could not be found. Refresh the show and try again.", ToastStyle.Error)
                                }
                            },
                            onEdit = { showEditDialog = true },
                            onRemove = { showRemoveDialog = true }
                        )
                    }
                    if (useHorizontalLayout) {
                        AdaptiveDetailPaneRow(
                            firstPaneWidth = posterWidth,
                            modifier = Modifier.fillMaxSize(),
                            firstPane = { paneModifier ->
                                val density = LocalDensity.current
                                BoxWithConstraints(modifier = paneModifier.background(CardBackground)) {
                                    val posterRequest = rememberPosterImageRequest(
                                        url = series.posterUrl,
                                        widthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1),
                                        heightPx = with(density) { maxHeight.roundToPx() }.coerceAtLeast(1)
                                    )
                                    if (posterRequest != null) {
                                        AsyncImage(
                                            model = posterRequest,
                                            contentDescription = series.title,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.Tv,
                                            contentDescription = null,
                                            tint = TextMuted,
                                            modifier = Modifier.size(64.dp).align(Alignment.Center)
                                        )
                                    }
                                    PosterStatusCapsule(
                                        status = series.posterStatus(null),
                                        modifier = Modifier.align(Alignment.TopStart).padding(Spacing.md)
                                    )
                                }
                            },
                            secondPane = { paneModifier ->
                                Column(
                                    modifier = paneModifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(horizontal = (horizontalPadding - Spacing.md).coerceAtLeast(0.dp), vertical = Spacing.md)
                                ) { content(false) }
                            }
                        )
                    } else {
                        AdaptiveContent(maxWidth = 800.dp) { contentModifier ->
                            Column(modifier = contentModifier.verticalScroll(rememberScrollState())) { content(true) }
                        }
                    }
                }
            }

            CommandFeedback(
                inProgress = uiState.commandInProgress,
                success = uiState.commandSuccess,
                error = uiState.commandError,
                onDismissError = viewModel::clearError,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }

    val series = uiState.series
    if (showEditDialog && series != null) {
        SeriesEditDialog(
            series = series,
            qualityProfiles = uiState.qualityProfiles,
            rootFolders = uiState.rootFolders,
            availableTags = uiState.tags,
            isSaving = uiState.commandInProgress != null,
            optionsError = uiState.editOptionsError,
            isLoadingOptions = uiState.isLoadingEditOptions,
            onRetryOptions = viewModel::retryEditOptions,
            onDismiss = { showEditDialog = false },
            onSave = { updatedSeries, moveFiles ->
                showEditDialog = false
                viewModel.saveSeriesEdits(updatedSeries, moveFiles)
            }
        )
    }

    if (showRemoveDialog && series != null) {
        RemoveMediaDialog(
            title = series.title,
            serviceName = "Sonarr",
            onDismiss = { showRemoveDialog = false },
            onConfirm = { deleteFiles, exclude ->
                showRemoveDialog = false
                viewModel.deleteSeries(deleteFiles, exclude)
            }
        )
    }

    fileTarget?.let { target ->
        MediaFileManagementSheet(
            target = target,
            onDismiss = { fileTarget = null },
            onFileDeleted = { viewModel.onFileDeleted(target.id) },
            onManualSearchMovie = {},
            onManualSearchEpisode = { episode ->
                fileTarget = null
                viewModel.loadEpisodeReleases(episode)
            }
        )
    }

    releaseSearch?.let { state ->
        ReleaseSearchSheet(
            state = state,
            onDismiss = viewModel.releaseSearch::dismiss,
            onRetry = viewModel.releaseSearch::reload,
            onGrab = viewModel.releaseSearch::grab
        )
    }
}

/** Single detail body used by both the stacked (phone) and side-by-side (tablet) layouts. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeriesDetailContent(
    series: Series,
    uiState: SeriesDetailUiState,
    isFollowing: Boolean,
    showHero: Boolean,
    showBazarr: Boolean,
    showEpisodes: Boolean,
    onShowEpisodesChange: (Boolean) -> Unit,
    expandedEpisodeSeasons: Set<Int>,
    onToggleEpisodeSeason: (Int) -> Unit,
    expandedFileSeasons: Set<Int>,
    onToggleFileSeason: (Int) -> Unit,
    viewModel: SeriesDetailViewModel,
    onTrailer: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onManageFile: (EpisodeFile) -> Unit,
    onManageEpisodeFile: (Episode) -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    val status = series.posterStatus(null)
    if (showHero) {
        MediaDetailHeader(
            title = series.title,
            metadataLine = series.metadataLine(),
            backdropUrl = series.fanartUrl,
            posterUrl = series.posterUrl,
            status = status,
            monitored = series.monitored,
            network = series.network,
            placeholderIcon = Icons.Default.Tv
        )
    } else {
        DetailTitleBlock(
            title = series.title,
            metadataLine = series.metadataLine(),
            status = status,
            monitored = series.monitored,
            network = series.network,
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs)
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {
        DetailActionCapsules(
            isSearching = uiState.isSearching,
            onSearch = viewModel::searchSeriesMissing,
            isLoadingTrailer = uiState.isLoadingTrailer,
            onTrailer = onTrailer,
            searchHint = "Asks Sonarr to search for all missing monitored episodes"
        )

        DetailSection("Overview") {
            Text(series.overview.ifBlank { "No overview available." }, style = AppTypography.Body, color = TextSecondary)
        }

        DetailSection("Management") {
            val location = series.rootFolderPath.ifBlank { series.path }
            if (location.isNotBlank()) ManagementInfoRow("Location", location, Icons.Default.Folder)
            ManagementInfoRow("Series Type", seriesTypeDisplayName(series.seriesType), Icons.Default.ViewAgenda)
            ManagementInfoRow("New Episodes", monitorNewItemsDisplayName(series.monitorNewItems), Icons.Default.NewReleases)
            ManagementInfoRow("Season Folders", if (series.seasonFolder) "On" else "Off", Icons.Default.FolderSpecial)
            uiState.qualityProfiles.firstOrNull { it.id == series.qualityProfileId }?.let {
                ManagementInfoRow("Quality Profile", it.name, Icons.Default.Tune)
            }
            tagLabels(series.tags, uiState.tags)?.let { ManagementInfoRow("Tags", it, Icons.Default.Label) }
        }

        val hasEpisodes = remember(uiState.episodesBySeasons) {
            uiState.episodesBySeasons.values.any { it.isNotEmpty() }
        }
        val summary = remember(uiState.episodesBySeasons) {
            summarizeEpisodes(uiState.episodesBySeasons.values.flatten())
        }
        DetailSection(
            title = "Episodes",
            trailing = if (hasEpisodes) {
                {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${summary.downloaded}/${summary.aired}",
                            style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold),
                            color = Success
                        )
                        if (summary.missing > 0) {
                            Text(" • ${summary.missing} missing", style = AppTypography.Caption, color = Error)
                        }
                    }
                }
            } else null
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = Spacing.xs)) {
                listOf(true to "Episodes", false to "Files").forEachIndexed { index, (value, label) ->
                    SegmentedButton(
                        selected = showEpisodes == value,
                        onClick = { onShowEpisodesChange(value) },
                        shape = SegmentedButtonDefaults.itemShape(index, 2),
                        colors = SegmentedButtonDefaults.colors(
                            activeContainerColor = Primary.copy(alpha = 0.25f),
                            activeContentColor = TextPrimary,
                            inactiveContainerColor = CardBackground,
                            inactiveContentColor = TextSecondary
                        ),
                        icon = {}
                    ) { Text(label) }
                }
            }
            if (showEpisodes) {
                EpisodesView(
                    uiState = uiState,
                    expandedSeasons = expandedEpisodeSeasons,
                    onToggleSeason = onToggleEpisodeSeason,
                    showBazarr = showBazarr,
                    viewModel = viewModel,
                    onManageEpisodeFile = onManageEpisodeFile,
                    missingCount = summary.missing
                )
            } else {
                FilesView(
                    uiState = uiState,
                    expandedSeasons = expandedFileSeasons,
                    onToggleSeason = onToggleFileSeason,
                    viewModel = viewModel,
                    onManageFile = onManageFile
                )
            }
        }

        if (showBazarr && uiState.isBazarrConfigured) {
            DetailSection("Subtitles") {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    TextButton(onClick = viewModel::searchSeriesMissingSubtitles, enabled = uiState.commandInProgress == null) {
                        Icon(Icons.Default.Search, null, tint = Primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(Spacing.xxs))
                        Text("Search Missing", color = Primary)
                    }
                    TextButton(onClick = { viewModel.refreshSeriesSubtitleStates(forceRefresh = true) }) {
                        Icon(Icons.Default.Refresh, null, tint = Secondary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(Spacing.xxs))
                        Text("Refresh", color = Secondary)
                    }
                }
            }
        }

        DetailSection("Details") {
            Text(
                "${series.episodeFileCount} of ${series.episodeCount} episodes on disk • ${series.sizeOnDisk.formatFileSize()}",
                style = AppTypography.Caption,
                color = TextSecondary
            )
            if (series.tvdbId > 0) {
                TextButton(onClick = { onOpenUrl("https://thetvdb.com/?tab=series&id=${series.tvdbId}") }) {
                    Text("TVDB", color = Secondary)
                    Spacer(Modifier.width(Spacing.xxs))
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = Secondary, modifier = Modifier.size(14.dp))
                }
            }
        }

        DetailPrimaryButtons(
            isFollowing = isFollowing,
            onToggleFollow = viewModel::toggleFollow,
            editLabel = "Edit Show",
            onEdit = onEdit,
            removeLabel = "Remove Show",
            onRemove = onRemove,
            isRemoving = uiState.isDeleting,
            modifier = Modifier.padding(top = Spacing.xs)
        )
        Spacer(Modifier.height(Spacing.xxl))
    }
}

@Composable
private fun LoadingRow(text: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = Spacing.md),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(Modifier.size(18.dp), color = Primary, strokeWidth = 2.dp)
        Spacer(Modifier.width(Spacing.xs))
        Text(text, style = AppTypography.Caption, color = TextMuted)
    }
}

@Composable
private fun EpisodesView(
    uiState: SeriesDetailUiState,
    expandedSeasons: Set<Int>,
    onToggleSeason: (Int) -> Unit,
    showBazarr: Boolean,
    viewModel: SeriesDetailViewModel,
    onManageEpisodeFile: (Episode) -> Unit,
    missingCount: Int
) {
    when {
        uiState.isLoadingEpisodes && uiState.episodesBySeasons.isEmpty() -> LoadingRow("Loading episodes...")
        uiState.episodesError != null && uiState.episodesBySeasons.isEmpty() -> {
            Text(uiState.episodesError, style = AppTypography.Caption, color = Error)
            TextButton(onClick = viewModel::loadEpisodes) { Text("Retry Loading Episodes", color = Primary) }
        }
        uiState.episodesBySeasons.isEmpty() -> Text(
            "No episodes found",
            style = AppTypography.Subheadline,
            color = TextMuted,
            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.md)
        )
        else -> {
            val sortedSeasons = remember(uiState.episodesBySeasons) {
                uiState.episodesBySeasons.entries.sortedBy { it.key }
            }
            sortedSeasons.forEach { (seasonNumber, episodes) ->
                EpisodeSeasonSection(
                    seasonNumber = seasonNumber,
                    episodes = episodes,
                    isExpanded = seasonNumber in expandedSeasons,
                    onToggle = { onToggleSeason(seasonNumber) },
                    updatingEpisodeId = uiState.updatingEpisodeId,
                    subtitleStates = uiState.episodeSubtitleStates,
                    showBazarr = showBazarr,
                    onSearchSeason = { viewModel.searchSeasonMissing(seasonNumber) },
                    onSetSeasonMonitored = { viewModel.setSeasonMonitored(seasonNumber, it) },
                    onSearchEpisode = { viewModel.searchEpisode(it.id) },
                    onManualSearchEpisode = viewModel::loadEpisodeReleases,
                    onToggleEpisodeMonitoring = viewModel::toggleEpisodeMonitored,
                    onManageEpisodeFile = onManageEpisodeFile,
                    onDownloadMissingSubtitles = viewModel::downloadEpisodeMissingSubtitles
                )
            }
            if (missingCount > 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = Spacing.xs)
                        .clip(RoundedCornerShape(Radius.md))
                        .background(Primary.copy(alpha = 0.1f))
                        .clickable(enabled = !uiState.isSearching, onClick = viewModel::searchSeriesMissing)
                        .padding(vertical = Spacing.sm),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.isSearching) {
                        CircularProgressIndicator(Modifier.size(16.dp), color = Primary, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Search, null, tint = Primary, modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(Spacing.xs))
                    Text(
                        if (uiState.isSearching) "Searching..." else "Search for All Missing Episodes",
                        style = AppTypography.Subheadline.copy(fontWeight = FontWeight.Medium),
                        color = Primary
                    )
                }
            }
        }
    }
}

@Composable
private fun FilesView(
    uiState: SeriesDetailUiState,
    expandedSeasons: Set<Int>,
    onToggleSeason: (Int) -> Unit,
    viewModel: SeriesDetailViewModel,
    onManageFile: (EpisodeFile) -> Unit
) {
    when {
        uiState.isLoadingFiles && uiState.episodeFiles.isEmpty() -> LoadingRow("Loading files...")
        uiState.filesError != null -> {
            Text(uiState.filesError, style = AppTypography.Caption, color = Error)
            TextButton(onClick = viewModel::loadFiles) { Text("Retry Loading Files", color = Primary) }
        }
        uiState.episodeFiles.isEmpty() -> NoFileCard(
            message = "No episode files are available. Search for copies or check monitoring in Edit Show.",
            isSearching = uiState.isSearching,
            onSearch = viewModel::searchSeriesMissing,
            onManualSearch = null
        )
        else -> {
            val totalFileSizeText = remember(uiState.episodeFiles) {
                uiState.episodeFiles.sumOf { it.size.coerceAtLeast(0L) }.formatFileSize()
            }
            val filesBySeason = remember(uiState.episodeFiles) {
                uiState.episodeFiles
                    .groupBy { it.seasonNumber }
                    .toSortedMap()
                    .mapValues { (_, files) ->
                        val sorted = files.sortedBy { it.fileName }
                        val sizeText = sorted.sumOf { it.size.coerceAtLeast(0L) }.formatFileSize()
                        sorted to sizeText
                    }
            }
            Text(
                "${uiState.episodeFiles.size} files • $totalFileSizeText",
                style = AppTypography.Caption,
                color = TextMuted
            )
            filesBySeason.forEach { (seasonNumber, seasonData) ->
                val (files, seasonSizeText) = seasonData
                val expanded = seasonNumber in expandedSeasons
                SeasonHeaderRow(
                    title = seasonDisplayName(seasonNumber),
                    expanded = expanded,
                    onToggle = { onToggleSeason(seasonNumber) }
                ) {
                    Text(
                        "${files.size} files • $seasonSizeText",
                        style = AppTypography.Caption,
                        color = TextMuted
                    )
                }
                if (expanded) {
                    Column(
                        Modifier.padding(start = Spacing.lg),
                        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        files.forEach { file ->
                            MediaFileCard(info = file.toCardInfo(), onManage = { onManageFile(file) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeasonHeaderRow(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.sm))
            .background(CardBackground)
            .clickable(onClick = onToggle)
            .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (expanded) Icons.Default.ExpandMore else Icons.Default.KeyboardArrowRight,
            contentDescription = if (expanded) "Collapse" else "Expand",
            tint = TextMuted,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(Spacing.xs))
        Text(
            title,
            style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold),
            color = TextPrimary,
            modifier = Modifier.weight(1f)
        )
        trailing()
    }
}

@Composable
private fun EpisodeSeasonSection(
    seasonNumber: Int,
    episodes: List<Episode>,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    updatingEpisodeId: Int?,
    subtitleStates: Map<Int, BazarrEpisodeSubtitleState>,
    showBazarr: Boolean,
    onSearchSeason: () -> Unit,
    onSetSeasonMonitored: (Boolean) -> Unit,
    onSearchEpisode: (Episode) -> Unit,
    onManualSearchEpisode: (Episode) -> Unit,
    onToggleEpisodeMonitoring: (Episode) -> Unit,
    onManageEpisodeFile: (Episode) -> Unit,
    onDownloadMissingSubtitles: (Episode) -> Unit
) {
    val summary = summarizeEpisodes(episodes)
    var menuExpanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        SeasonHeaderRow(title = seasonDisplayName(seasonNumber), expanded = isExpanded, onToggle = onToggle) {
            Box {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(32.dp)) {
                    Icon(
                        Icons.Outlined.RemoveRedEye,
                        contentDescription = "${seasonDisplayName(seasonNumber)} actions",
                        tint = Secondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                AdaptiveDropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Search Season") },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        onClick = { menuExpanded = false; onSearchSeason() }
                    )
                    DropdownMenuItem(
                        text = { Text("Monitor Season") },
                        leadingIcon = { Icon(Icons.Default.Visibility, null) },
                        onClick = { menuExpanded = false; onSetSeasonMonitored(true) }
                    )
                    DropdownMenuItem(
                        text = { Text("Unmonitor Season") },
                        leadingIcon = { Icon(Icons.Default.VisibilityOff, null) },
                        onClick = { menuExpanded = false; onSetSeasonMonitored(false) }
                    )
                }
            }
            Spacer(Modifier.width(Spacing.xxs))
            Text(
                "${summary.downloaded}/${summary.aired}",
                style = AppTypography.Caption.copy(fontWeight = FontWeight.Medium),
                color = if (summary.isComplete) Success else TextSecondary
            )
            if (summary.missing > 0) {
                Spacer(Modifier.width(Spacing.xs))
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Error)
                )
            }
        }
        if (isExpanded) {
            Column(Modifier.padding(start = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                episodes.forEach { episode ->
                    EpisodeCard(
                        episode = episode,
                        isUpdating = updatingEpisodeId == episode.id,
                        subtitleState = subtitleStates[episode.id].takeIf { showBazarr },
                        onSearch = { onSearchEpisode(episode) },
                        onManualSearch = { onManualSearchEpisode(episode) },
                        onToggleMonitoring = { onToggleEpisodeMonitoring(episode) },
                        onManageFile = { onManageEpisodeFile(episode) },
                        onDownloadMissingSubtitles = { onDownloadMissingSubtitles(episode) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EpisodeCard(
    episode: Episode,
    isUpdating: Boolean,
    subtitleState: BazarrEpisodeSubtitleState?,
    onSearch: () -> Unit,
    onManualSearch: () -> Unit,
    onToggleMonitoring: () -> Unit,
    onManageFile: () -> Unit,
    onDownloadMissingSubtitles: () -> Unit
) {
    val status = episode.status()
    val (statusIcon, statusColor) = episodeStatusVisual(status)
    val aired = status != EpisodeStatus.UNAIRED
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.sm))
            .background(Surface)
            .padding(Spacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(statusIcon, contentDescription = status.label, tint = statusColor, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(Spacing.xs))
        Column(Modifier.weight(1f)) {
            Text(
                episode.displayTitle,
                style = AppTypography.Subheadline,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row {
                Text(status.label, style = AppTypography.Caption, color = statusColor)
                formatAirDate(episode.airDate)?.let {
                    Text(" • $it", style = AppTypography.Caption, color = TextMuted)
                }
            }
            if (subtitleState != null) {
                val missingCount = subtitleState.missingSubtitles.size
                Text(
                    if (missingCount > 0) "$missingCount subtitle ${if (missingCount == 1) "gap" else "gaps"}" else "Subtitles complete",
                    style = AppTypography.Caption,
                    color = if (missingCount > 0) Warning else Success
                )
            }
        }
        if (episode.hasFile) {
            SmallIconAction(Icons.Default.MoreHoriz, "Manage file for ${episode.displayTitle}", Primary, onManageFile)
        }
        if (isUpdating) {
            Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(Modifier.size(16.dp), color = Primary, strokeWidth = 2.dp)
            }
        } else {
            SmallIconAction(
                if (episode.monitored) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                if (episode.monitored) "Unmonitor episode" else "Monitor episode",
                if (episode.monitored) Primary else TextMuted,
                onToggleMonitoring
            )
        }
        if (status == EpisodeStatus.MISSING) {
            SmallIconAction(Icons.Default.Search, "Search ${episode.displayTitle}", Primary, onSearch)
        }
        if (aired) {
            SmallIconAction(Icons.Outlined.FindInPage, "Manual search ${episode.displayTitle}", Secondary, onManualSearch)
        }
        if (subtitleState != null && subtitleState.missingSubtitles.isNotEmpty()) {
            SmallIconAction(Icons.Default.Subtitles, "Download missing subtitles", Warning, onDownloadMissingSubtitles)
        }
    }
}

@Composable
private fun SmallIconAction(icon: ImageVector, description: String, tint: Color, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(36.dp)) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(18.dp))
    }
}

private fun episodeStatusVisual(status: EpisodeStatus): Pair<ImageVector, Color> = when (status) {
    EpisodeStatus.DOWNLOADED -> Icons.Default.CheckCircle to Success
    EpisodeStatus.UNAIRED -> Icons.Default.Schedule to Info
    EpisodeStatus.MISSING -> Icons.Default.ErrorOutline to Error
    EpisodeStatus.UNMONITORED -> Icons.Default.VisibilityOff to TextMuted
}

private val AIR_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

private fun formatAirDate(airDate: String?): String? = airDate?.takeIf { it.length >= 10 }?.let {
    runCatching { LocalDate.parse(it.take(10)).format(AIR_DATE_FORMATTER) }.getOrNull()
}

private fun EpisodeFile.toCardInfo() = MediaFileCardInfo(
    id = id,
    fileName = fileName,
    qualityName = qualityName,
    videoCodec = videoCodec,
    audioCodec = audioCodec,
    resolution = resolution,
    sizeText = size.formatFileSize(),
    releaseGroup = releaseGroup,
    path = path.ifBlank { relativePath },
    runTime = runTime,
    audioLanguages = audioLanguages,
    subtitles = subtitles,
    dateAdded = dateAdded,
    seasonNumber = seasonNumber
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeriesEditDialog(
    series: Series,
    qualityProfiles: List<QualityProfile>,
    rootFolders: List<RootFolder>,
    availableTags: List<MediaTag>,
    isSaving: Boolean,
    optionsError: String?,
    isLoadingOptions: Boolean,
    onRetryOptions: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (Series, Boolean) -> Unit
) {
    val typeOptions = listOf("standard" to "Standard", "daily" to "Daily", "anime" to "Anime")
    val newItemOptions = listOf("all" to "Monitor New Episodes", "none" to "Ignore New Episodes")
    val detectedRoot = series.rootFolderPath.ifBlank {
        rootFolders.firstOrNull { series.path.startsWith(it.path.trimEnd('/')) }?.path.orEmpty()
    }
    var qualityProfileId by rememberSaveable(series.id) { mutableStateOf(series.qualityProfileId) }
    var rootFolderPath by rememberSaveable(series.id, detectedRoot) { mutableStateOf(detectedRoot) }
    var seriesType by rememberSaveable(series.id) { mutableStateOf(series.seriesType) }
    var monitorNewItems by rememberSaveable(series.id) { mutableStateOf(series.monitorNewItems) }
    var monitored by rememberSaveable(series.id) { mutableStateOf(series.monitored) }
    var seasonFolder by rememberSaveable(series.id) { mutableStateOf(series.seasonFolder) }
    var selectedTags by rememberSaveable(series.id) { mutableStateOf(series.tags.toList()) }
    var qualityExpanded by remember { mutableStateOf(false) }
    var rootExpanded by remember { mutableStateOf(false) }
    var typeExpanded by remember { mutableStateOf(false) }
    var newItemsExpanded by remember { mutableStateOf(false) }
    val rootChanged = detectedRoot.isNotBlank() && rootFolderPath != detectedRoot
    var moveFiles by rememberSaveable(rootChanged) { mutableStateOf(rootChanged) }
    val profilesLoaded = qualityProfiles.isNotEmpty()

    AdaptiveAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface,
        title = { Text("Edit ${series.title}", color = TextPrimary) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(Spacing.sm)
            ) {
                EditSelectionField(
                    label = "Quality Profile",
                    value = qualityProfiles.firstOrNull { it.id == qualityProfileId }?.name
                        ?: if (profilesLoaded) "Choose profile" else "Unavailable",
                    expanded = qualityExpanded,
                    enabled = profilesLoaded,
                    onExpandedChange = { qualityExpanded = it },
                    options = qualityProfiles.map { it.id.toString() to it.name },
                    onSelected = { qualityProfileId = it.toInt(); qualityExpanded = false }
                )
                Text(
                    "The quality profile determines which releases Sonarr will download",
                    style = AppTypography.Caption,
                    color = TextMuted
                )
                EditSelectionField(
                    label = "Series Type",
                    value = typeOptions.firstOrNull { it.first == seriesType }?.second ?: seriesTypeDisplayName(seriesType),
                    expanded = typeExpanded,
                    onExpandedChange = { typeExpanded = it },
                    options = typeOptions,
                    onSelected = { seriesType = it; typeExpanded = false }
                )
                EditSelectionField(
                    label = "New Episodes",
                    value = newItemOptions.firstOrNull { it.first == monitorNewItems }?.second
                        ?: monitorNewItemsDisplayName(monitorNewItems),
                    expanded = newItemsExpanded,
                    onExpandedChange = { newItemsExpanded = it },
                    options = newItemOptions,
                    onSelected = { monitorNewItems = it; newItemsExpanded = false }
                )
                EditSelectionField(
                    label = "Root Folder",
                    value = rootFolderPath.ifBlank { if (rootFolders.isEmpty()) "Unavailable" else "Choose folder" },
                    expanded = rootExpanded,
                    enabled = rootFolders.isNotEmpty(),
                    onExpandedChange = { rootExpanded = it },
                    options = rootFolders.map { it.path to it.path },
                    onSelected = { rootFolderPath = it; rootExpanded = false }
                )
                if (rootChanged) {
                    SettingSwitchRow(
                        label = "Move existing files",
                        supportingText = "Move the series folder to the selected root",
                        checked = moveFiles,
                        onCheckedChange = { moveFiles = it }
                    )
                }
                SettingSwitchRow(
                    label = "Monitored",
                    supportingText = "When monitored, Sonarr will search for and download episodes automatically",
                    checked = monitored,
                    onCheckedChange = { monitored = it }
                )
                SettingSwitchRow(
                    label = "Season Folders",
                    supportingText = "Organize episodes into season directories",
                    checked = seasonFolder,
                    onCheckedChange = { seasonFolder = it }
                )
                if (availableTags.isNotEmpty()) {
                    Text("Tags", style = AppTypography.Headline, color = TextPrimary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        availableTags.forEach { tag ->
                            FilterChip(
                                selected = tag.id in selectedTags,
                                onClick = {
                                    selectedTags = if (tag.id in selectedTags) selectedTags - tag.id else selectedTags + tag.id
                                },
                                label = { Text(tag.label) }
                            )
                        }
                    }
                }
                if (!profilesLoaded || optionsError != null) {
                    EditOptionsUnavailableNotice(optionsError, onRetryOptions, isLoadingOptions)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        series.copy(
                            qualityProfileId = qualityProfileId,
                            rootFolderPath = rootFolderPath,
                            seriesType = seriesType,
                            monitored = monitored,
                            seasonFolder = seasonFolder,
                            monitorNewItems = monitorNewItems,
                            tags = selectedTags.sorted()
                        ),
                        moveFiles && rootChanged
                    )
                },
                enabled = !isSaving && qualityProfiles.any { it.id == qualityProfileId } && rootFolderPath.isNotBlank()
            ) { Text(if (isSaving) "Saving…" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) } }
    )
}

@Composable
private fun CommandFeedback(
    inProgress: String?,
    success: String?,
    error: String?,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = inProgress != null || success != null || error != null,
        enter = slideInVertically(initialOffsetY = { it }),
        exit = slideOutVertically(targetOffsetY = { it }),
        modifier = modifier
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(Spacing.md),
            shape = RoundedCornerShape(Radius.md),
            colors = CardDefaults.cardColors(
                containerColor = when {
                    error != null -> Error.copy(alpha = 0.9f)
                    success != null -> Success.copy(alpha = 0.9f)
                    else -> Surface
                }
            )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(Spacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    inProgress != null -> {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Primary, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(Spacing.sm))
                        Text(text = inProgress, style = AppTypography.Body, color = TextPrimary)
                    }
                    success != null -> {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(Spacing.sm))
                        Text(text = success, style = AppTypography.Body, color = TextPrimary)
                    }
                    error != null -> {
                        Icon(Icons.Default.Error, contentDescription = null, tint = TextPrimary, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(Spacing.sm))
                        Text(text = error, style = AppTypography.Body, color = TextPrimary, modifier = Modifier.weight(1f))
                        IconButton(onClick = onDismissError) {
                            Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = TextPrimary)
                        }
                    }
                }
            }
        }
    }
}

