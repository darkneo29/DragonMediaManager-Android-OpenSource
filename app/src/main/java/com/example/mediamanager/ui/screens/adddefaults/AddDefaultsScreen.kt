package com.example.mediamanager.ui.screens.adddefaults

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.mediamanager.ui.components.AddOptionsFailureBanner
import com.example.mediamanager.ui.components.AddStateMessage
import com.example.mediamanager.ui.components.ApplyPresetButton
import com.example.mediamanager.ui.components.GradientBorderCard
import com.example.mediamanager.ui.components.MovieAddOptionsForm
import com.example.mediamanager.ui.components.PlaceholderView
import com.example.mediamanager.ui.components.SeriesAddOptionsForm
import com.example.mediamanager.ui.components.adaptive.AdaptiveContent
import com.example.mediamanager.ui.components.adaptive.AdaptiveInlineContent
import com.example.mediamanager.ui.components.adaptive.AdaptiveSupportingPaneLayout
import com.example.mediamanager.ui.components.moviePresetActions
import com.example.mediamanager.ui.components.seriesPresetActions
import com.example.mediamanager.ui.theme.AppTypography
import com.example.mediamanager.ui.theme.Background
import com.example.mediamanager.ui.theme.MovieAccent
import com.example.mediamanager.ui.theme.Secondary
import com.example.mediamanager.ui.theme.Spacing
import com.example.mediamanager.ui.theme.Success
import com.example.mediamanager.ui.theme.TVShowAccent
import com.example.mediamanager.ui.theme.TextMuted
import com.example.mediamanager.ui.theme.Warning
import com.example.mediamanager.ui.util.LocalMediaWindowState
import com.example.mediamanager.ui.util.MediaWindowPosture

/**
 * "Add Defaults & Presets" (iOS `AddDefaultsView`): movie and TV defaults shared by the add
 * screens, Discover Quick Add, Wear OS and Android Auto.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDefaultsScreen(
    onBackClick: () -> Unit,
    viewModel: AddDefaultsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val movie by viewModel.movieOptions.collectAsStateWithLifecycle()
    val series by viewModel.seriesOptions.collectAsStateWithLifecycle()
    val windowState = LocalMediaWindowState.current
    val isLoading = (uiState.isRadarrConfigured && movie.isLoading) || (uiState.isSonarrConfigured && series.isLoading)
    val canSave = (uiState.isRadarrConfigured && movie.canAdd) || (uiState.isSonarrConfigured && series.canAdd)

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = { Text("Add Defaults", style = AppTypography.Headline) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = viewModel::save, enabled = !isLoading && !uiState.isSaving && canSave) {
                        Text("Save", color = if (canSave && !isLoading) Secondary else TextMuted, fontWeight = FontWeight.SemiBold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background)
            )
        }
    ) { padding ->
        val movieSection: @Composable () -> Unit = {
            DefaultsSection(
                icon = Icons.Default.Movie,
                accent = MovieAccent,
                title = "Movie Defaults",
                footer = "These defaults are shared by the full add screen, Discover, Wear OS and Android Auto.",
                errorMessage = movie.errorMessage,
                onRetry = viewModel::retryMovie,
                presetButton = { ApplyPresetButton(moviePresetActions(viewModel::applyMoviePreset)) }
            ) {
                MovieAddOptionsForm(
                    state = movie,
                    onChange = viewModel::updateMovie,
                    searchTitle = "Search on Add",
                    searchSubtitle = null
                )
            }
        }
        val seriesSection: @Composable () -> Unit = {
            DefaultsSection(
                icon = Icons.Default.Tv,
                accent = TVShowAccent,
                title = "TV Show Defaults",
                footer = "The selected monitor strategy controls which existing episodes are monitored when a show is added.",
                errorMessage = series.errorMessage,
                onRetry = viewModel::retrySeries,
                presetButton = {
                    ApplyPresetButton(
                        seriesPresetActions(viewModel::applySeriesPreset, viewModel::applySeriesFutureEpisodesPreset)
                    )
                }
            ) {
                SeriesAddOptionsForm(state = series, onChange = viewModel::updateSeries)
            }
        }
        val statusBanner: @Composable () -> Unit = {
            uiState.statusMessage?.let { message ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Icon(
                        if (uiState.statusIsError) Icons.Default.Warning else Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = if (uiState.statusIsError) Warning else Success,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(message, style = AppTypography.Subheadline, color = if (uiState.statusIsError) Warning else Success)
                }
            }
        }

        if (uiState.isConfigLoaded && !uiState.isRadarrConfigured && !uiState.isSonarrConfigured) {
            AdaptiveContent(modifier = Modifier.padding(padding), maxWidth = 760.dp) { contentModifier ->
                PlaceholderView(
                    icon = Icons.Default.Dns,
                    title = "No Media Service Configured",
                    subtitle = "Configure Radarr or Sonarr before choosing add defaults.",
                    modifier = contentModifier
                )
            }
            return@Scaffold
        }

        if (!uiState.isConfigLoaded) {
            AdaptiveContent(modifier = Modifier.padding(padding), maxWidth = 760.dp) { contentModifier ->
                Column(modifier = contentModifier.padding(Spacing.md)) {
                    AddStateMessage(icon = null, title = "Loading defaults…", subtitle = null, loading = true)
                }
            }
            return@Scaffold
        }

        val bothConfigured = uiState.isRadarrConfigured && uiState.isSonarrConfigured
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val useTwoPane = bothConfigured &&
                (maxWidth >= 720.dp || windowState.posture != MediaWindowPosture.FLAT)
            if (useTwoPane) {
                Column(modifier = Modifier.fillMaxSize()) {
                    uiState.statusMessage?.let {
                        AdaptiveInlineContent(modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs)) { statusMod ->
                            Box(modifier = statusMod) { statusBanner() }
                        }
                    }
                    AdaptiveSupportingPaneLayout(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        primaryWeight = 0.5f,
                        supportingWeight = 0.5f,
                        gutter = Spacing.md,
                        primaryPane = { paneModifier ->
                            Column(
                                modifier = paneModifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(Spacing.md)
                            ) {
                                movieSection()
                            }
                        },
                        supportingPane = { paneModifier ->
                            Column(
                                modifier = paneModifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(Spacing.md)
                            ) {
                                seriesSection()
                            }
                        }
                    )
                }
            } else {
                AdaptiveContent(maxWidth = 760.dp) { contentModifier ->
                    Column(
                        modifier = contentModifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(Spacing.md),
                        verticalArrangement = Arrangement.spacedBy(Spacing.lg)
                    ) {
                        if (uiState.isRadarrConfigured) movieSection()
                        if (uiState.isSonarrConfigured) seriesSection()
                        statusBanner()
                    }
                }
            }
        }
    }
}

@Composable
private fun DefaultsSection(
    icon: ImageVector,
    accent: androidx.compose.ui.graphics.Color,
    title: String,
    footer: String,
    errorMessage: String?,
    onRetry: () -> Unit,
    presetButton: @Composable () -> Unit,
    form: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(title.uppercase(), style = AppTypography.Caption.copy(fontWeight = FontWeight.SemiBold), color = TextMuted)
        }
        GradientBorderCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                form()
                errorMessage?.let { AddOptionsFailureBanner(message = it, onRetry = onRetry) }
                presetButton()
            }
        }
        Text(footer, style = AppTypography.Caption, color = TextMuted)
    }
}
