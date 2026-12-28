package com.example.mediamanager.ui.screens.tmdb

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.example.mediamanager.domain.model.TmdbMovieDetails
import com.example.mediamanager.ui.components.PlaceholderView
import com.example.mediamanager.ui.components.rememberPosterImageRequest
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.components.adaptive.AdaptiveDetailPaneRow
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.CardBackground
import com.example.mediamanager.ui.theme.Primary
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.util.LocalMediaWindowState
import com.example.mediamanager.ui.util.MediaWindowPosture
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TmdbMovieDetailScreen(
    movieId: Int,
    onBackClick: () -> Unit,
    onAddToLibrary: (Int) -> Unit,
    /** When set, "Add to Library" opens the Quick Add sheet and this receives the new Radarr id. */
    onAddedToLibrary: ((libraryMovieId: Int) -> Unit)? = null,
    viewModel: TmdbMovieDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val toast = com.example.mediamanager.ui.components.LocalToastState.current
    var showQuickAdd by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }

    LaunchedEffect(movieId) {
        viewModel.loadMovie(movieId)
    }

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = { Text("Movie Details", color = TextPrimary) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background)
            )
        }
    ) { padding ->
        when {
            uiState.isLoading -> {
                AdaptiveContent(
                    modifier = Modifier.padding(padding),
                    maxWidth = 1000.dp
                ) { contentModifier ->
                    Box(modifier = contentModifier) {
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = Primary
                        )
                    }
                }
            }
            uiState.error != null -> {
                AdaptiveContent(
                    modifier = Modifier.padding(padding),
                    maxWidth = 1000.dp
                ) { contentModifier ->
                    PlaceholderView(
                        icon = Icons.Default.Movie,
                        title = "Error loading movie",
                        subtitle = uiState.error,
                        actionText = "Retry",
                        onAction = { viewModel.loadMovie(movieId) },
                        modifier = contentModifier
                    )
                }
            }
            uiState.movie != null -> {
                val movie = uiState.movie!!
                TmdbMovieDetailsBody(
                    movie = movie,
                    isLoadingTrailer = uiState.isLoadingTrailer,
                    onAddToLibrary = {
                        if (onAddedToLibrary != null) showQuickAdd = true else onAddToLibrary(movie.id)
                    },
                    onWatchTrailer = {
                        viewModel.fetchTrailerUrl { trailerUrl ->
                            val urlToOpen = trailerUrl ?: run {
                                val searchQuery = "${movie.title} ${movie.year ?: ""} trailer"
                                val encodedQuery = java.net.URLEncoder.encode(searchQuery, "UTF-8")
                                "https://www.youtube.com/results?search_query=$encodedQuery"
                            }
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(urlToOpen)))
                        }
                    },
                    modifier = Modifier.padding(padding)
                )
            }
        }
    }

    val quickAddMovie = uiState.movie
    if (showQuickAdd && onAddedToLibrary != null && quickAddMovie != null) {
        com.example.mediamanager.ui.components.QuickAddMovieSheet(
            tmdbId = quickAddMovie.id,
            preview = com.example.mediamanager.ui.components.QuickAddPreview(
                title = quickAddMovie.title,
                year = quickAddMovie.year,
                overview = quickAddMovie.overview,
                posterUrl = quickAddMovie.posterUrl,
                voteAverage = quickAddMovie.voteAverage
            ),
            onDismiss = { showQuickAdd = false },
            onAdded = { libraryId ->
                showQuickAdd = false
                toast.show("\u201C${quickAddMovie.title}\u201D added to Radarr")
                onAddedToLibrary(libraryId)
            }
        )
    }
}

@Composable
private fun TmdbMovieDetailsBody(
    movie: TmdbMovieDetails,
    isLoadingTrailer: Boolean,
    onAddToLibrary: () -> Unit,
    onWatchTrailer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val windowState = LocalMediaWindowState.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useTwoPanes = windowState.posture != MediaWindowPosture.FLAT || maxWidth >= 720.dp

        if (useTwoPanes) {
            AdaptiveDetailPaneRow(
                firstPaneWidth = 340.dp,
                modifier = Modifier.fillMaxSize(),
                firstPane = { paneModifier ->
                    TmdbMovieArtwork(movie = movie, modifier = paneModifier)
                },
                secondPane = { paneModifier ->
                    TmdbMovieInformation(
                        movie = movie,
                        isLoadingTrailer = isLoadingTrailer,
                        onAddToLibrary = onAddToLibrary,
                        onWatchTrailer = onWatchTrailer,
                        modifier = paneModifier.verticalScroll(rememberScrollState())
                    )
                }
            )
        } else {
            AdaptiveContent(maxWidth = 1000.dp) { contentModifier ->
                Column(contentModifier.verticalScroll(rememberScrollState())) {
                    TmdbMovieArtwork(
                        movie = movie,
                        modifier = Modifier.fillMaxWidth().height(220.dp)
                    )
                    TmdbMovieInformation(
                        movie = movie,
                        isLoadingTrailer = isLoadingTrailer,
                        onAddToLibrary = onAddToLibrary,
                        onWatchTrailer = onWatchTrailer
                    )
                }
            }
        }
    }
}

@Composable
private fun TmdbMovieArtwork(movie: TmdbMovieDetails, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier = modifier) {
        val imageRequest = rememberPosterImageRequest(
            url = movie.backdropUrl ?: movie.posterUrl,
            widthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1),
            heightPx = with(density) { maxHeight.roundToPx() }.coerceAtLeast(1)
        )
        if (imageRequest != null) {
            AsyncImage(
                model = imageRequest,
                contentDescription = movie.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(Modifier.fillMaxSize().background(CardBackground))
        }
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Background),
                    startY = 100f
                )
            )
        )
    }
}

@Composable
private fun TmdbMovieInformation(
    movie: TmdbMovieDetails,
    isLoadingTrailer: Boolean,
    onAddToLibrary: () -> Unit,
    onWatchTrailer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(Spacing.md)) {
        Text(movie.title, style = AppTypography.Title1, color = TextPrimary)
        Spacer(Modifier.height(Spacing.xs))
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            movie.year?.let { Text(it.toString(), style = AppTypography.Body, color = TextSecondary) }
            movie.runtime?.let { Text("${it}min", style = AppTypography.Body, color = TextSecondary) }
            movie.voteAverage?.let { rating ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, null, tint = Color(0xFFFFD700), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(String.format(Locale.US, "%.1f", rating), style = AppTypography.Body, color = TextSecondary)
                }
            }
        }
        if (movie.genres.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                movie.genres.take(3).forEach { genre ->
                    Box(
                        Modifier.clip(RoundedCornerShape(Radius.sm)).background(CardBackground)
                            .padding(horizontal = Spacing.sm, vertical = Spacing.xs)
                    ) {
                        Text(genre, style = AppTypography.Caption, color = TextSecondary)
                    }
                }
            }
        }
        movie.tagline?.takeIf(String::isNotBlank)?.let {
            Spacer(Modifier.height(Spacing.md))
            Text("\"$it\"", style = AppTypography.Body, color = TextMuted)
        }
        movie.overview?.takeIf(String::isNotBlank)?.let {
            Spacer(Modifier.height(Spacing.md))
            Text("Overview", style = AppTypography.Headline, color = TextPrimary)
            Spacer(Modifier.height(Spacing.xs))
            Text(it, style = AppTypography.Body, color = TextSecondary)
        }
        Spacer(Modifier.height(Spacing.lg))
        Button(
            onClick = onAddToLibrary,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = Primary)
        ) {
            Icon(Icons.Default.Add, contentDescription = null)
            Spacer(Modifier.width(Spacing.sm))
            Text("Add to Library")
        }
        Spacer(Modifier.height(Spacing.sm))
        TrailerButton(isLoading = isLoadingTrailer, onClick = onWatchTrailer)
        Spacer(Modifier.height(Spacing.lg))
    }
}

@Composable
private fun TrailerButton(
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        enabled = !isLoading,
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(Radius.md),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = Primary
        ),
        border = BorderStroke(1.dp, Primary.copy(alpha = 0.5f))
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = Primary,
                strokeWidth = 2.dp
            )
        } else {
            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(Spacing.xs))
        Text(if (isLoading) "Loading..." else "Watch Trailer")
    }
}
