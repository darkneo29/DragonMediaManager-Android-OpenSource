package com.example.mediamanager.ui.screens.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesomeMotion
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.TextButton
import com.example.mediamanager.ui.components.ApiKeyGuideService
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.filled.ManageSearch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.mediamanager.ui.screens.library.LibraryWarning
import com.example.mediamanager.ui.screens.library.SavedTitle
import com.example.mediamanager.ui.screens.library.SavedTitleDialog
import com.example.mediamanager.ui.screens.library.savedTitle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.data.repository.ReleaseRadarFilter
import com.example.mediamanager.domain.releaseradar.ReleaseRadar
import com.example.mediamanager.domain.releaseradar.ReleaseRadarItem
import com.example.mediamanager.ui.components.DashboardCard
import com.example.mediamanager.ui.components.DashboardDownloadsWidget
import com.example.mediamanager.ui.components.GlowingButton
import com.example.mediamanager.ui.components.GlowingButtonVariant
import com.example.mediamanager.ui.components.PlaceholderView
import com.example.mediamanager.ui.components.ReleaseRadarFilterBar
import com.example.mediamanager.ui.components.ServerHealthWidget
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.components.adaptive.AdaptivePaneRow
import com.example.mediamanager.ui.components.adaptive.AdaptiveSupportingPaneLayout
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.DividerColor
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.cardPressEffect
import com.example.mediamanager.ui.util.LocalMediaWindowState
import com.example.mediamanager.ui.util.MediaWindowPosture
import java.text.NumberFormat

/** Navigation callbacks for Home. IDs are Radarr movie IDs / Sonarr series IDs. */
data class HomeActions(
    val onMovieClick: (Int) -> Unit = {},
    val onSeriesClick: (Int) -> Unit = {},
    val onOpenMovies: () -> Unit = {},
    val onOpenTVShows: () -> Unit = {},
    val onServerClick: () -> Unit = {},
    val onDownloadsClick: () -> Unit = {},
    val onDiscoveryClick: () -> Unit = {},
    val onOperationsClick: () -> Unit = {},
    val onSettingsClick: () -> Unit = {},
    val onAssistantClick: (() -> Unit)? = null,
    val onConfigureService: (ApiKeyGuideService) -> Unit = { onSettingsClick() }
)

/**
 * Home, rebuilt to match iOS `DashboardView`: library counts, Unraid health, downloads, then the
 * Release Radar / Coming Soon / Recently Added rows. Wide and fold layouts put the library on the left
 * and the server column on the right.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    actions: HomeActions,
    initialSearch: String? = null,
    onCloseSearch: () -> Unit = {},
    libraryUpdated: Boolean = false,
    onLibraryUpdateHandled: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var saved by remember(uiState.radarrOffline, uiState.sonarrOffline) { mutableStateOf<SavedTitle?>(null) }
    saved?.let { SavedTitleDialog(it) { saved = null } }
    var assistantOpen by rememberSaveable(initialSearch) { mutableStateOf(initialSearch != null) }
    val libraryActions = actions.copy(
        onAssistantClick = if (uiState.isConfigured) ({ assistantOpen = true }) else null,
        onMovieClick = { id ->
            if (uiState.radarrOffline) saved = uiState.movies.find { it.id == id }?.savedTitle()
            else actions.onMovieClick(id)
        },
        onSeriesClick = { id ->
            if (uiState.sonarrOffline) saved = uiState.series.find { it.id == id }?.savedTitle()
            else actions.onSeriesClick(id)
        }
    )
    LaunchedEffect(libraryUpdated) {
        if (libraryUpdated) {
            viewModel.onLibraryUpdated()
            onLibraryUpdateHandled()
        }
    }

    val windowState = LocalMediaWindowState.current

    Scaffold(containerColor = Background) { padding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val layoutMode = dashboardLayoutMode(
                availableWidthDp = maxWidth.value,
                hasVerticalSeparatingFold = windowState.posture != MediaWindowPosture.FLAT
            )
            val isWide = layoutMode != DashboardLayoutMode.STACKED

            if (assistantOpen && uiState.isConfigured) {
                LibraryAssistantScreen(uiState, libraryActions, viewModel::refresh, initialSearch.orEmpty()) {
                    if (initialSearch == null) assistantOpen = false else onCloseSearch()
                }
                return@BoxWithConstraints
            }

            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.fillMaxSize()
            ) {
                val sections: @Composable () -> Unit = {
                    HomeLibrarySections(
                        state = uiState,
                        isWide = isWide,
                        actions = libraryActions,
                        onToggleFilter = viewModel::toggleFilter,
                        onShowAllFilters = viewModel::showAllFilters
                    )
                }
                when {
                    uiState.showInitialSpinner -> Column(Modifier.fillMaxSize()) {
                        HomeHeader(libraryActions, isWide, Modifier.padding(horizontal = Spacing.md))
                        AdaptiveContent(
                            modifier = Modifier.weight(1f),
                            maxWidth = 1000.dp
                        ) { contentModifier ->
                            HomeLoading(contentModifier)
                        }
                    }

                    uiState.blockingError != null && isWide -> Column(Modifier.fillMaxSize()) {
                        HomeHeader(libraryActions, isWide = true, Modifier.padding(horizontal = Spacing.lg))
                        AdaptiveSupportingPaneLayout(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            primaryWeight = 0.64f,
                            supportingWeight = 0.36f,
                            primaryPane = { paneModifier ->
                                Column(
                                    modifier = paneModifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(vertical = Spacing.md),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    PlaceholderView(
                                        icon = Icons.Filled.WifiOff,
                                        title = "Couldn't Load Library",
                                        subtitle = uiState.blockingError,
                                        actionText = "Try Again",
                                        actionIcon = Icons.Filled.Refresh,
                                        onAction = viewModel::refresh,
                                        modifier = Modifier.height(360.dp)
                                    )
                                }
                            },
                            supportingPane = { paneModifier ->
                                Column(
                                    modifier = paneModifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(Spacing.md),
                                    verticalArrangement = Arrangement.spacedBy(Spacing.lg)
                                ) {
                                    ServerOverview(actions)
                                }
                            }
                        )
                    }

                    uiState.blockingError != null -> Column(Modifier.fillMaxSize()) {
                        HomeHeader(libraryActions, isWide = false, Modifier.padding(horizontal = Spacing.md))
                        AdaptiveContent(
                            modifier = Modifier.weight(1f),
                            maxWidth = 1000.dp
                        ) { contentModifier ->
                            Column(
                                modifier = contentModifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = Spacing.xl),
                                verticalArrangement = Arrangement.spacedBy(Spacing.lg)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = Spacing.md),
                                    verticalArrangement = Arrangement.spacedBy(Spacing.lg)
                                ) {
                                    ServerOverview(actions)
                                }
                                PlaceholderView(
                                    icon = Icons.Filled.WifiOff,
                                    title = "Couldn't Load Library",
                                    subtitle = uiState.blockingError,
                                    actionText = "Try Again",
                                    actionIcon = Icons.Filled.Refresh,
                                    onAction = viewModel::refresh,
                                    modifier = Modifier.height(360.dp)
                                )
                            }
                        }
                    }

                    isWide -> Column(Modifier.fillMaxSize()) {
                        HomeHeader(libraryActions, isWide = true, Modifier.padding(horizontal = Spacing.lg))
                        AdaptiveSupportingPaneLayout(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            primaryWeight = 0.64f,
                            supportingWeight = 0.36f,
                            primaryPane = { paneModifier ->
                                Column(
                                    modifier = paneModifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(vertical = Spacing.md),
                                    verticalArrangement = Arrangement.spacedBy(Spacing.lg)
                                ) {
                                    uiState.error?.let { LibraryWarning(it, uiState.isRefreshing, viewModel::refresh) }
                                    if (uiState.isConfigured) LibraryCounts(uiState, actions, Modifier.padding(horizontal = Spacing.md))
                                    sections()
                                    Spacer(Modifier.height(Spacing.lg))
                                }
                            },
                            supportingPane = { paneModifier ->
                                Column(
                                    modifier = paneModifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(Spacing.md),
                                    verticalArrangement = Arrangement.spacedBy(Spacing.lg)
                                ) {
                                    ServerOverview(actions)
                                }
                            }
                        )
                    }

                    else -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = Spacing.xl),
                        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
                    ) {
                        HomeHeader(libraryActions, isWide = false, Modifier.padding(horizontal = Spacing.md))
                        uiState.error?.let { LibraryWarning(it, uiState.isRefreshing, viewModel::refresh) }
                        if (uiState.isConfigured) LibraryCounts(uiState, actions, Modifier.padding(horizontal = Spacing.md))
                        Column(
                            modifier = Modifier.padding(horizontal = Spacing.md),
                            verticalArrangement = Arrangement.spacedBy(Spacing.lg)
                        ) {
                            ServerOverview(actions)
                        }
                        sections()
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeLoading(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(color = Primary)
        Spacer(Modifier.height(Spacing.md))
        Text("Loading...", style = AppTypography.Subheadline, color = TextMuted)
    }
}

/** Large "Home" title with Discover search, Operations Center and Settings actions. */
@Composable
private fun HomeHeader(actions: HomeActions, isWide: Boolean, modifier: Modifier = Modifier) {
    val windowState = LocalMediaWindowState.current
    if (windowState.posture == MediaWindowPosture.BOOK) {
        AdaptivePaneRow(
            modifier = modifier
                .fillMaxWidth()
                .padding(top = Spacing.sm, bottom = Spacing.xxs)
                .height(52.dp),
            firstPane = { paneModifier ->
                Row(
                    modifier = paneModifier.padding(end = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                ) {
                    Text(
                        text = "Home",
                        style = AppTypography.LargeTitle,
                        color = TextPrimary,
                        modifier = Modifier.semantics { heading() }
                    )
                    HomeSearchPill(
                        onClick = actions.onDiscoveryClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            },
            secondPane = { paneModifier ->
                Row(
                    modifier = paneModifier,
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    actions.onAssistantClick?.let { open ->
                        IconButton(onClick = open) {
                            Icon(Icons.Filled.ManageSearch, contentDescription = "Library Assistant", tint = Secondary)
                        }
                    }
                    IconButton(onClick = actions.onOperationsClick) {
                        Icon(Icons.Outlined.NotificationsActive, contentDescription = "Operations Center", tint = TextMuted)
                    }
                    IconButton(onClick = actions.onSettingsClick) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = TextMuted)
                    }
                }
            }
        )
        return
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = Spacing.sm, bottom = Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Home",
            style = AppTypography.LargeTitle,
            color = TextPrimary,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.width(Spacing.md))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            if (isWide) {
                HomeSearchPill(
                    onClick = actions.onDiscoveryClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 480.dp)
                )
            } else {
                IconButton(onClick = actions.onDiscoveryClick) {
                    Icon(Icons.Outlined.Search, contentDescription = "Search movies and TV shows", tint = TextMuted)
                }
            }
        }
        actions.onAssistantClick?.let { open ->
            IconButton(onClick = open) {
                Icon(Icons.Filled.ManageSearch, contentDescription = "Library Assistant", tint = Secondary)
            }
        }
        IconButton(onClick = actions.onOperationsClick) {
            Icon(Icons.Outlined.NotificationsActive, contentDescription = "Operations Center", tint = TextMuted)
        }
        IconButton(onClick = actions.onSettingsClick) {
            Icon(Icons.Outlined.Settings, contentDescription = "Settings", tint = TextMuted)
        }
    }
}

@Composable
private fun HomeSearchPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(50))
            .background(CardBackground)
            .cardPressEffect(onClick = onClick)
            .padding(horizontal = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = TextMuted, modifier = Modifier.size(18.dp))
        Text(
            text = "Search movies and TV shows",
            style = AppTypography.Caption,
            color = TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LibraryCounts(state: HomeUiState, actions: HomeActions, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        LibraryCountCard(
            title = "Movies",
            count = state.movies.size.takeUnless { state.radarrUnavailable },
            configured = state.isRadarrConfigured,
            icon = Icons.Filled.Movie,
            onClick = if (state.isRadarrConfigured) actions.onOpenMovies
                else ({ actions.onConfigureService(ApiKeyGuideService.RADARR) }),
            modifier = Modifier.weight(1f)
        )
        LibraryCountCard(
            title = "TV Shows",
            count = state.series.size.takeUnless { state.sonarrUnavailable },
            configured = state.isSonarrConfigured,
            icon = Icons.Filled.Tv,
            onClick = if (state.isSonarrConfigured) actions.onOpenTVShows
                else ({ actions.onConfigureService(ApiKeyGuideService.SONARR) }),
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun LibraryCountCard(
    title: String,
    count: Int?,
    configured: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val formatted = remember(count, configured) {
        when {
            !configured -> "Set up"
            count == null -> "Unavailable"
            else -> NumberFormat.getIntegerInstance().format(count)
        }
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(Radius.md))
            .background(CardBackground)
            .cardPressEffect(onClick = onClick)
            .padding(Spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Icon(icon, contentDescription = null, tint = Secondary, modifier = Modifier.size(26.dp))
        Column {
            Text(title, style = AppTypography.Subheadline, color = TextPrimary)
            Text(formatted, style = if (count == null || !configured) AppTypography.Caption else AppTypography.Title2,
                color = if (configured) TextPrimary else Secondary)
        }
    }
}

@Composable
private fun ServerOverview(actions: HomeActions) {
    ServerHealthWidget(onTap = actions.onServerClick, showHeader = true)
    DashboardDownloadsWidget(onOpen = actions.onDownloadsClick)
}

@Composable
private fun HomeLibrarySections(
    state: HomeUiState,
    isWide: Boolean,
    actions: HomeActions,
    onToggleFilter: (ReleaseRadarFilter) -> Unit,
    onShowAllFilters: () -> Unit
) {
    val limit = if (isWide) ReleaseRadar.HOME_LIMIT_WIDE else ReleaseRadar.HOME_LIMIT
    val items = remember(state.windowEvents, state.selection, state.showLabels, state.today, limit) {
        ReleaseRadar.homeItems(state.windowEvents, state.selection, state.today, state.showLabels, limit)
    }
    val comingSoonItems = remember(state.comingSoon, isWide) {
        if (isWide) state.comingSoon.take(12) else state.comingSoon
    }
    val recentlyAddedItems = remember(state.recentlyAdded, isWide) {
        if (isWide) state.recentlyAdded.take(12) else state.recentlyAdded
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        if (!state.isConfigured) {
            NotConfiguredCard(actions)
        }
        if (ReleaseRadar.shouldShowSection(state.windowEvents, state.selection)) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SectionTitle(
                    title = "Release Radar",
                    subtitle = ReleaseRadar.subtitle(state.windowEvents, items.size, state.selection)
                )
                ReleaseRadarFilterBar(enabledFilters = state.selection.enabledFilters, onToggle = onToggleFilter)
                if (items.isEmpty()) {
                    ReleaseRadarEmptyState(
                        title = ReleaseRadar.emptyTitle(state.selection),
                        description = ReleaseRadar.emptyDescription(state.selection),
                        showResetButton = state.selection.hasCustomFilters,
                        onShowAllFilters = onShowAllFilters
                    )
                } else {
                    PosterRow(items = items, isWide = isWide, key = { it.event.key }, contentType = "release_radar") { item ->
                        ReleaseRadarCard(item, actions)
                    }
                }
            }
        }
        if (comingSoonItems.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SectionTitle("Coming Soon", "Upcoming releases")
                PosterRow(items = comingSoonItems, isWide = isWide, key = { it.key }, contentType = "coming_soon") { card ->
                    LibraryPosterCard(card, actions)
                }
            }
        }
        if (recentlyAddedItems.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SectionTitle("Recently Added", "Latest in your library")
                PosterRow(items = recentlyAddedItems, isWide = isWide, key = { it.key }, contentType = "recently_added") { card ->
                    LibraryPosterCard(card, actions)
                }
            }
        }
    }
}

@Composable
private fun ReleaseRadarCard(item: ReleaseRadarItem, actions: HomeActions) {
    val event = item.event
    DashboardCard(
        title = event.title,
        subtitle = item.subtitle,
        posterUrl = event.posterUrl,
        badgeText = item.badgeText,
        placeholderIcon = if (event.isMovie) Icons.Filled.Movie else Icons.Filled.Tv,
        onClick = { if (event.isMovie) actions.onMovieClick(event.sourceId) else actions.onSeriesClick(event.sourceId) }
    )
}

@Composable
private fun LibraryPosterCard(card: ReleaseRadar.LibraryCard, actions: HomeActions) {
    DashboardCard(
        title = card.title,
        subtitle = card.subtitle,
        posterUrl = card.posterUrl,
        badgeText = if (card.isMovie) "Movie" else "TV",
        placeholderIcon = if (card.isMovie) Icons.Filled.Movie else Icons.Filled.Tv,
        onClick = { if (card.isMovie) actions.onMovieClick(card.id) else actions.onSeriesClick(card.id) }
    )
}

/** Horizontal scroller on phones; wrapping poster grid on wide panes (iOS iPad grid). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> PosterRow(
    items: List<T>,
    isWide: Boolean,
    key: (T) -> Any,
    contentType: String,
    content: @Composable (T) -> Unit
) {
    if (isWide) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            items.forEach { content(it) }
        }
    } else {
        LazyRow(
            contentPadding = PaddingValues(horizontal = Spacing.md),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md)
        ) {
            items(items, key = key, contentType = { contentType }) { content(it) }
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Column(
        modifier = Modifier.padding(horizontal = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(title, style = AppTypography.Title2, color = TextPrimary, modifier = Modifier.semantics { heading() })
        Text(subtitle, style = AppTypography.Caption, color = TextMuted)
    }
}

@Composable
private fun ReleaseRadarEmptyState(
    title: String,
    description: String,
    showResetButton: Boolean,
    onShowAllFilters: () -> Unit
) {
    Column(
        modifier = Modifier
            .padding(horizontal = Spacing.md)
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(CardBackground)
            .border(BorderStroke(1.dp, DividerColor), RoundedCornerShape(Radius.md))
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Icon(Icons.Filled.AutoAwesomeMotion, contentDescription = null, tint = Secondary, modifier = Modifier.size(20.dp))
            Text(title, style = AppTypography.Headline, color = TextPrimary)
        }
        Text(description, style = AppTypography.Subheadline, color = TextSecondary)
        if (showResetButton) {
            GlowingButton(
                text = "Show All Filters",
                onClick = onShowAllFilters,
                icon = Icons.Filled.FilterList,
                variant = GlowingButtonVariant.Secondary,
                fillMaxWidth = false
            )
        }
    }
}

@Composable
private fun NotConfiguredCard(actions: HomeActions) {
    Column(
        modifier = Modifier
            .padding(horizontal = Spacing.md)
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.md))
            .background(CardBackground)
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Icon(Icons.Outlined.VideoLibrary, contentDescription = null, tint = Secondary, modifier = Modifier.size(20.dp))
            Text("Connect your first service", style = AppTypography.Headline, color = TextPrimary)
        }
        Text(
            "Choose a library to see upcoming releases and recently added titles.",
            style = AppTypography.Subheadline,
            color = TextSecondary
        )
        GlowingButton(text = "Movies · Radarr", onClick = { actions.onConfigureService(ApiKeyGuideService.RADARR) }, icon = Icons.Filled.Movie)
        GlowingButton(text = "TV Shows · Sonarr", onClick = { actions.onConfigureService(ApiKeyGuideService.SONARR) }, icon = Icons.Filled.Tv)
        TextButton(onClick = actions.onSettingsClick) { Text("All services and backup restore", color = Secondary) }
    }
}
