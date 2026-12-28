package com.example.mediamanager.ui.screens.tv

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import com.example.mediamanager.ui.screens.library.LibraryWarning
import com.example.mediamanager.ui.screens.library.SavedTitleDialog
import com.example.mediamanager.ui.screens.library.savedTitle
import com.example.mediamanager.ui.screens.library.SavedTitle
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import com.example.mediamanager.domain.model.Series
import com.example.mediamanager.ui.components.NotConfiguredPlaceholder
import com.example.mediamanager.ui.components.PlaceholderView
import com.example.mediamanager.ui.components.tv.TvBookshelfCard
import com.example.mediamanager.ui.components.tv.TvLayout
import com.example.mediamanager.ui.screens.sonarr.SonarrViewModel
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.Surface as SurfaceColor
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.Warning
import com.example.mediamanager.util.formatFileSize

/**
 * TV-optimized TV Shows screen with focus-based navigation.
 * Uses TvLazyVerticalGrid for grid layout with D-pad support.
 */
@Composable
fun TvShowsScreen(
    onSettingsClick: () -> Unit = {},
    onSeriesClick: (Int) -> Unit,
    onAddSeriesClick: () -> Unit,
    libraryUpdated: Boolean = false,
    onLibraryUpdateHandled: () -> Unit = {},
    viewModel: SonarrViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var saved by remember(uiState.isOffline) { mutableStateOf<SavedTitle?>(null) }
    saved?.let { SavedTitleDialog(it) { saved = null } }

    LaunchedEffect(libraryUpdated) {
        if (libraryUpdated) {
            viewModel.refresh()
            onLibraryUpdateHandled()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
    ) {
        if (!uiState.isConfigured) {
            NotConfiguredPlaceholder(
                onConfigureClick = onSettingsClick,
                serviceName = "Sonarr",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Header with title and add button
            TvShowsHeader(
                onAddClick = if (uiState.isOffline) null else onAddSeriesClick,
                searchQuery = uiState.searchQuery,
                onSearchQueryChange = viewModel::onSearchQueryChange,
                totalCount = uiState.series.size,
                filteredCount = uiState.filteredSeries.size,
                completeCount = uiState.series.count {
                    it.episodeCount > 0 && it.episodeFileCount >= it.episodeCount
                },
                missingSubtitleCount = if (uiState.isBazarrConfigured) {
                    uiState.seriesWithMissingSubtitles.size
                } else {
                    0
                }
            )

            uiState.error?.takeIf { uiState.series.isNotEmpty() }?.let { message ->
                LibraryWarning(message, uiState.isLoading, viewModel::refresh)
            }
            when {
                (uiState.isLoading || uiState.isFiltering) && uiState.series.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Primary)
                    }
                }
                uiState.error != null && uiState.series.isEmpty() -> {
                    PlaceholderView(
                        icon = Icons.Default.Tv,
                        title = "Error loading TV shows",
                        subtitle = uiState.error,
                        actionText = "Retry",
                        onAction = viewModel::refresh,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                uiState.filteredSeries.isEmpty() -> {
                    PlaceholderView(
                        icon = Icons.Default.Tv,
                        title = if (uiState.searchQuery.isNotBlank())
                            "No shows match your search"
                        else
                            "No TV shows found",
                        subtitle = if (uiState.searchQuery.isNotBlank())
                            "Try a different search term"
                        else
                            "Select + to add your first show",
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(TvLayout.libraryGridMinWidth()),
                        contentPadding = PaddingValues(24.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(uiState.filteredSeries, key = { it.id }) { series ->
                            TvBookshelfCard(
                                title = series.title,
                                subtitle = buildSeriesSubtitle(series),
                                posterUrl = series.posterUrl,
                                statusLabel = series.statusLabel(),
                                statusColor = getStatusColor(series),
                                subtitleWarning = uiState.isBazarrConfigured &&
                                        uiState.seriesWithMissingSubtitles.contains(series.id),
                                onClick = {
                                    if (uiState.isOffline) saved = series.savedTitle()
                                    else onSeriesClick(series.id)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvShowsHeader(
    onAddClick: (() -> Unit)?,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    totalCount: Int,
    filteredCount: Int,
    completeCount: Int,
    missingSubtitleCount: Int
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        // Title row with Add button
        androidx.compose.foundation.layout.Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TV Shows",
                fontSize = 32.sp,
                color = TextPrimary
            )

            // TV-optimized Add button
            if (onAddClick != null) Surface(
                onClick = onAddClick,
                shape = ClickableSurfaceDefaults.shape(
                    shape = RoundedCornerShape(12.dp)
                ),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = Primary,
                    focusedContainerColor = Primary
                ),
                border = ClickableSurfaceDefaults.border(
                    focusedBorder = androidx.tv.material3.Border(
                        border = androidx.compose.foundation.BorderStroke(2.dp, Secondary),
                        shape = RoundedCornerShape(12.dp)
                    )
                ),
                scale = ClickableSurfaceDefaults.scale(
                    focusedScale = 1.1f
                )
            ) {
                androidx.compose.foundation.layout.Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add TV Show",
                        tint = TextPrimary
                    )
                    Text(
                        text = "Add Show",
                        fontSize = 16.sp,
                        color = TextPrimary
                    )
                }
            }
        }

        val countText = if (searchQuery.isBlank()) {
            "$totalCount shows • $completeCount complete" +
                    if (missingSubtitleCount > 0) " • $missingSubtitleCount need subtitles" else ""
        } else {
            "$filteredCount of $totalCount shows"
        }

        Text(
            text = countText,
            fontSize = 15.sp,
            color = TextMuted,
            modifier = Modifier.padding(top = 6.dp)
        )

        androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(8.dp))

        // Search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text(
                    text = "Search TV shows...",
                    fontSize = 16.sp,
                    color = TextMuted
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Default.Search,
                    contentDescription = null,
                    tint = TextMuted
                )
            },
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(
                fontSize = 16.sp,
                color = TextPrimary
            ),
            shape = RoundedCornerShape(Radius.md),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SurfaceColor,
                unfocusedContainerColor = SurfaceColor,
                focusedBorderColor = Primary,
                unfocusedBorderColor = CardBackground,
                cursorColor = Secondary
            )
        )
    }
}

private fun buildSeriesSubtitle(series: Series): String {
    val parts = mutableListOf<String>()
    if (series.year > 0) parts.add(series.year.toString())
    if (series.network.isNotBlank()) parts.add(series.network)
    if (series.seasons.isNotEmpty()) {
        val seasonCount = series.seasons.size
        parts.add("$seasonCount season${if (seasonCount > 1) "s" else ""}")
    }
    if (series.episodeCount > 0) {
        parts.add("${series.episodeFileCount}/${series.episodeCount} episodes")
    }
    if (series.sizeOnDisk > 0) parts.add(series.sizeOnDisk.formatFileSize())
    return parts.ifEmpty { listOf(series.status.replaceFirstChar { it.titlecase() }) }
        .joinToString(" • ")
}

private fun Series.statusLabel(): String {
    return when {
        !monitored -> "Unmonitored"
        episodeCount > 0 && episodeFileCount >= episodeCount -> "Complete"
        episodeFileCount > 0 -> "Partial"
        else -> "Missing"
    }
}

private fun getStatusColor(series: Series): androidx.compose.ui.graphics.Color {
    return when {
        !series.monitored -> TextMuted
        series.episodeFileCount >= series.episodeCount && series.episodeCount > 0 -> Success
        series.episodeFileCount > 0 -> Warning  // Partially downloaded
        else -> Warning
    }
}
