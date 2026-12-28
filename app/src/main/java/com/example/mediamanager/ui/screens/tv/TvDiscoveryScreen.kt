package com.example.mediamanager.ui.screens.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Surface
import coil.compose.AsyncImage
import com.example.mediamanager.domain.model.TmdbMovie
import com.example.mediamanager.domain.model.TmdbTVShow
import com.example.mediamanager.ui.components.LoadingIndicator
import com.example.mediamanager.ui.components.NotConfiguredPlaceholder
import com.example.mediamanager.ui.components.tv.TvMediaCard
import com.example.mediamanager.ui.components.tv.TvLayout
import com.example.mediamanager.ui.screens.dashboard.DashboardViewModel
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.MovieAccent
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.TVShowAccent
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary

private enum class DiscoveryMediaType {
    MOVIE,
    TV_SHOW
}

private data class DiscoveryItem(
    val key: String,
    val mediaType: DiscoveryMediaType,
    val tmdbId: Int,
    val libraryId: Int?,
    val title: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val year: Int?,
    val voteAverage: Double?,
    val isInLibrary: Boolean
)

@Composable
fun TvDiscoveryScreen(
    onSettingsClick: () -> Unit = {},
    onMovieClick: (tmdbId: Int, libraryId: Int?) -> Unit = { _, _ -> },
    onTVShowClick: (tmdbId: Int, libraryId: Int?) -> Unit = { _, _ -> },
    libraryUpdated: Boolean = false,
    onLibraryUpdateHandled: () -> Unit = {},
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(libraryUpdated) {
        if (libraryUpdated) {
            viewModel.refreshLibrary()
            onLibraryUpdateHandled()
        }
    }

    val mixedTrending = remember(uiState.trendingMovies, uiState.trendingTVShows) {
        interleaveTrending(
            movies = uiState.trendingMovies,
            tvShows = uiState.trendingTVShows
        )
    }
    val upcomingMovieItems = remember(uiState.upcomingMovies) {
        uiState.upcomingMovies.map { it.asDiscoveryItem() }
    }
    val onTheAirShowItems = remember(uiState.onTheAirTVShows) {
        uiState.onTheAirTVShows.map { it.asDiscoveryItem() }
    }
    val spotlight = remember(mixedTrending, upcomingMovieItems, onTheAirShowItems) {
        mixedTrending.firstOrNull()
            ?: upcomingMovieItems.firstOrNull()
            ?: onTheAirShowItems.firstOrNull()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
    ) {
        if (!uiState.isTmdbConfigured) {
            NotConfiguredPlaceholder(
                onConfigureClick = onSettingsClick,
                serviceName = "TMDB",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Discovery",
                            fontSize = 32.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "Spot fresh picks and add them to Radarr or Sonarr.",
                            fontSize = 16.sp,
                            color = TextSecondary
                        )
                    }
                }

                if (spotlight != null) {
                    item {
                        TvSpotlightCard(
                            item = spotlight,
                            onClick = {
                                when (spotlight.mediaType) {
                                    DiscoveryMediaType.MOVIE -> onMovieClick(
                                        spotlight.tmdbId,
                                        spotlight.libraryId
                                    )
                                    DiscoveryMediaType.TV_SHOW -> onTVShowClick(
                                        spotlight.tmdbId,
                                        spotlight.libraryId
                                    )
                                }
                            },
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                    }
                }

                if (mixedTrending.isNotEmpty()) {
                    item { TvSectionHeader(title = "Trending Mix") }
                    item {
                        TvDiscoveryCarousel(
                            items = mixedTrending,
                            onMovieClick = onMovieClick,
                            onTVShowClick = onTVShowClick
                        )
                    }
                }

                if (upcomingMovieItems.isNotEmpty()) {
                    item { TvSectionHeader(title = "Movie Radar") }
                    item {
                        TvDiscoveryCarousel(
                            items = upcomingMovieItems,
                            onMovieClick = onMovieClick,
                            onTVShowClick = onTVShowClick
                        )
                    }
                }

                if (onTheAirShowItems.isNotEmpty()) {
                    item { TvSectionHeader(title = "Series Radar") }
                    item {
                        TvDiscoveryCarousel(
                            items = onTheAirShowItems,
                            onMovieClick = onMovieClick,
                            onTVShowClick = onTVShowClick
                        )
                    }
                }

                if (uiState.isLoading && mixedTrending.isEmpty()) {
                    item { LoadingIndicator() }
                }
            }
        }
    }
}

@Composable
private fun TvSpotlightCard(
    item: DiscoveryItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(TvLayout.spotlightHeight()),
        shape = ClickableSurfaceDefaults.shape(
            shape = RoundedCornerShape(16.dp)
        ),
        border = ClickableSurfaceDefaults.border(
            focusedBorder = androidx.tv.material3.Border(
                border = BorderStroke(3.dp, Secondary),
                shape = RoundedCornerShape(16.dp)
            )
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = 1.03f
        ),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = androidx.tv.material3.Glow(
                elevationColor = Secondary.copy(alpha = 0.45f),
                elevation = 18.dp
            )
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = item.backdropUrl ?: item.posterUrl,
                contentDescription = item.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.25f),
                                Color.Black.copy(alpha = 0.9f)
                            )
                        )
                    )
            )

            if (item.isInLibrary) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "In Library",
                    tint = androidx.compose.ui.graphics.Color(0xFF10B981),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(28.dp)
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val accent = if (item.mediaType == DiscoveryMediaType.MOVIE) MovieAccent else TVShowAccent
                    val icon = if (item.mediaType == DiscoveryMediaType.MOVIE) Icons.Default.Movie else Icons.Default.Tv
                    Row(
                        modifier = Modifier
                            .background(accent.copy(alpha = 0.25f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (item.mediaType == DiscoveryMediaType.MOVIE) "Movie" else "TV",
                            fontSize = 12.sp,
                            color = TextPrimary,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                    item.year?.let {
                        Text(
                            text = it.toString(),
                            fontSize = 14.sp,
                            color = TextSecondary
                        )
                    }
                    item.voteAverage?.let {
                        Text(
                            text = String.format(Locale.US, "%.1f ★", it),
                            fontSize = 14.sp,
                            color = TextSecondary
                        )
                    }
                }

                Text(
                    text = item.title,
                    fontSize = 28.sp,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TvSectionHeader(title: String) {
    Text(
        text = title,
        fontSize = 24.sp,
        color = TextPrimary,
        modifier = Modifier.padding(horizontal = 24.dp)
    )
}

@Composable
private fun TvDiscoveryCarousel(
    items: List<DiscoveryItem>,
    onMovieClick: (tmdbId: Int, libraryId: Int?) -> Unit,
    onTVShowClick: (tmdbId: Int, libraryId: Int?) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { it.key }) { item ->
            TvMediaCard(
                title = item.title,
                posterUrl = item.posterUrl,
                width = TvLayout.posterCardWidth(),
                height = TvLayout.posterCardHeight(),
                isInLibrary = item.isInLibrary,
                onClick = {
                    when (item.mediaType) {
                        DiscoveryMediaType.MOVIE -> onMovieClick(item.tmdbId, item.libraryId)
                        DiscoveryMediaType.TV_SHOW -> onTVShowClick(item.tmdbId, item.libraryId)
                    }
                }
            )
        }
    }
}

private fun interleaveTrending(
    movies: List<TmdbMovie>,
    tvShows: List<TmdbTVShow>
): List<DiscoveryItem> {
    val maxSize = maxOf(movies.size, tvShows.size)
    return buildList(maxSize * 2) {
        repeat(maxSize) { index ->
            movies.getOrNull(index)?.let { add(it.asDiscoveryItem()) }
            tvShows.getOrNull(index)?.let { add(it.asDiscoveryItem()) }
        }
    }
}

private fun TmdbMovie.asDiscoveryItem() = DiscoveryItem(
    key = "movie-$id",
    mediaType = DiscoveryMediaType.MOVIE,
    tmdbId = id,
    libraryId = libraryId,
    title = title,
    posterUrl = posterUrl,
    backdropUrl = backdropUrl,
    year = year,
    voteAverage = voteAverage,
    isInLibrary = isInLibrary
)

private fun TmdbTVShow.asDiscoveryItem() = DiscoveryItem(
    key = "tv-$id",
    mediaType = DiscoveryMediaType.TV_SHOW,
    tmdbId = id,
    libraryId = libraryId,
    title = name,
    posterUrl = posterUrl,
    backdropUrl = backdropUrl,
    year = year,
    voteAverage = voteAverage,
    isInLibrary = isInLibrary
)
