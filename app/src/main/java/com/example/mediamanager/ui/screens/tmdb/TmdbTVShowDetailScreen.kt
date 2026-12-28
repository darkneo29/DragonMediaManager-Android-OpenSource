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
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.example.mediamanager.domain.model.TmdbTVShowDetails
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
fun TmdbTVShowDetailScreen(
    tvShowId: Int,
    onBackClick: () -> Unit,
    onAddToLibrary: (Int, Int?) -> Unit, // tmdbId, tvdbId
    /** When set, "Add to Library" opens the Quick Add sheet and this receives the new Sonarr id. */
    onAddedToLibrary: ((librarySeriesId: Int) -> Unit)? = null,
    viewModel: TmdbTVShowDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val toast = com.example.mediamanager.ui.components.LocalToastState.current
    var showQuickAdd by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }

    LaunchedEffect(tvShowId) {
        viewModel.loadTVShow(tvShowId)
    }

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = { Text("TV Show Details", color = TextPrimary) },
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
                        icon = Icons.Default.Tv,
                        title = "Error loading TV show",
                        subtitle = uiState.error,
                        actionText = "Retry",
                        onAction = { viewModel.loadTVShow(tvShowId) },
                        modifier = contentModifier
                    )
                }
            }
            uiState.tvShow != null -> {
                val tvShow = uiState.tvShow!!
                TmdbTVShowDetailsBody(
                    tvShow = tvShow,
                    isLoadingTrailer = uiState.isLoadingTrailer,
                    onAddToLibrary = {
                        if (onAddedToLibrary != null) showQuickAdd = true else onAddToLibrary(tvShow.id, tvShow.tvdbId)
                    },
                    onWatchTrailer = {
                        viewModel.fetchTrailerUrl { trailerUrl ->
                            val urlToOpen = trailerUrl ?: run {
                                val query = "${tvShow.name} ${tvShow.year ?: ""} trailer"
                                val encoded = java.net.URLEncoder.encode(query, "UTF-8")
                                "https://www.youtube.com/results?search_query=$encoded"
                            }
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(urlToOpen)))
                        }
                    },
                    modifier = Modifier.padding(padding)
                )
            }
        }
    }

    val quickAddShow = uiState.tvShow
    if (showQuickAdd && onAddedToLibrary != null && quickAddShow != null) {
        com.example.mediamanager.ui.components.QuickAddSeriesSheet(
            tmdbId = quickAddShow.id,
            tvdbId = quickAddShow.tvdbId,
            preview = com.example.mediamanager.ui.components.QuickAddPreview(
                title = quickAddShow.name,
                year = quickAddShow.year,
                overview = quickAddShow.overview,
                posterUrl = quickAddShow.posterUrl,
                voteAverage = quickAddShow.voteAverage
            ),
            onDismiss = { showQuickAdd = false },
            onAdded = { libraryId ->
                showQuickAdd = false
                toast.show("\u201C${quickAddShow.name}\u201D added to Sonarr")
                onAddedToLibrary(libraryId)
            }
        )
    }
}

@Composable
private fun TmdbTVShowDetailsBody(
    tvShow: TmdbTVShowDetails,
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
                firstPane = { paneModifier -> TmdbTVShowArtwork(tvShow, paneModifier) },
                secondPane = { paneModifier ->
                    TmdbTVShowInformation(
                        tvShow = tvShow,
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
                    TmdbTVShowArtwork(tvShow, Modifier.fillMaxWidth().height(220.dp))
                    TmdbTVShowInformation(tvShow, isLoadingTrailer, onAddToLibrary, onWatchTrailer)
                }
            }
        }
    }
}

@Composable
private fun TmdbTVShowArtwork(tvShow: TmdbTVShowDetails, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val imageRequest = rememberPosterImageRequest(
            url = tvShow.backdropUrl ?: tvShow.posterUrl,
            widthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1),
            heightPx = with(density) { maxHeight.roundToPx() }.coerceAtLeast(1)
        )
        if (imageRequest != null) {
            AsyncImage(
                model = imageRequest,
                contentDescription = tvShow.name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(Modifier.fillMaxSize().background(CardBackground))
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, Background), startY = 100f)
            )
        )
    }
}

@Composable
private fun TmdbTVShowInformation(
    tvShow: TmdbTVShowDetails,
    isLoadingTrailer: Boolean,
    onAddToLibrary: () -> Unit,
    onWatchTrailer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.padding(Spacing.md)) {
        Text(tvShow.name, style = AppTypography.Title1, color = TextPrimary)
        Spacer(Modifier.height(Spacing.xs))
        Row(
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tvShow.year?.let { Text(it.toString(), style = AppTypography.Body, color = TextSecondary) }
            tvShow.numberOfSeasons?.let {
                Text("$it season${if (it != 1) "s" else ""}", style = AppTypography.Body, color = TextSecondary)
            }
            tvShow.voteAverage?.let { rating ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Star, null, tint = Color(0xFFFFD700), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(String.format(Locale.US, "%.1f", rating), style = AppTypography.Body, color = TextSecondary)
                }
            }
        }
        if (tvShow.networks.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.xs))
            Text(tvShow.networks.joinToString(" / "), style = AppTypography.Caption, color = TextMuted)
        }
        if (tvShow.genres.isNotEmpty()) {
            Spacer(Modifier.height(Spacing.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                tvShow.genres.take(3).forEach { genre ->
                    Box(
                        Modifier.clip(RoundedCornerShape(Radius.sm)).background(CardBackground)
                            .padding(horizontal = Spacing.sm, vertical = Spacing.xs)
                    ) {
                        Text(genre, style = AppTypography.Caption, color = TextSecondary)
                    }
                }
            }
        }
        tvShow.tagline?.takeIf(String::isNotBlank)?.let {
            Spacer(Modifier.height(Spacing.md))
            Text("\"$it\"", style = AppTypography.Body, color = TextMuted)
        }
        tvShow.overview?.takeIf(String::isNotBlank)?.let {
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
