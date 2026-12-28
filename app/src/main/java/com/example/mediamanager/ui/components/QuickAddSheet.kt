package com.example.mediamanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.ui.components.adaptive.AdaptiveModalBottomSheet
import com.example.mediamanager.ui.screens.quickadd.QuickAddInfo
import com.example.mediamanager.ui.screens.quickadd.QuickAddMovieViewModel
import com.example.mediamanager.ui.screens.quickadd.QuickAddSeriesViewModel
import com.example.mediamanager.ui.screens.quickadd.QuickAddUiState
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.Radius
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.TextPrimary
import com.example.mediamanager.ui.theme.TextSecondary
import com.example.mediamanager.ui.theme.Warning
import kotlinx.coroutines.delay
import java.util.Locale

/** Optional header info shown immediately while the sheet loads (title, year, overview, poster, rating). */
typealias QuickAddPreview = QuickAddInfo

private const val SUCCESS_DISMISS_DELAY_MS = 1_500L

/**
 * Quick Add sheet for a movie (iOS `QuickAddMovieSheet`): poster, year, overview, "Watch Trailer",
 * the full Radarr option set pre-filled from saved defaults, and an Add button with an inline
 * "Movie added to Radarr!" success state. Radarr's library cache is invalidated by the add; callers
 * should also refresh their own in-library badges from [onAdded] (e.g. set `library_updated`).
 *
 * @param tmdbId TMDB id of the movie to add
 * @param onDismiss Called when the sheet closes (also ~1.5s after a successful add)
 * @param onAdded Called once with the new Radarr movie id right after a successful add
 * @param preview Optional header data so the sheet renders instantly
 */
@Composable
fun QuickAddMovieSheet(
    tmdbId: Int,
    onDismiss: () -> Unit,
    onAdded: (libraryMovieId: Int) -> Unit,
    preview: QuickAddPreview? = null,
    viewModel: QuickAddMovieViewModel = hiltViewModel(key = "quickAddMovie-$tmdbId")
) {
    LaunchedEffect(tmdbId) { viewModel.start(tmdbId, preview) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val options by viewModel.optionsState.collectAsStateWithLifecycle()

    QuickAddSheetScaffold(
        state = state,
        matchesTargetItem = state.tmdbId == tmdbId,
        destination = "Radarr",
        successMessage = "Movie added to Radarr!",
        canAdd = options.canAdd,
        optionsError = options.errorMessage,
        onRetryOptions = viewModel::retryOptions,
        onAdd = viewModel::add,
        onAdded = onAdded,
        onConsumeAdded = viewModel::consumeAdded,
        onDismiss = onDismiss,
        presets = moviePresetActions(viewModel::applyPreset)
    ) {
        MovieAddOptionsForm(state = options, onChange = viewModel::updateOptions)
    }
}

/**
 * Quick Add sheet for a TV show (iOS `QuickAddTVShowSheet`). Supply [tvdbId] when known; otherwise
 * it is resolved from [tmdbId] via TMDB external ids.
 *
 * @param onAdded Called once with the new Sonarr series id right after a successful add
 */
@Composable
fun QuickAddSeriesSheet(
    tmdbId: Int?,
    tvdbId: Int?,
    onDismiss: () -> Unit,
    onAdded: (librarySeriesId: Int) -> Unit,
    preview: QuickAddPreview? = null,
    viewModel: QuickAddSeriesViewModel = hiltViewModel(
        key = "quickAddSeries-${tmdbId ?: -1}-${tvdbId ?: -1}"
    )
) {
    LaunchedEffect(tmdbId, tvdbId) { viewModel.start(tmdbId, tvdbId, preview) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val options by viewModel.optionsState.collectAsStateWithLifecycle()

    QuickAddSheetScaffold(
        state = state,
        matchesTargetItem = state.tmdbId == tmdbId && state.tvdbId == tvdbId,
        destination = "Sonarr",
        successMessage = "TV Show added to Sonarr!",
        canAdd = options.canAdd,
        optionsError = options.errorMessage,
        onRetryOptions = viewModel::retryOptions,
        onAdd = viewModel::add,
        onAdded = onAdded,
        onConsumeAdded = viewModel::consumeAdded,
        onDismiss = onDismiss,
        presets = seriesPresetActions(viewModel::applyPreset, viewModel::applyFutureEpisodesPreset)
    ) {
        SeriesAddOptionsForm(state = options, onChange = viewModel::updateOptions)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickAddSheetScaffold(
    state: QuickAddUiState,
    matchesTargetItem: Boolean,
    destination: String,
    successMessage: String,
    canAdd: Boolean,
    optionsError: String?,
    onRetryOptions: () -> Unit,
    onAdd: () -> Unit,
    onAdded: (Int) -> Unit,
    onConsumeAdded: () -> Unit,
    onDismiss: () -> Unit,
    presets: List<AddPresetAction>,
    optionsContent: @Composable () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val currentOnAdded by rememberUpdatedState(onAdded)
    val currentOnConsumeAdded by rememberUpdatedState(onConsumeAdded)
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val uriHandler = LocalUriHandler.current

    LaunchedEffect(matchesTargetItem, state.addedLibraryId) {
        if (!matchesTargetItem) return@LaunchedEffect
        val id = state.addedLibraryId ?: return@LaunchedEffect
        currentOnConsumeAdded()
        currentOnAdded(id)
        delay(SUCCESS_DISMISS_DELAY_MS)
        currentOnDismiss()
    }

    AdaptiveModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .padding(bottom = Spacing.lg)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg)
        ) {
            val info = state.info
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                PosterThumb(posterUrl = info.posterUrl, width = 120, height = 180)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(
                        info.title.ifBlank { "Loading…" },
                        style = AppTypography.Title2,
                        color = TextPrimary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    info.year?.takeIf { it > 0 }?.let {
                        Text(it.toString(), style = AppTypography.Subheadline.copy(fontWeight = FontWeight.Medium), color = Secondary)
                    }
                    info.voteAverage?.takeIf { it > 0 }?.let { rating ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = Warning, modifier = Modifier.size(12.dp))
                            Text(String.format(Locale.US, "%.1f", rating), style = AppTypography.Caption, color = TextSecondary)
                        }
                    }
                    PresetMenuButton(presets)
                }
            }

            info.overview?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = AppTypography.Body, color = TextSecondary, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }

            if (state.isLoadingTrailer) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = TextSecondary)
                    Text("Loading trailer...", style = AppTypography.Caption, color = TextSecondary)
                }
            } else {
                state.trailerUrl?.let { url ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(Radius.md))
                            .background(Brush.horizontalGradient(listOf(Color.Red, Color.Red.copy(alpha = 0.8f))))
                            .clickable { runCatching { uriHandler.openUri(url) } }
                            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, tint = Color.White)
                        Text("Watch Trailer", style = AppTypography.Subheadline.copy(fontWeight = FontWeight.SemiBold), color = Color.White)
                    }
                }
            }

            optionsContent()

            optionsError?.let { AddOptionsFailureBanner(message = it, onRetry = onRetryOptions) }
            state.errorMessage?.let { AddErrorMessage(it) }

            if (state.isSuccess) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(Radius.sm))
                        .background(Success.copy(alpha = 0.1f))
                        .padding(Spacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Success)
                    Text(successMessage, style = AppTypography.Subheadline.copy(fontWeight = FontWeight.Medium), color = Success)
                }
            }

            GlowingButton(
                text = if (state.isSuccess) "Added!" else "Add to $destination",
                icon = if (state.isSuccess) Icons.Default.Check else Icons.Default.AddCircle,
                onClick = onAdd,
                enabled = canAdd && !state.isSuccess,
                isLoading = state.isAdding
            )
            TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Cancel", style = AppTypography.Body, color = TextSecondary)
            }
        }
    }
}
