package com.example.mediamanager.ui.screens.tv

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.example.mediamanager.domain.releaseradar.ReleaseRadar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.mediamanager.ui.screens.library.LibraryWarning
import com.example.mediamanager.ui.screens.library.SavedTitleDialog
import com.example.mediamanager.ui.screens.library.savedTitle
import com.example.mediamanager.ui.screens.library.SavedTitle
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.mediamanager.domain.model.TmdbMovie
import com.example.mediamanager.domain.model.TmdbTVShow
import com.example.mediamanager.ui.components.LoadingIndicator
import com.example.mediamanager.ui.components.NotConfiguredPlaceholder
import com.example.mediamanager.ui.components.tv.TvMediaCard
import com.example.mediamanager.ui.components.tv.TvLayout
import com.example.mediamanager.ui.screens.dashboard.DashboardViewModel
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary

/**
 * TV-optimized Dashboard screen with focus-based navigation.
 * Uses LazyRow for horizontal content carousels with D-pad support.
 */
@Composable
fun TvDashboardScreen(
    onSettingsClick: () -> Unit = {},
    title: String = "Home",
    showServerHealthWidget: Boolean = true,
    onMovieClick: (tmdbId: Int, libraryId: Int?) -> Unit = { _, _ -> },
    onTVShowClick: (tmdbId: Int, libraryId: Int?) -> Unit = { _, _ -> },
    libraryUpdated: Boolean = false,
    onLibraryUpdateHandled: () -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var saved by remember(uiState.movieError, uiState.showError) { mutableStateOf<SavedTitle?>(null) }
    saved?.let { SavedTitleDialog(it) { saved = null } }

    LaunchedEffect(libraryUpdated) {
        if (libraryUpdated) {
            viewModel.refreshLibrary()
            onLibraryUpdateHandled()
        }
    }

    val hasAnyConfiguredService = uiState.isTmdbConfigured ||
        uiState.isUnraidConfigured ||
        uiState.hasLibraryService
    val shelves by produceState(
        initialValue = emptyList<Pair<String, List<ReleaseRadar.LibraryCard>>>(),
        uiState.movies, uiState.series
    ) {
        value = withContext(Dispatchers.Default) {
            listOf(
                "Recently Added" to ReleaseRadar.recentlyAddedCards(uiState.movies, uiState.series),
                "Coming Soon" to ReleaseRadar.comingSoonCards(uiState.movies, uiState.series)
            ).filter { it.second.isNotEmpty() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
    ) {
        if (!hasAnyConfiguredService) {
            NotConfiguredPlaceholder(
                onConfigureClick = onSettingsClick,
                serviceName = "Media library",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                item {
                    Text(
                        text = title,
                        fontSize = 32.sp,
                        color = TextPrimary,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }

                // Server Health Widget (if configured)
                if (showServerHealthWidget && uiState.isUnraidConfigured) {
                    item {
                        TvServerHealthWidget(
                            isOnline = uiState.serverOnline,
                            hostname = uiState.serverHostname,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                    }
                }

                listOfNotNull(uiState.movieError, uiState.showError).forEach { error ->
                    item { LibraryWarning(error, uiState.isLoading, viewModel::refresh) }
                }
                shelves.forEach { (name, cards) ->
                    item { TvSectionHeader(title = name) }
                    item {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(cards, key = { it.key }) { card ->
                                TvMediaCard(
                                    title = card.title,
                                    posterUrl = card.posterUrl,
                                    width = TvLayout.posterCardWidth(),
                                    height = TvLayout.posterCardHeight()
                                ) {
                                    if (card.isMovie) {
                                        val movie = uiState.movies.find { it.id == card.id } ?: return@TvMediaCard
                                        if (uiState.movieError != null) saved = movie.savedTitle()
                                        else onMovieClick(movie.tmdbId, movie.id)
                                    } else {
                                        val show = uiState.series.find { it.id == card.id } ?: return@TvMediaCard
                                        if (uiState.showError != null) saved = show.savedTitle()
                                        else onTVShowClick(0, show.id)
                                    }
                                }
                            }
                        }
                    }
                }
                if (!uiState.isTmdbConfigured && shelves.isEmpty() &&
                    uiState.movieError == null && uiState.showError == null) {
                    item {
                        Text("Browse Movies and TV Shows, or connect TMDB in Settings for discovery.",
                            color = TextMuted, modifier = Modifier.padding(horizontal = 24.dp))
                    }
                }

                // Trending Movies
                if (uiState.trendingMovies.isNotEmpty()) {
                    item {
                        TvSectionHeader(title = "Trending Movies")
                    }
                    item {
                        TvMovieCarousel(
                            movies = uiState.trendingMovies,
                            onMovieClick = onMovieClick
                        )
                    }
                }

                // Trending TV Shows
                if (uiState.trendingTVShows.isNotEmpty()) {
                    item {
                        TvSectionHeader(title = "Trending TV Shows")
                    }
                    item {
                        TvTVShowCarousel(
                            tvShows = uiState.trendingTVShows,
                            onTVShowClick = onTVShowClick
                        )
                    }
                }

                // Coming Soon (Upcoming Movies)
                if (uiState.upcomingMovies.isNotEmpty()) {
                    item {
                        TvSectionHeader(title = "Coming Soon")
                    }
                    item {
                        TvMovieCarousel(
                            movies = uiState.upcomingMovies,
                            onMovieClick = onMovieClick
                        )
                    }
                }

                // On The Air (TV Shows)
                if (uiState.onTheAirTVShows.isNotEmpty()) {
                    item {
                        TvSectionHeader(title = "On The Air")
                    }
                    item {
                        TvTVShowCarousel(
                            tvShows = uiState.onTheAirTVShows,
                            onTVShowClick = onTVShowClick
                        )
                    }
                }

                // Loading indicator
                if (uiState.isTmdbConfigured && uiState.isLoading && uiState.trendingMovies.isEmpty()) {
                    item {
                        LoadingIndicator()
                    }
                }
            }
        }
    }
}

@Composable
private fun TvSectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        fontSize = 24.sp,
        color = TextPrimary,
        modifier = modifier.padding(horizontal = 24.dp)
    )
}

@Composable
private fun TvServerHealthWidget(
    isOnline: Boolean,
    hostname: String?,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radius.md),
        colors = CardDefaults.cardColors(
            containerColor = CardBackground
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Spacing.lg),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Computer,
                contentDescription = null,
                tint = if (isOnline) Success else TextMuted,
                modifier = Modifier.size(32.dp)
            )

            Spacer(modifier = Modifier.width(Spacing.md))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = hostname ?: "Server",
                    fontSize = 20.sp,
                    color = TextPrimary
                )
                Text(
                    text = if (isOnline) "Online" else "Offline",
                    fontSize = 16.sp,
                    color = if (isOnline) Success else TextMuted
                )
            }

            // Status dot
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(if (isOnline) Success else TextMuted)
            )
        }
    }
}

@Composable
private fun TvMovieCarousel(
    movies: List<TmdbMovie>,
    onMovieClick: (tmdbId: Int, libraryId: Int?) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(movies, key = { it.id }) { movie ->
            TvMediaCard(
                title = movie.title,
                posterUrl = movie.posterUrl,
                width = TvLayout.posterCardWidth(),
                height = TvLayout.posterCardHeight(),
                isInLibrary = movie.isInLibrary,
                onClick = { onMovieClick(movie.id, movie.libraryId) }
            )
        }
    }
}

@Composable
private fun TvTVShowCarousel(
    tvShows: List<TmdbTVShow>,
    onTVShowClick: (tmdbId: Int, libraryId: Int?) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(tvShows, key = { it.id }) { tvShow ->
            TvMediaCard(
                title = tvShow.name,
                posterUrl = tvShow.posterUrl,
                width = TvLayout.posterCardWidth(),
                height = TvLayout.posterCardHeight(),
                isInLibrary = tvShow.isInLibrary,
                onClick = { onTVShowClick(tvShow.id, tvShow.libraryId) }
            )
        }
    }
}
