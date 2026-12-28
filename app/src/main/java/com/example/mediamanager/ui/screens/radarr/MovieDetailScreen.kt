package com.example.mediamanager.ui.screens.radarr

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.mediamanager.domain.library.MediaFileTarget
import com.example.mediamanager.domain.library.metadataLine
import com.example.mediamanager.domain.library.minimumAvailabilityDisplayName
import com.example.mediamanager.domain.model.MediaTag
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.domain.model.MovieFile
import com.example.mediamanager.domain.model.MovieHistoryRecord
import com.example.mediamanager.domain.model.QualityProfile
import com.example.mediamanager.domain.model.RootFolder
import com.example.mediamanager.domain.model.fileName
import com.example.mediamanager.ui.components.GradientBorderCard
import com.example.mediamanager.ui.components.LocalToastState
import com.example.mediamanager.ui.components.MetaPill
import com.example.mediamanager.ui.components.PlaceholderView
import com.example.mediamanager.ui.components.PosterStatusCapsule
import com.example.mediamanager.ui.components.ToastStyle
import com.example.mediamanager.ui.components.rememberPosterImageRequest
import com.example.mediamanager.ui.components.adaptive.AdaptiveAlertDialog
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.components.adaptive.AdaptiveDetailPaneRow
import com.example.mediamanager.ui.components.adaptive.AdaptiveDropdownMenu
import com.example.mediamanager.ui.components.adaptive.AdaptiveExposedDropdownMenu
import com.example.mediamanager.ui.screens.library.DetailActionCapsules
import com.example.mediamanager.ui.screens.library.DetailPrimaryButtons
import com.example.mediamanager.ui.screens.library.DetailSection
import com.example.mediamanager.ui.screens.library.DetailTitleBlock
import com.example.mediamanager.ui.screens.library.EditOptionsUnavailableNotice
import com.example.mediamanager.ui.screens.library.ManagementInfoRow
import com.example.mediamanager.ui.screens.library.ManualSearchButton
import com.example.mediamanager.ui.screens.library.MediaDetailHeader
import com.example.mediamanager.ui.screens.library.MediaFileCard
import com.example.mediamanager.ui.screens.library.MediaFileCardInfo
import com.example.mediamanager.ui.screens.library.MediaFileManagementSheet
import com.example.mediamanager.ui.screens.library.NoFileCard
import com.example.mediamanager.ui.screens.library.ReleaseSearchSheet
import com.example.mediamanager.ui.screens.library.RemoveMediaDialog
import com.example.mediamanager.ui.theme.AdaptiveDimensions
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.Error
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
import com.example.mediamanager.util.formatReleaseDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovieDetailScreen(
    movieId: Int,
    onBackClick: () -> Unit,
    onDeleted: (() -> Unit)? = null,
    forceVerticalLayout: Boolean = false,
    viewModel: MovieDetailViewModel = hiltViewModel(key = "movie-detail-$movieId")
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isFollowing by viewModel.isFollowing.collectAsStateWithLifecycle()
    val releaseSearch by viewModel.releaseSearch.state.collectAsStateWithLifecycle()
    var showRemoveDialog by rememberSaveable(movieId) { mutableStateOf(false) }
    var showEditDialog by rememberSaveable(movieId) { mutableStateOf(false) }
    var showMenu by remember(movieId) { mutableStateOf(false) }
    var fileTarget by remember(movieId) { mutableStateOf<MediaFileTarget?>(null) }
    val context = LocalContext.current
    val toast = LocalToastState.current
    val isTvDevice = LocalIsTvDevice.current

    val windowSizeClass = LocalWindowSizeClass.current
    val useHorizontalLayout = !forceVerticalLayout && AdaptiveDimensions.useHorizontalDetailLayout(windowSizeClass)
    val posterWidth = AdaptiveDimensions.detailPosterWidth(windowSizeClass)
    val horizontalPadding = AdaptiveDimensions.contentHorizontalPadding(windowSizeClass)

    LaunchedEffect(movieId) { viewModel.loadMovie(movieId) }

    LaunchedEffect(movieId, uiState.isDeleted) {
        if (uiState.isDeleted) {
            viewModel.consumeDeleted()
            onDeleted?.invoke() ?: onBackClick()
        }
    }
    LaunchedEffect(uiState.actionMessage) {
        uiState.actionMessage?.let {
            toast.show(it, ToastStyle.Success)
            viewModel.clearActionMessage()
        }
    }
    LaunchedEffect(uiState.error, uiState.movie) {
        if (uiState.movie != null) {
            uiState.error?.let {
                toast.show(it, ToastStyle.Error)
                viewModel.clearError()
            }
        }
    }

    val openTrailer: () -> Unit = {
        viewModel.trailerUrlOrSearch()?.let { url ->
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        }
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
                    if (uiState.movie != null) {
                        Box {
                            IconButton(onClick = { showMenu = true }, enabled = !uiState.isRunningCommand) {
                                if (uiState.isRunningCommand) {
                                    CircularProgressIndicator(Modifier.size(20.dp), color = Primary, strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Default.MoreVert, contentDescription = "More actions", tint = TextPrimary)
                                }
                            }
                            AdaptiveDropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Edit Movie") },
                                    leadingIcon = { Icon(Icons.Default.Edit, null) },
                                    onClick = { showMenu = false; showEditDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Refresh & Scan") },
                                    leadingIcon = { Icon(Icons.Default.Refresh, null) },
                                    onClick = { showMenu = false; viewModel.refreshMovie() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Rename Files") },
                                    leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, null) },
                                    onClick = { showMenu = false; viewModel.renameFiles() }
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
            val movie = uiState.movie
            when {
                uiState.isLoading && movie == null ->
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center), color = Primary)
                uiState.error != null && movie == null -> PlaceholderView(
                    icon = Icons.Default.Movie,
                    title = "Error loading movie",
                    subtitle = uiState.error,
                    actionText = "Retry",
                    onAction = { viewModel.loadMovie(movieId, forceRefresh = true) },
                    modifier = Modifier.fillMaxSize()
                )
                movie != null -> PullToRefreshBox(
                    isRefreshing = uiState.isLoading,
                    onRefresh = viewModel::refreshAll,
                    modifier = Modifier.fillMaxSize()
                ) {
                    val content: @Composable (Boolean) -> Unit = { showHero ->
                        MovieDetailContent(
                            movie = movie,
                            uiState = uiState,
                            isFollowing = isFollowing,
                            showHero = showHero,
                            showBazarr = !isTvDevice,
                            viewModel = viewModel,
                            onTrailer = openTrailer,
                            onOpenUrl = { url -> runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } },
                            onManageFile = { file ->
                                fileTarget = MediaFileTarget(
                                    kind = MediaFileTarget.Kind.MOVIE,
                                    libraryId = movie.id,
                                    id = file.id,
                                    title = movie.title,
                                    fileName = file.fileName
                                )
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
                                        url = movie.posterUrl,
                                        widthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1),
                                        heightPx = with(density) { maxHeight.roundToPx() }.coerceAtLeast(1)
                                    )
                                    if (posterRequest != null) {
                                        AsyncImage(
                                            model = posterRequest,
                                            contentDescription = movie.title,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    } else {
                                        Icon(
                                            Icons.Default.Movie,
                                            contentDescription = null,
                                            tint = TextMuted,
                                            modifier = Modifier.size(64.dp).align(Alignment.Center)
                                        )
                                    }
                                    PosterStatusCapsule(
                                        status = movie.posterStatus(null),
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
        }
    }

    val movie = uiState.movie
    if (showEditDialog && movie != null) {
        MovieEditDialog(
            movie = movie,
            qualityProfiles = uiState.qualityProfiles,
            rootFolders = uiState.rootFolders,
            availableTags = uiState.tags,
            isSaving = uiState.isSaving,
            optionsError = uiState.editOptionsError,
            isLoadingOptions = uiState.isLoadingEditOptions,
            onRetryOptions = viewModel::retryEditOptions,
            onDismiss = { showEditDialog = false },
            onSave = { updatedMovie, moveFiles ->
                showEditDialog = false
                viewModel.saveMovieEdits(updatedMovie, moveFiles)
            }
        )
    }

    if (showRemoveDialog && movie != null) {
        RemoveMediaDialog(
            title = movie.title,
            serviceName = "Radarr",
            onDismiss = { showRemoveDialog = false },
            onConfirm = { deleteFiles, exclude ->
                showRemoveDialog = false
                viewModel.deleteMovie(deleteFiles, exclude)
            }
        )
    }

    fileTarget?.let { target ->
        MediaFileManagementSheet(
            target = target,
            onDismiss = { fileTarget = null },
            onFileDeleted = { viewModel.onFileDeleted(target.id) },
            onManualSearchMovie = {
                fileTarget = null
                viewModel.openManualSearch()
            },
            onManualSearchEpisode = {}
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
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MovieDetailContent(
    movie: Movie,
    uiState: MovieDetailUiState,
    isFollowing: Boolean,
    showHero: Boolean,
    showBazarr: Boolean,
    viewModel: MovieDetailViewModel,
    onTrailer: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onManageFile: (MovieFile) -> Unit,
    onEdit: () -> Unit,
    onRemove: () -> Unit
) {
    val status = movie.posterStatus(null)
    if (showHero) {
        MediaDetailHeader(
            title = movie.title,
            metadataLine = movie.metadataLine(),
            backdropUrl = movie.fanartUrl,
            posterUrl = movie.posterUrl,
            status = status,
            monitored = movie.monitored
        )
    } else {
        DetailTitleBlock(
            title = movie.title,
            metadataLine = movie.metadataLine(),
            status = status,
            monitored = movie.monitored,
            modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs)
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
    ) {
        DetailActionCapsules(
            isSearching = uiState.isSearching,
            onSearch = viewModel::searchMovie,
            isLoadingTrailer = uiState.isLoadingTrailer,
            onTrailer = onTrailer,
            searchHint = "Asks Radarr to search indexers for this movie"
        )

        DetailSection("Overview") {
            Text(movie.overview.ifBlank { "No overview available." }, style = AppTypography.Body, color = TextSecondary)
        }

        DetailSection("Management") {
            val location = movie.rootFolderPath.ifBlank { movie.path }
            if (location.isNotBlank()) ManagementInfoRow("Location", location, Icons.Default.Folder)
            ManagementInfoRow("Minimum Availability", minimumAvailabilityDisplayName(movie.minimumAvailability), Icons.Default.CalendarMonth)
            uiState.qualityProfiles.firstOrNull { it.id == movie.qualityProfileId }?.let {
                ManagementInfoRow("Quality Profile", it.name, Icons.Default.Tune)
            }
            tagLabels(movie.tags, uiState.tags)?.let { ManagementInfoRow("Tags", it, Icons.Default.Label) }
        }

        DetailSection("Files") {
            when {
                uiState.isLoadingFiles && uiState.movieFiles.isEmpty() -> Row(
                    Modifier.fillMaxWidth().padding(vertical = Spacing.md),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(Modifier.size(18.dp), color = Primary, strokeWidth = 2.dp)
                    Spacer(Modifier.width(Spacing.xs))
                    Text("Loading files...", style = AppTypography.Caption, color = TextMuted)
                }
                uiState.filesError != null -> {
                    Text(uiState.filesError, style = AppTypography.Caption, color = Error)
                    TextButton(onClick = { viewModel.loadFiles(forceRefresh = true) }) {
                        Text("Retry Loading Files", color = Primary)
                    }
                }
                uiState.movieFiles.isEmpty() -> NoFileCard(
                    message = "No movie file is available. Search for a copy or check monitoring in Edit Movie.",
                    isSearching = uiState.isSearching,
                    onSearch = viewModel::searchMovie,
                    onManualSearch = viewModel::openManualSearch
                )
                else -> {
                    uiState.movieFiles.forEach { file ->
                        MediaFileCard(info = file.toCardInfo(), onManage = { onManageFile(file) })
                    }
                    ManualSearchButton(onClick = viewModel::openManualSearch)
                }
            }
        }

        if (showBazarr && uiState.isBazarrConfigured) {
            DetailSection("Subtitles") {
                GradientBorderCard(cornerRadius = Radius.md, contentPadding = PaddingValues(Spacing.md)) {
                    if (uiState.isLoadingSubtitles) {
                        CircularProgressIndicator(Modifier.size(20.dp), color = Primary, strokeWidth = 2.dp)
                    } else {
                        val state = uiState.subtitleState
                        val missing = state?.missingSubtitles.orEmpty()
                        Text("Available: ${state?.subtitles?.size ?: 0}", style = AppTypography.Caption, color = TextSecondary)
                        Text("Missing: ${missing.size}", style = AppTypography.Caption, color = if (missing.isNotEmpty()) Warning else Success)
                        if (missing.isNotEmpty()) {
                            Text(
                                missing.joinToString(", ") { subtitle ->
                                    buildString {
                                        append(subtitle.name)
                                        if (subtitle.forced) append(" (Forced)")
                                        if (subtitle.hi) append(" (HI)")
                                    }
                                },
                                style = AppTypography.Caption,
                                color = TextMuted
                            )
                        }
                    }
                    Spacer(Modifier.height(Spacing.xs))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        TextButton(onClick = viewModel::searchMissingSubtitles) {
                            Icon(Icons.Default.Search, null, tint = Primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(Spacing.xxs))
                            Text("Search", color = Primary)
                        }
                        TextButton(
                            onClick = viewModel::downloadMissingSubtitles,
                            enabled = !uiState.subtitleState?.missingSubtitles.isNullOrEmpty()
                        ) {
                            Icon(Icons.Default.CloudDownload, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(Spacing.xxs))
                            Text("Download Missing")
                        }
                        TextButton(onClick = { viewModel.loadSubtitleState(forceRefresh = true) }) {
                            Icon(Icons.Default.Refresh, null, tint = Secondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(Spacing.xxs))
                            Text("Refresh", color = Secondary)
                        }
                    }
                }
            }
        }

        MovieHistorySection(uiState.history, uiState.isLoadingHistory)

        DetailSection("Details") {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                movie.genres.forEach { MetaPill(text = it) }
                if (movie.studio.isNotBlank()) MetaPill(text = movie.studio)
                movie.inCinemas.formatReleaseDate()?.let { MetaPill(text = "Theatre: $it") }
                movie.digitalRelease.formatReleaseDate()?.let { MetaPill(text = "Digital: $it") }
                movie.physicalRelease.formatReleaseDate()?.let { MetaPill(text = "Physical: $it") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                movie.imdbId?.takeIf { it.isNotBlank() }?.let { imdb ->
                    TextButton(onClick = { onOpenUrl("https://www.imdb.com/title/$imdb") }) {
                        Text("IMDb", color = Secondary)
                        Spacer(Modifier.width(Spacing.xxs))
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = Secondary, modifier = Modifier.size(14.dp))
                    }
                }
                if (movie.tmdbId > 0) {
                    TextButton(onClick = { onOpenUrl("https://www.themoviedb.org/movie/${movie.tmdbId}") }) {
                        Text("TMDB", color = Secondary)
                        Spacer(Modifier.width(Spacing.xxs))
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = Secondary, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        DetailPrimaryButtons(
            isFollowing = isFollowing,
            onToggleFollow = viewModel::toggleFollow,
            editLabel = "Edit Movie",
            onEdit = onEdit,
            removeLabel = "Remove Movie",
            onRemove = onRemove,
            isRemoving = uiState.isDeleting,
            modifier = Modifier.padding(top = Spacing.xs)
        )
        Spacer(Modifier.height(Spacing.xl))
    }
}

private fun MovieFile.toCardInfo() = MediaFileCardInfo(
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
    dateAdded = dateAdded
)

/** Tag labels, falling back to "#id" while tags are unknown. */
internal fun tagLabels(tagIds: List<Int>, tags: List<MediaTag>): String? {
    if (tagIds.isEmpty()) return null
    if (tags.isEmpty()) return tagIds.joinToString(", ") { "#$it" }
    return tags.filter { it.id in tagIds }.map { it.label }.ifEmpty { null }?.joinToString(", ")
}

@Composable
private fun MovieHistorySection(history: List<MovieHistoryRecord>, isLoading: Boolean) {
    if (!isLoading && history.isEmpty()) return
    DetailSection("Recent Activity") {
        if (isLoading && history.isEmpty()) {
            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Primary)
        } else {
            history.take(10).forEach { record ->
                GradientBorderCard(cornerRadius = Radius.md, contentPadding = PaddingValues(Spacing.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.History, contentDescription = null, tint = Secondary)
                        Spacer(modifier = Modifier.width(Spacing.sm))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(record.eventType.replaceFirstChar { it.uppercase() }, style = AppTypography.Headline, color = TextPrimary)
                            Text(
                                listOf(record.quality, record.releaseGroup.orEmpty()).filter { it.isNotBlank() }.joinToString(" • "),
                                style = AppTypography.Caption,
                                color = TextSecondary
                            )
                        }
                        Text(record.date.take(16).replace('T', ' '), style = AppTypography.Caption, color = TextMuted)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun MovieEditDialog(
    movie: Movie,
    qualityProfiles: List<QualityProfile>,
    rootFolders: List<RootFolder>,
    availableTags: List<MediaTag>,
    isSaving: Boolean,
    optionsError: String?,
    isLoadingOptions: Boolean,
    onRetryOptions: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (Movie, Boolean) -> Unit
) {
    val availabilityOptions = listOf(
        "announced" to "Announced",
        "inCinemas" to "In Cinemas",
        "released" to "Released"
    )
    val detectedRoot = movie.rootFolderPath.ifBlank {
        rootFolders.firstOrNull { movie.path.startsWith(it.path.trimEnd('/')) }?.path.orEmpty()
    }
    var qualityProfileId by rememberSaveable(movie.id) { mutableStateOf(movie.qualityProfileId) }
    var rootFolderPath by rememberSaveable(movie.id, detectedRoot) { mutableStateOf(detectedRoot) }
    var availability by rememberSaveable(movie.id) { mutableStateOf(movie.minimumAvailability) }
    var monitored by rememberSaveable(movie.id) { mutableStateOf(movie.monitored) }
    var selectedTags by rememberSaveable(movie.id) { mutableStateOf(movie.tags.toList()) }
    var qualityExpanded by remember { mutableStateOf(false) }
    var rootExpanded by remember { mutableStateOf(false) }
    var availabilityExpanded by remember { mutableStateOf(false) }
    val rootChanged = detectedRoot.isNotBlank() && rootFolderPath != detectedRoot
    var moveFiles by rememberSaveable(rootChanged) { mutableStateOf(rootChanged) }
    val profilesLoaded = qualityProfiles.isNotEmpty()

    AdaptiveAlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface,
        title = { Text("Edit ${movie.title}", color = TextPrimary) },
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
                    "The quality profile determines which releases Radarr will download",
                    style = AppTypography.Caption,
                    color = TextMuted
                )
                EditSelectionField(
                    label = "Minimum Availability",
                    value = availabilityOptions.firstOrNull { it.first == availability }?.second
                        ?: minimumAvailabilityDisplayName(availability),
                    expanded = availabilityExpanded,
                    onExpandedChange = { availabilityExpanded = it },
                    options = availabilityOptions,
                    onSelected = { availability = it; availabilityExpanded = false }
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
                        supportingText = "Otherwise only Radarr's path is updated",
                        checked = moveFiles,
                        onCheckedChange = { moveFiles = it }
                    )
                }
                SettingSwitchRow(
                    label = "Monitored",
                    supportingText = "When monitored, Radarr will search for and download this movie automatically",
                    checked = monitored,
                    onCheckedChange = { monitored = it }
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
                        movie.copy(
                            qualityProfileId = qualityProfileId,
                            rootFolderPath = rootFolderPath,
                            minimumAvailability = availability,
                            monitored = monitored,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditSelectionField(
    label: String,
    value: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    options: List<Pair<String, String>>,
    onSelected: (String) -> Unit,
    enabled: Boolean = true
) {
    ExposedDropdownMenuBox(expanded = expanded && enabled, onExpandedChange = { if (enabled) onExpandedChange(it) }) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
        )
        AdaptiveExposedDropdownMenu(expanded = expanded && enabled, onDismissRequest = { onExpandedChange(false) }) {
            options.forEach { (key, display) ->
                DropdownMenuItem(text = { Text(display) }, onClick = { onSelected(key) })
            }
        }
    }
}

@Composable
internal fun SettingSwitchRow(
    label: String,
    supportingText: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = AppTypography.Body, color = TextPrimary)
            Text(supportingText, style = AppTypography.Caption, color = TextSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
