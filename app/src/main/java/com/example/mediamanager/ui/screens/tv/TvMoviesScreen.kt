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
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Search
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
import com.example.mediamanager.domain.model.Movie
import com.example.mediamanager.ui.components.NotConfiguredPlaceholder
import com.example.mediamanager.ui.components.PlaceholderView
import com.example.mediamanager.ui.components.tv.TvBookshelfCard
import com.example.mediamanager.ui.components.tv.TvLayout
import com.example.mediamanager.ui.screens.radarr.RadarrViewModel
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
 * TV-optimized Movies screen with focus-based navigation.
 * Uses TvLazyVerticalGrid for grid layout with D-pad support.
 */
@Composable
fun TvMoviesScreen(
    onSettingsClick: () -> Unit = {},
    onMovieClick: (Int) -> Unit,
    onAddMovieClick: () -> Unit,
    libraryUpdated: Boolean = false,
    onLibraryUpdateHandled: () -> Unit = {},
    viewModel: RadarrViewModel = hiltViewModel()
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
                serviceName = "Radarr",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Header with title and add button
            TvMoviesHeader(
                onAddClick = if (uiState.isOffline) null else onAddMovieClick,
                searchQuery = uiState.searchQuery,
                onSearchQueryChange = viewModel::onSearchQueryChange,
                totalCount = uiState.movies.size,
                filteredCount = uiState.filteredMovies.size,
                downloadedCount = uiState.movies.count { it.hasFile },
                missingSubtitleCount = if (uiState.isBazarrConfigured) {
                    uiState.moviesWithMissingSubtitles.size
                } else {
                    0
                }
            )

            uiState.error?.takeIf { uiState.movies.isNotEmpty() }?.let { message ->
                LibraryWarning(message, uiState.isLoading, viewModel::refresh)
            }
            when {
                (uiState.isLoading || uiState.isFiltering) && uiState.movies.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Primary)
                    }
                }
                uiState.error != null && uiState.movies.isEmpty() -> {
                    PlaceholderView(
                        icon = Icons.Default.Movie,
                        title = "Error loading movies",
                        subtitle = uiState.error,
                        actionText = "Retry",
                        onAction = viewModel::refresh,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                uiState.filteredMovies.isEmpty() -> {
                    PlaceholderView(
                        icon = Icons.Default.Movie,
                        title = if (uiState.searchQuery.isNotBlank())
                            "No movies match your search"
                        else
                            "No movies found",
                        subtitle = if (uiState.searchQuery.isNotBlank())
                            "Try a different search term"
                        else
                            "Select + to add your first movie",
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
                        items(uiState.filteredMovies, key = { it.id }) { movie ->
                            TvBookshelfCard(
                                title = movie.title,
                                subtitle = buildMovieSubtitle(movie),
                                posterUrl = movie.posterUrl,
                                statusLabel = movie.statusLabel(),
                                statusColor = getStatusColor(movie),
                                subtitleWarning = uiState.isBazarrConfigured &&
                                        uiState.moviesWithMissingSubtitles.contains(movie.id),
                                onClick = {
                                    if (uiState.isOffline) saved = movie.savedTitle()
                                    else onMovieClick(movie.id)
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
private fun TvMoviesHeader(
    onAddClick: (() -> Unit)?,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    totalCount: Int,
    filteredCount: Int,
    downloadedCount: Int,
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
                text = "Movies",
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
                        contentDescription = "Add Movie",
                        tint = TextPrimary
                    )
                    Text(
                        text = "Add Movie",
                        fontSize = 16.sp,
                        color = TextPrimary
                    )
                }
            }
        }

        val countText = if (searchQuery.isBlank()) {
            "$totalCount movies • $downloadedCount downloaded" +
                    if (missingSubtitleCount > 0) " • $missingSubtitleCount need subtitles" else ""
        } else {
            "$filteredCount of $totalCount movies"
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
                    text = "Search movies...",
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

private fun buildMovieSubtitle(movie: Movie): String {
    val parts = mutableListOf<String>()
    if (movie.year > 0) parts.add(movie.year.toString())
    if (movie.runtime > 0) parts.add("${movie.runtime} min")
    if (movie.sizeOnDisk > 0) parts.add(movie.sizeOnDisk.formatFileSize())
    return parts.ifEmpty { listOf(movie.status.replaceFirstChar { it.titlecase() }) }
        .joinToString(" • ")
}

private fun Movie.statusLabel(): String {
    return when {
        !monitored -> "Unmonitored"
        hasFile -> "Downloaded"
        else -> "Missing"
    }
}

private fun getStatusColor(movie: Movie): androidx.compose.ui.graphics.Color {
    return when {
        !movie.monitored -> TextMuted
        movie.hasFile -> Success
        else -> Warning
    }
}
